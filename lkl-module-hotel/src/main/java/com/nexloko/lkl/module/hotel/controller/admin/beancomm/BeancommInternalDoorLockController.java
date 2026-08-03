package com.nexloko.lkl.module.hotel.controller.admin.beancomm;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDevicePassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDoorLockPassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRemoteControlRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommOpenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.error;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * profileapi -> lkl-admin 内部 RCU 门锁开门桥接接口。
 *
 * <p>用途：C 端小程序蓝牙开锁失败时，由 profileapi 先完成住客/订单/主锁权限校验，
 * 再调用本接口复用管理后台已经稳定的翼数 RCU 远程开门实现。</p>
 */
@Tag(name = "内部接口 - C端小程序RCU远程开锁")
@Slf4j
@Validated
@PermitAll
@TenantIgnore
@RestController
@RequestMapping("/internal/beancomm")
public class BeancommInternalDoorLockController {

    private static final String COMMAND_NORMAL = "normal";
    private static final String COMMAND_EMERGENCY = "emergency";

    private static final String BEANCOMM_TYPE_GATEWAY = "gateway";
    private static final String BEANCOMM_TYPE_PLUG_CARD = "plug_card";
    private static final String BEANCOMM_TYPE_DRY_CONTACT = "dry_contact";

    private static final String BIND_ROLE_GATEWAY = "GATEWAY";
    private static final String BIND_ROLE_POWER_SWITCH = "POWER_SWITCH";
    private static final String BIND_ROLE_DRY_CONTACT = "DRY_CONTACT";
    private static final String BIND_ROLE_MASTER_LOCK = "MASTER_LOCK";
    private static final String BIND_ROLE_DOOR_LOCK_MODULE = "DOOR_LOCK_MODULE";

    @Resource
    private BeancommOpenService beancommOpenService;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Value("${lkl.internal.profileapi-token:}")
    private String profileApiToken;

    @PostMapping("/door-lock/open")
    @Operation(summary = "C端小程序RCU远程开锁", description = "内部接口：profileapi 权限校验通过后调用；自动选择房间内门锁-插卡取电/干接点或门锁模块，默认普通开门。")
    public CommonResult<BeancommRemoteControlRespVO> openDoorLock(@RequestHeader(value = "X-Internal-Token", required = false) String token,
                                                                  @Valid @RequestBody InternalDoorLockOpenReqVO reqVO) {
        if (!checkToken(token)) {
            log.warn("【C端RCU远程开锁】内部令牌校验失败，storeId={}, roomId={}, orderId={}, phone={}, deviceMac={}",
                    reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), maskPhone(reqVO.getPhone()), reqVO.getDeviceMac());
            return error(401, "内部接口令牌错误");
        }

        String command = normalizeCommand(reqVO.getCommand());
        if (COMMAND_EMERGENCY.equals(command)) {
            // 当前 C 端兜底只允许普通开门，避免住客侧误触发应急权限；PC 端仍保留应急开门按钮。
            command = COMMAND_NORMAL;
        }

        CommonResult<BeancommRemoteControlRespVO> orderCheck = validateOrderRoomIfPresent(reqVO);
        if (orderCheck != null) {
            return orderCheck;
        }

        List<RoomDeviceBindDO> candidates = selectRemoteOpenBindCandidates(reqVO.getStoreId(), reqVO.getRoomId());
        if (candidates.isEmpty()) {
            log.warn("【C端RCU远程开锁】未找到可用于远程开门的RCU设备，storeId={}, roomId={}, orderId={}, phone={}, lockMac={}",
                    reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), maskPhone(reqVO.getPhone()), reqVO.getDeviceMac());
            return error(1_002_090_132, "当前房间未找到可用于远程开门的RCU设备，请先在PC端确认RCU远程设备控制是否能展示普通开门按钮");
        }

        Exception lastError = null;
        for (RoomDeviceBindDO bind : candidates) {
            try {
                BeancommRemoteControlRespVO respVO = doOpen(reqVO, bind, command);

                /**
                 * C端小程序网络开锁不能再把“未收到 B1/B4”直接等同于真实离线。
                 *
                 * 现场实际现象是：A0/A4 已经被翼数云接收，门也已经动作，但 B1/B4 物理回包
                 * 可能晚于当前等待窗口，或者生产/测试环境回调链路没有及时到达。
                 * 如果这里直接返回失败，C端就会在网络开锁成功后错误弹出时效密码页。
                 *
                 * 因此新的判断是：
                 * 1）收到 B1/B4 成功回包：成功；
                 * 2）未收到 B1/B4，但 /room/control 已接收且 /room/status 未明确离线：按成功返回，留在网络开锁页；
                 * 3）/room/status 明确 online=false、查询不到设备，或 /room/control 抛异常：才按真实离线失败，前端才进入密码/蓝牙兜底。
                 */
                if (isCClientRcu(reqVO.getPlatformSource()) && !isRcuAckSuccess(respVO)) {
                    String failMessage = getRcuAckFailMessage(respVO);
                    if (isRcuActuallyOffline(respVO)) {
                        log.warn("【C端RCU远程开锁】状态回查已确认设备真实离线，允许前端进入密码/蓝牙兜底，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, reason={}, message={}, status={}, payload={}",
                                reqVO.getStoreId(),
                                reqVO.getRoomId(),
                                reqVO.getOrderId(),
                                bind.getId(),
                                bind.getBeancommDeviceType(),
                                bind.getBindRole(),
                                firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()),
                                maskPhone(reqVO.getPhone()),
                                reqVO.getReason(),
                                failMessage,
                                respVO == null ? null : respVO.getStatus(),
                                respVO == null ? null : respVO.getPayload());
                        return error(1_002_090_135, "网络开锁失败，设备已离线");
                    }

                    log.warn("【C端RCU远程开锁】未收到B1/B4回包，但未查到设备真实离线；本次按指令已下发成功返回，避免网络开锁成功后误弹密码，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, reason={}, message={}, status={}, payload={}",
                            reqVO.getStoreId(),
                            reqVO.getRoomId(),
                            reqVO.getOrderId(),
                            bind.getId(),
                            bind.getBeancommDeviceType(),
                            bind.getBindRole(),
                            firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()),
                            maskPhone(reqVO.getPhone()),
                            reqVO.getReason(),
                            failMessage,
                            respVO == null ? null : respVO.getStatus(),
                            respVO == null ? null : respVO.getPayload());
                }

                if (!Boolean.TRUE.equals(respVO.getSuccess())) {
                    String failMessage = StrUtil.blankToDefault(respVO.getMessage(), "RCU远程开锁指令下发失败");
                    log.warn("【C端RCU远程开锁】候选通道已返回失败，不再继续尝试其它候选，避免同一次网络开锁触发多次A4，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, reason={}, message={}",
                            reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind.getId(), bind.getBeancommDeviceType(), bind.getBindRole(),
                            firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), maskPhone(reqVO.getPhone()), reqVO.getReason(), failMessage);
                    return error(1_002_090_133, failMessage);
                }
                log.info("【C端RCU远程开锁】远程普通开门指令已下发，已禁止自动重发和候选通道兜底，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, reason={}, message={}",
                        reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind.getId(), bind.getBeancommDeviceType(), bind.getBindRole(),
                        firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), maskPhone(reqVO.getPhone()), reqVO.getReason(), respVO.getMessage());
                return success(respVO);
            } catch (Exception e) {
                lastError = e;
                log.warn("【C端RCU远程开锁】候选通道开门失败，继续尝试下一个，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, error={}",
                        reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind.getId(), bind.getBeancommDeviceType(), bind.getBindRole(),
                        firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), e.getMessage(), e);
            }
        }

        String message = lastError == null ? "RCU远程开锁失败" : StrUtil.blankToDefault(lastError.getMessage(), "RCU远程开锁失败");
        return error(1_002_090_133, message);
    }

    private BeancommRemoteControlRespVO doOpen(InternalDoorLockOpenReqVO reqVO, RoomDeviceBindDO bind, String command) {
        if (isDoorLockPlugCardOrDryContact(bind)) {
            BeancommDevicePassthroughReqVO passthroughReqVO = new BeancommDevicePassthroughReqVO();
            passthroughReqVO.setStoreId(reqVO.getStoreId());
            passthroughReqVO.setRoomId(reqVO.getRoomId());
            passthroughReqVO.setOrderId(reqVO.getOrderId());
            passthroughReqVO.setBindId(bind.getId());
            passthroughReqVO.setCommand(command);
            passthroughReqVO.setPlatformSource(resolveInternalPlatformSource(reqVO.getPlatformSource()));
            passthroughReqVO.setUploadUser(reqVO.getPhone());
            return beancommOpenService.controlDevicePassthrough(passthroughReqVO);
        }

        BeancommDoorLockPassthroughReqVO doorLockReqVO = new BeancommDoorLockPassthroughReqVO();
        doorLockReqVO.setStoreId(reqVO.getStoreId());
        doorLockReqVO.setRoomId(reqVO.getRoomId());
        doorLockReqVO.setOrderId(reqVO.getOrderId());
        doorLockReqVO.setBindId(bind.getId());
        doorLockReqVO.setCommand(command);
        doorLockReqVO.setLockMac(reqVO.getDeviceMac());
        doorLockReqVO.setPlatformSource(resolveInternalPlatformSource(reqVO.getPlatformSource()));
        doorLockReqVO.setUploadUser(reqVO.getPhone());
        return beancommOpenService.controlDoorLockPassthrough(doorLockReqVO);
    }

    private String resolveInternalPlatformSource(String platformSource) {
        String value = StrUtil.trimToNull(platformSource);
        if (StrUtil.equalsIgnoreCase(value, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU)) {
            return LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU;
        }
        // 该内部接口只给 profileapi/C端兜底调用，未传时也按 C端RCU 下发落日志，不能显示成笼统“RCU网关”。
        return LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU;
    }

    private boolean isCClientRcu(String platformSource) {
        String value = StrUtil.trimToEmpty(platformSource);
        return StrUtil.isBlank(value)
                || StrUtil.equalsIgnoreCase(value, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU);
    }

    private boolean isRcuAckSuccess(BeancommRemoteControlRespVO respVO) {
        if (respVO == null || respVO.getPayload() == null) {
            return false;
        }

        Object received = respVO.getPayload().get("rcuAckReceived");
        Object success = respVO.getPayload().get("rcuAckSuccess");

        return Boolean.TRUE.equals(received) && Boolean.TRUE.equals(success);
    }


    private boolean isRcuActuallyOffline(BeancommRemoteControlRespVO respVO) {
        if (respVO == null) {
            return true;
        }
        Map<String, Object> status = respVO.getStatus();
        if (status == null || status.isEmpty()) {
            // 没有状态回查结果时，只能说明“不确定”，不能当成真实离线。
            return false;
        }

        Object missing = firstStatusValue(status, "_beancommStatusMissing", "statusMissing");
        if (isTrueValue(missing)) {
            return true;
        }

        Object online = firstStatusValue(status,
                "_beancommOnline", "online", "isOnline", "is_online", "deviceOnline", "device_online");
        if (online != null) {
            return isFalseValue(online);
        }

        String statusText = String.valueOf(status).toLowerCase(Locale.ROOT);
        return statusText.contains("offline")
                || statusText.contains("off_line")
                || statusText.contains("离线")
                || statusText.contains("断线")
                || statusText.contains("断电");
    }

    private Object firstStatusValue(Map<String, Object> status, String... keys) {
        if (status == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            if (key == null) {
                continue;
            }
            if (status.containsKey(key)) {
                return status.get(key);
            }
            for (Map.Entry<String, Object> entry : status.entrySet()) {
                if (entry != null && entry.getKey() != null && key.equalsIgnoreCase(entry.getKey())) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private boolean isTrueValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return Boolean.TRUE.equals(value);
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() != 0;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return "true".equals(text)
                || "1".equals(text)
                || "yes".equals(text)
                || "y".equals(text)
                || "online".equals(text)
                || "on".equals(text)
                || "在线".equals(text);
    }

    private boolean isFalseValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return Boolean.FALSE.equals(value);
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() == 0;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return "false".equals(text)
                || "0".equals(text)
                || "no".equals(text)
                || "n".equals(text)
                || "offline".equals(text)
                || "off".equals(text)
                || "离线".equals(text)
                || "断线".equals(text)
                || "断电".equals(text);
    }

    private String getRcuAckFailMessage(BeancommRemoteControlRespVO respVO) {
        if (respVO == null || respVO.getPayload() == null) {
            return "网络开锁暂未收到门锁执行回包，设备可能已离线";
        }

        Object message = respVO.getPayload().get("rcuAckMessage");
        if (message != null && StrUtil.isNotBlank(String.valueOf(message))) {
            return String.valueOf(message);
        }

        return "网络开锁暂未收到门锁执行回包，设备可能已离线";
    }

    private CommonResult<BeancommRemoteControlRespVO> validateOrderRoomIfPresent(InternalDoorLockOpenReqVO reqVO) {
        if (reqVO.getOrderId() == null) {
            return null;
        }
        LiveOrderDO order = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .select(LiveOrderDO::getId, LiveOrderDO::getStoreId, LiveOrderDO::getRoomId, LiveOrderDO::getStatus)
                .eq(LiveOrderDO::getId, reqVO.getOrderId())
                .eq(LiveOrderDO::getStoreId, reqVO.getStoreId())
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));
        if (order == null) {
            return error(1_002_090_107, "入住单不存在，或订单不属于当前门店");
        }
        if (!Objects.equals(order.getRoomId(), reqVO.getRoomId())) {
            log.warn("【C端RCU远程开锁】订单房间与请求房间不一致，拒绝远程开门，storeId={}, orderId={}, orderRoomId={}, requestRoomId={}, phone={}",
                    reqVO.getStoreId(), reqVO.getOrderId(), order.getRoomId(), reqVO.getRoomId(), maskPhone(reqVO.getPhone()));
            return error(1_002_090_134, "入住单房间与远程开锁房间不一致");
        }
        return null;
    }

    private List<RoomDeviceBindDO> selectRemoteOpenBindCandidates(Long storeId, Long roomId) {
        List<RoomDeviceBindDO> bindList = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .orderByAsc(RoomDeviceBindDO::getDeviceType)
                .orderByAsc(RoomDeviceBindDO::getId));

        List<RoomDeviceBindDO> candidates = new ArrayList<>();
        if (bindList == null || bindList.isEmpty()) {
            log.warn("【C端RCU远程开锁】房间没有绑定设备，storeId={}, roomId={}", storeId, roomId);
            return candidates;
        }

        RoomDeviceBindDO onlineGateway = null;
        boolean hasGateway = false;
        for (RoomDeviceBindDO bind : bindList) {
            if (isRemoteGateway(bind)) {
                hasGateway = true;
                if (isBeancommOnline(bind)) {
                    onlineGateway = bind;
                    break;
                }
            }
        }

        if (onlineGateway == null) {
            if (hasGateway) {
                log.warn("【C端RCU远程开锁】房间有网关但网关不在线，禁止网络开锁，storeId={}, roomId={}", storeId, roomId);
            } else {
                log.warn("【C端RCU远程开锁】房间未绑定网关，禁止网络开锁，storeId={}, roomId={}", storeId, roomId);
            }
            return candidates;
        }

        for (RoomDeviceBindDO bind : bindList) {
            if (bind == null || StrUtil.isBlank(firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()))) {
                continue;
            }
            if (!isDoorLockPlugCardOrDryContact(bind)) {
                continue;
            }
            if (!isBeancommOnline(bind)) {
                log.warn("【C端RCU远程开锁】门锁相关插卡取电/干接点离线，跳过，storeId={}, roomId={}, bindId={}, mac={}, type={}, role={}",
                        storeId, roomId, bind.getId(), firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()),
                        bind.getBeancommDeviceType(), bind.getBindRole());
                continue;
            }
            if (!isChildBelongsToGateway(bind, onlineGateway)) {
                log.warn("【C端RCU远程开锁】插卡取电/干接点未关联当前在线网关，跳过，storeId={}, roomId={}, bindId={}, mac={}, gatewayBindId={}, onlineGatewayBindId={}",
                        storeId, roomId, bind.getId(), firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()),
                        bind.getGatewayBindId(), onlineGateway.getId());
                continue;
            }
            candidates.add(bind);
        }

        if (candidates.isEmpty()) {
            log.warn("【C端RCU远程开锁】没有可用的在线门锁插卡取电/干接点，禁止网络开锁，storeId={}, roomId={}, onlineGatewayBindId={}",
                    storeId, roomId, onlineGateway.getId());
            return candidates;
        }

        candidates.sort(Comparator.comparingInt(this::candidateScore).reversed());
        return candidates;
    }

    private int candidateScore(RoomDeviceBindDO bind) {
        int score = 0;
        if (isDoorLockPlugCardOrDryContact(bind)) {
            score += 1000;
        }
        if (isDoorLockModuleOrMaster(bind)) {
            score += 700;
        }
        if ("online".equalsIgnoreCase(StrUtil.trimToEmpty(bind.getBeancommOnlineStatus()))) {
            score += 100;
        }
        if (Integer.valueOf(1).equals(bind.getPrimaryFlag())) {
            score += 20;
        }
        Integer positionNo = bind.getPositionNo();
        if (positionNo != null && positionNo > 0) {
            score += Math.max(0, 10 - positionNo);
        }
        return score;
    }

    private boolean isRemoteGateway(RoomDeviceBindDO bind) {
        if (bind == null) {
            return false;
        }
        String type = StrUtil.trimToEmpty(bind.getBeancommDeviceType()).toLowerCase(Locale.ROOT);
        String role = StrUtil.trimToEmpty(bind.getBindRole()).toUpperCase(Locale.ROOT);
        Integer deviceType = bind.getDeviceType();
        return BEANCOMM_TYPE_GATEWAY.equals(type)
                || BIND_ROLE_GATEWAY.equals(role)
                || Integer.valueOf(7).equals(deviceType);
    }

    private boolean isBeancommOnline(RoomDeviceBindDO bind) {
        return bind != null && "online".equalsIgnoreCase(StrUtil.trimToEmpty(bind.getBeancommOnlineStatus()));
    }

    private boolean isChildBelongsToGateway(RoomDeviceBindDO child, RoomDeviceBindDO gateway) {
        if (child == null || gateway == null) {
            return false;
        }

        // 1. 新数据：优先按网关绑定 ID 判断。
        if (child.getGatewayBindId() != null) {
            return Objects.equals(child.getGatewayBindId(), gateway.getId());
        }

        // 2. 新数据：其次按网关设备 ID 判断。
        if (child.getGatewayDeviceId() != null) {
            return Objects.equals(child.getGatewayDeviceId(), gateway.getDeviceId());
        }

        // 3. 新数据：再次按网关 MAC 判断。
        String childGatewayMac = normalizeMac(child.getGatewayMac());
        String gatewayMac = normalizeMac(firstNotBlank(gateway.getBeancommMac(), gateway.getDeviceMac(), gateway.getActiveDeviceMac()));
        if (StrUtil.isNotBlank(childGatewayMac)) {
            return StrUtil.isNotBlank(gatewayMac) && childGatewayMac.equalsIgnoreCase(gatewayMac);
        }

        /**
         * 4. 兼容历史/翼数同步数据。
         *
         * profileapi 的 /api/lock/remote-eligibility 已经允许“同门店 + 同房间 + 在线网关 + 在线门锁插卡取电”作为网络开锁能力。
         * 但这里原来只认 gateway_bind_id / gateway_device_id / gateway_mac，导致 805 这类历史绑定数据：
         * 预检 available=true，真正调用 PC 后台时却找不到候选 RCU 设备。
         *
         * 因此内部开门接口必须和预检接口保持一致：如果子设备和网关同属于一个 roomId，且前面已经确认
         * 网关在线、子设备在线，就允许作为当前网关下的开门候选。
         */
        return Objects.equals(child.getStoreId(), gateway.getStoreId())
                && Objects.equals(child.getRoomId(), gateway.getRoomId());
    }

    private String normalizeMac(String mac) {
        if (StrUtil.isBlank(mac)) {
            return "";
        }
        return mac.replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase(Locale.ROOT);
    }

    private boolean isDoorLockPlugCardOrDryContact(RoomDeviceBindDO bind) {
        String type = StrUtil.trimToEmpty(bind.getBeancommDeviceType()).toLowerCase(Locale.ROOT);
        String role = StrUtil.trimToEmpty(bind.getBindRole()).toUpperCase(Locale.ROOT);
        boolean typeOk = BEANCOMM_TYPE_PLUG_CARD.equals(type) || BEANCOMM_TYPE_DRY_CONTACT.equals(type);
        boolean roleOk = BIND_ROLE_POWER_SWITCH.equals(role) || BIND_ROLE_DRY_CONTACT.equals(role);
        return (typeOk || roleOk) && buildDoorLockIdentityText(bind).contains("门锁");
    }

    private boolean isDoorLockModuleOrMaster(RoomDeviceBindDO bind) {
        String role = StrUtil.trimToEmpty(bind.getBindRole()).toUpperCase(Locale.ROOT);
        Integer deviceType = bind.getDeviceType();
        return BIND_ROLE_MASTER_LOCK.equals(role)
                || BIND_ROLE_DOOR_LOCK_MODULE.equals(role)
                || Integer.valueOf(1).equals(deviceType)
                || Integer.valueOf(3).equals(deviceType);
    }

    private String buildDoorLockIdentityText(RoomDeviceBindDO bind) {
        if (bind == null) {
            return "";
        }
        return String.join(" ",
                StrUtil.trimToEmpty(bind.getProductName()),
                StrUtil.trimToEmpty(bind.getBeancommDeviceName()),
                StrUtil.trimToEmpty(bind.getBeancommDeviceType()),
                StrUtil.trimToEmpty(bind.getBindRole()),
                StrUtil.trimToEmpty(bind.getBeancommRawJson()),
                StrUtil.trimToEmpty(bind.getBeancommLastStatus())
        );
    }

    private String normalizeCommand(String command) {
        String value = StrUtil.trimToEmpty(command).toLowerCase(Locale.ROOT).replace("-", "_");
        if (StrUtil.isBlank(value)
                || "open".equals(value)
                || "normal".equals(value)
                || "normal_open".equals(value)
                || "ordinary".equals(value)
                || "ordinary_open".equals(value)
                || "common".equals(value)
                || "common_open".equals(value)
                || "0d".equals(value)
                || "普通".equals(value)
                || "普通开门".equals(value)) {
            return COMMAND_NORMAL;
        }
        if (COMMAND_EMERGENCY.equals(value)
                || "emergency_open".equals(value)
                || "urgent".equals(value)
                || "urgent_open".equals(value)
                || "0e".equals(value)
                || "应急".equals(value)
                || "应急开门".equals(value)) {
            return COMMAND_EMERGENCY;
        }
        return COMMAND_NORMAL;
    }

    private boolean checkToken(String token) {
        if (StrUtil.isBlank(profileApiToken)) {
            return true;
        }
        return StrUtil.equals(profileApiToken.trim(), StrUtil.trimToEmpty(token));
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String maskPhone(String phone) {
        if (StrUtil.isBlank(phone) || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    @Data
    public static class InternalDoorLockOpenReqVO {
        @NotNull(message = "门店ID不能为空")
        private Long storeId;
        @NotNull(message = "房间ID不能为空")
        private Long roomId;
        private Long orderId;
        private String phone;
        private String deviceMac;
        /** C端默认 normal，内部接口保留字段方便将来扩展。 */
        private String command;
        private String reason;
        /** C_CLIENT_RCU=C端小程序RCU下发；ADMIN_RCU=后台RCU下发。 */
        private String platformSource;
    }
}
