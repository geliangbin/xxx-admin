package com.nexloko.lkl.module.hotel.controller.admin.beancomm;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.internal.LocalProfileApiBridgeAccess;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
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

    @Value("${lkl.internal.loopback-port:48080}")
    private int loopbackPort;

    @PostMapping("/door-lock/open")
    @Operation(summary = "C端小程序RCU远程开锁", description = "内部接口：profileapi 权限校验通过后调用；自动选择房间内门锁-插卡取电/干接点或门锁模块，默认普通开门。")
    public CommonResult<BeancommRemoteControlRespVO> openDoorLock(@Valid @RequestBody InternalDoorLockOpenReqVO reqVO,
                                                                  HttpServletRequest request) {
        if (!LocalProfileApiBridgeAccess.isLocal(request, loopbackPort)) {
            log.warn("【C端RCU远程开锁桥接】非本机请求拒绝，port={}, remoteAddr={}",
                    request.getLocalPort(), request.getRemoteAddr());
            return error(403, "内部桥接仅允许本机访问");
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
                // C端网络开锁必须在真正下发 A0/A4 前做一次翼数实时状态回查。
                // 这样网关/插卡取电刚刚断电、数据库还没被定时任务同步离线时，点一次就能拦住。
                if (isCClientRcu(reqVO.getPlatformSource())) {
                    BeancommRemoteControlRespVO offlineResp = checkActualOnlineBeforeOpen(reqVO, bind);
                    if (offlineResp != null) {
                        return success(offlineResp);
                    }
                }

                BeancommRemoteControlRespVO respVO = doOpen(reqVO, bind, command);

                /**
                 * C端小程序网络开锁必须区分两件事：
                 * 1）真实设备/网关/插卡取电已经离线：返回 actualOffline，前端进入密码/蓝牙兜底，且本页不再重复网络开锁；
                 * 2）A0/A4 已经成功下发，但等待窗口内没有匹配到 B1/B4：不能判定网络不可用。
                 *
                 * 说明：生产环境 B1/B4 可能延迟、丢失或日志匹配慢，但门锁实际已经动作。
                 * 如果把“未匹配到 B1/B4”直接返回 noAck，小程序就会出现“网络开锁成功后又弹密码框/网络不可用”。
                 */
                // C端只以 A4 下发确认作为页面完成条件；实际 B1/B4 继续异步落日志。
                // 只有下发失败或明确收到 B1 执行失败时才走失败分支。
                if (isCClientRcu(reqVO.getPlatformSource())
                        && (!Boolean.TRUE.equals(respVO.getSuccess()) || isRcuAckExplicitFailure(respVO))) {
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
                        return success(buildActualOfflineResp(reqVO, bind, "网络开锁失败，设备已离线", respVO, null));
                    }

                    /**
                     * 场景2核心修复：真实设备已经断电但后台数据库仍 online 时，A0/A4 可能仍然得到“已下发/code=0”，
                     * 但等待窗口内没有 B1/B4。此时不能直接 markRcuAcceptedPending，否则小程序会继续反复点网络开锁。
                     *
                     * 这里必须再实时回查翼数 /room/status：
                     * - 明确离线/查不到目标设备：返回 actualOffline，前端置灰并弹密码/回蓝牙；
                     * - 状态不确定/查询异常：返回 noAck，前端同样禁止本页重复网络开锁；
                     * - 只有网关和下发通道都明确 online，才按“已下发但 B1/B4 暂未匹配”处理，不弹密码。
                     */
                    BeancommRemoteControlRespVO noAckCheckResp = verifyRemotePathAfterNoAck(reqVO, bind, respVO, failMessage);
                    if (noAckCheckResp != null) {
                        return success(noAckCheckResp);
                    }

                    log.info("【C端RCU远程开锁】A0/A4已下发但B1/B4未匹配；即使状态快照在线，C端也必须返回RESULT_UNKNOWN，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, reason={}, message={}, status={}, payload={}",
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
                    // 在线快照不等于物理执行 ACK：无确认则结束等待、引导用户确认门锁。
                    return success(buildRemoteNoAckResp(reqVO, bind,
                            "开锁结果未确认，请核实门锁状态后使用备用开锁方式", respVO));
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
                if (isCClientRcu(reqVO.getPlatformSource())) {
                    log.warn("【C端RCU远程开锁】C端候选通道开门异常，按真实链路不可用返回，不继续尝试其它候选，避免同一次点击重复A4，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, error={}",
                            reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind.getId(), bind.getBeancommDeviceType(), bind.getBindRole(),
                            firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), e.getMessage(), e);
                    // 调用链异常不等于设备确实离线；A4 可能已送达，必须向上层报告结果不确定。
                    return success(buildRemoteNoAckResp(reqVO, bind,
                            "网络开锁执行状态无法确认，请核实门锁后再决定备用开锁方式", null));
                }
                log.warn("【C端RCU远程开锁】候选通道开门失败，继续尝试下一个，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, error={}",
                        reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind.getId(), bind.getBeancommDeviceType(), bind.getBindRole(),
                        firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), e.getMessage(), e);
            }
        }

        String message = lastError == null ? "RCU远程开锁失败" : StrUtil.blankToDefault(lastError.getMessage(), "RCU远程开锁失败");
        return error(1_002_090_133, message);
    }

    @PostMapping("/door-lock/actual-status")
    @Operation(summary = "C端小程序RCU远程开锁前实时状态检查", description = "内部接口：只查翼数实时状态，不下发A0/A4；用于数据库在线但真实设备断电时，点一次即拦截网络开锁。")
    public CommonResult<BeancommRemoteControlRespVO> checkDoorLockActualStatus(@Valid @RequestBody InternalDoorLockOpenReqVO reqVO,
                                                                               HttpServletRequest request) {
        if (!LocalProfileApiBridgeAccess.isLocal(request, loopbackPort)) {
            log.warn("【C端RCU远程开锁桥接】非本机请求拒绝，port={}, remoteAddr={}",
                    request.getLocalPort(), request.getRemoteAddr());
            return error(403, "内部桥接仅允许本机访问");
        }

        CommonResult<BeancommRemoteControlRespVO> orderCheck = validateOrderRoomIfPresent(reqVO);
        if (orderCheck != null) {
            return orderCheck;
        }

        List<RoomDeviceBindDO> candidates = selectRemoteOpenBindCandidates(reqVO.getStoreId(), reqVO.getRoomId());
        if (candidates.isEmpty()) {
            log.warn("【C端RCU远程开锁状态检查】数据库侧没有可用网络通道，storeId={}, roomId={}, orderId={}, phone={}, lockMac={}",
                    reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), maskPhone(reqVO.getPhone()), reqVO.getDeviceMac());
            return success(buildActualOfflineResp(reqVO, null, "当前房间网络开锁通道不可用", null, null));
        }

        RoomDeviceBindDO bind = candidates.get(0);
        BeancommRemoteControlRespVO offlineResp = checkActualOnlineBeforeOpen(reqVO, bind);
        if (offlineResp != null) {
            return success(offlineResp);
        }
        return success(buildActualOnlineResp(reqVO, bind));
    }

    private BeancommRemoteControlRespVO checkActualOnlineBeforeOpen(InternalDoorLockOpenReqVO reqVO, RoomDeviceBindDO bind) {
        try {
            // 1）先查网关真实在线。只查数据库 online 不够：网关刚断电时，定时任务还没同步，DB 仍可能是 online。
            RoomDeviceBindDO gatewayBind = selectOnlineGatewayBind(reqVO.getStoreId(), reqVO.getRoomId());
            if (gatewayBind == null) {
                return buildActualOfflineResp(reqVO, bind, "房间没有在线翼数网关，禁止下发", null, null);
            }
            if (gatewayBind != null) {
                BeancommRemoteControlRespVO gatewayStatusVO = beancommOpenService.getDeviceStatus(reqVO.getStoreId(), reqVO.getRoomId(), gatewayBind.getId(), reqVO.getOrderId());
                if (isRcuActuallyOffline(gatewayStatusVO)) {
                    String message = "网络开锁失败，网关设备已离线";
                    log.warn("【C端RCU远程开锁】下发前实时状态已确认网关离线，直接返回兜底，storeId={}, roomId={}, orderId={}, gatewayBindId={}, gatewayMac={}, phone={}, status={}, payload={}",
                            reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), gatewayBind.getId(),
                            firstNotBlank(gatewayBind.getBeancommMac(), gatewayBind.getDeviceMac(), gatewayBind.getActiveDeviceMac()),
                            maskPhone(reqVO.getPhone()), gatewayStatusVO == null ? null : gatewayStatusVO.getStatus(),
                            gatewayStatusVO == null ? null : gatewayStatusVO.getPayload());
                    return buildActualOfflineResp(reqVO, gatewayBind, message, gatewayStatusVO, null);
                }
                if (!isRcuDefinitelyOnline(gatewayStatusVO)) {
                    return buildRemoteNoAckResp(reqVO, gatewayBind,
                            "翼数网关实时状态未知，已阻止本次开锁下发", gatewayStatusVO);
                }
            }

            // 2）再查真正下发通道（门锁相关插卡取电/干接点）的实时在线。
            BeancommRemoteControlRespVO statusVO = beancommOpenService.getDeviceStatus(reqVO.getStoreId(), reqVO.getRoomId(), bind.getId(), reqVO.getOrderId());
            if (isRcuActuallyOffline(statusVO)) {
                String message = "网络开锁失败，插卡取电/干接点设备已离线";
                log.warn("【C端RCU远程开锁】下发前实时状态已确认下发通道离线，直接返回兜底，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, status={}, payload={}",
                        reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind.getId(), bind.getBeancommDeviceType(), bind.getBindRole(),
                        firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), maskPhone(reqVO.getPhone()),
                        statusVO == null ? null : statusVO.getStatus(), statusVO == null ? null : statusVO.getPayload());
                return buildActualOfflineResp(reqVO, bind, message, statusVO, null);
            }
            if (!isRcuDefinitelyOnline(statusVO)) {
                return buildRemoteNoAckResp(reqVO, bind,
                        "翼数下发设备实时状态未知，已阻止本次开锁下发", statusVO);
            }
            return null;
        } catch (Exception e) {
            log.warn("【C端RCU远程开锁】下发前实时状态检查失败，按设备离线/链路不可用处理，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, error={}",
                    reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind == null ? null : bind.getId(), bind == null ? null : bind.getBeancommDeviceType(), bind == null ? null : bind.getBindRole(),
                    bind == null ? null : firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()), maskPhone(reqVO.getPhone()), e.getMessage(), e);
            return buildRemoteNoAckResp(reqVO, bind,
                    "翼数实时状态检查异常，无法确认设备是否在线，本次不下发开锁", null);
        }
    }

    private BeancommRemoteControlRespVO verifyRemotePathAfterNoAck(InternalDoorLockOpenReqVO reqVO, RoomDeviceBindDO bind,
                                                                     BeancommRemoteControlRespVO sourceResp, String failMessage) {
        try {
            RoomDeviceBindDO gatewayBind = selectOnlineGatewayBind(reqVO.getStoreId(), reqVO.getRoomId());
            if (gatewayBind == null) {
                return buildRemoteNoAckResp(reqVO, bind, "网络开锁未收到设备响应，且未找到在线网关，已切换到备用开锁方式", sourceResp);
            }

            BeancommRemoteControlRespVO gatewayStatusVO = beancommOpenService.getDeviceStatus(reqVO.getStoreId(), reqVO.getRoomId(), gatewayBind.getId(), reqVO.getOrderId());
            if (isRcuActuallyOffline(gatewayStatusVO)) {
                return buildActualOfflineResp(reqVO, gatewayBind, "网络开锁失败，网关设备已离线", gatewayStatusVO, null);
            }
            if (!isRcuDefinitelyOnline(gatewayStatusVO)) {
                return buildRemoteNoAckResp(reqVO, bind, "网络开锁未收到设备响应，网关状态不确定，已切换到备用开锁方式", sourceResp);
            }

            BeancommRemoteControlRespVO channelStatusVO = beancommOpenService.getDeviceStatus(reqVO.getStoreId(), reqVO.getRoomId(), bind.getId(), reqVO.getOrderId());
            if (isRcuActuallyOffline(channelStatusVO)) {
                return buildActualOfflineResp(reqVO, bind, "网络开锁失败，插卡取电/干接点设备已离线", channelStatusVO, null);
            }
            if (!isRcuDefinitelyOnline(channelStatusVO)) {
                return buildRemoteNoAckResp(reqVO, bind, "网络开锁未收到设备响应，下发通道状态不确定，已切换到备用开锁方式", sourceResp);
            }

            return null;
        } catch (Exception e) {
            log.warn("【C端RCU远程开锁】未收到B1/B4后状态复查异常，按本次网络无响应处理，禁止小程序反复点击网络开锁，storeId={}, roomId={}, orderId={}, bindId={}, type={}, role={}, beancommMac={}, phone={}, reason={}, message={}, error={}",
                    reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), bind == null ? null : bind.getId(),
                    bind == null ? null : bind.getBeancommDeviceType(), bind == null ? null : bind.getBindRole(),
                    bind == null ? null : firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()),
                    maskPhone(reqVO.getPhone()), reqVO.getReason(), failMessage, e.getMessage(), e);
            return buildRemoteNoAckResp(reqVO, bind, "网络开锁未收到设备响应，状态复查失败，已切换到备用开锁方式", sourceResp);
        }
    }

    private BeancommRemoteControlRespVO buildActualOfflineResp(InternalDoorLockOpenReqVO reqVO, RoomDeviceBindDO bind,
                                                              String message, BeancommRemoteControlRespVO statusVO,
                                                              Exception error) {
        BeancommRemoteControlRespVO respVO = new BeancommRemoteControlRespVO();
        respVO.setSuccess(false);
        respVO.setMessage(StrUtil.blankToDefault(message, "网络开锁失败，设备已离线"));
        respVO.setStoreId(reqVO.getStoreId());
        respVO.setRoomId(reqVO.getRoomId());
        respVO.setOrderId(reqVO.getOrderId());
        respVO.setBindId(bind == null ? null : bind.getId());
        respVO.setDeviceMac(bind == null ? reqVO.getDeviceMac() : firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()));
        respVO.setBeancommDeviceType(bind == null ? null : bind.getBeancommDeviceType());
        respVO.setBeancommDeviceName(bind == null ? null : bind.getBeancommDeviceName());
        respVO.setAction("status");
        if (statusVO != null) {
            respVO.setStatus(statusVO.getStatus());
            respVO.setPower(statusVO.getPower());
            respVO.setPowerText(statusVO.getPowerText());
            respVO.setPowerReportTime(statusVO.getPowerReportTime());
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("actualOffline", true);
        payload.put("remoteUnlockActuallyOffline", true);
        payload.put("deviceActuallyOffline", true);
        payload.put("remoteUnlockAvailable", false);
        payload.put("remoteUnlockUnavailableReason", respVO.getMessage());
        payload.put("message", respVO.getMessage());
        if (error != null) {
            payload.put("statusQueryError", error.getMessage());
        }
        respVO.setPayload(payload);
        return respVO;
    }

    private BeancommRemoteControlRespVO buildActualOnlineResp(InternalDoorLockOpenReqVO reqVO, RoomDeviceBindDO bind) {
        BeancommRemoteControlRespVO respVO = new BeancommRemoteControlRespVO();
        respVO.setSuccess(true);
        respVO.setMessage("网络开锁实时状态检查通过");
        respVO.setStoreId(reqVO.getStoreId());
        respVO.setRoomId(reqVO.getRoomId());
        respVO.setOrderId(reqVO.getOrderId());
        respVO.setBindId(bind == null ? null : bind.getId());
        respVO.setDeviceMac(bind == null ? reqVO.getDeviceMac() : firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()));
        respVO.setBeancommDeviceType(bind == null ? null : bind.getBeancommDeviceType());
        respVO.setBeancommDeviceName(bind == null ? null : bind.getBeancommDeviceName());
        respVO.setAction("status");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("actualOffline", false);
        payload.put("remoteUnlockActuallyOffline", false);
        payload.put("deviceActuallyOffline", false);
        payload.put("remoteUnlockAvailable", true);
        payload.put("message", respVO.getMessage());
        respVO.setPayload(payload);
        return respVO;
    }

    private BeancommRemoteControlRespVO buildRemoteNoAckResp(InternalDoorLockOpenReqVO reqVO, RoomDeviceBindDO bind,
                                                             String message, BeancommRemoteControlRespVO sourceResp) {
        BeancommRemoteControlRespVO respVO = new BeancommRemoteControlRespVO();
        respVO.setSuccess(false);
        respVO.setMessage(StrUtil.blankToDefault(message, "网络开锁未收到门锁执行回包，已切换到备用开锁方式"));
        respVO.setStoreId(reqVO.getStoreId());
        respVO.setRoomId(reqVO.getRoomId());
        respVO.setOrderId(reqVO.getOrderId());
        respVO.setBindId(bind == null ? null : bind.getId());
        respVO.setDeviceMac(bind == null ? reqVO.getDeviceMac() : firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()));
        respVO.setBeancommDeviceType(bind == null ? null : bind.getBeancommDeviceType());
        respVO.setBeancommDeviceName(bind == null ? null : bind.getBeancommDeviceName());
        respVO.setAction("passthrough");
        if (sourceResp != null) {
            respVO.setStatus(sourceResp.getStatus());
            respVO.setPower(sourceResp.getPower());
            respVO.setPowerText(sourceResp.getPowerText());
            respVO.setPowerReportTime(sourceResp.getPowerReportTime());
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        if (sourceResp != null && sourceResp.getPayload() != null) {
            payload.putAll(sourceResp.getPayload());
        }
        payload.put("actualOffline", false);
        payload.put("remoteUnlockActuallyOffline", false);
        payload.put("deviceActuallyOffline", false);
        // 如果明确收到了失败回执，必须保留真实 received=true，不可伪造为无回执。
        boolean ackReceived = sourceResp != null && sourceResp.getPayload() != null
                && Boolean.TRUE.equals(sourceResp.getPayload().get("rcuAckReceived"));
        payload.put("remoteUnlockNoAck", !ackReceived);
        payload.put("remoteUnlockAckTimeout", !ackReceived);
        payload.put("rcuAckReceived", ackReceived);
        payload.put("rcuAckSuccess", false);
        payload.put("rcuAckPending", false);
        payload.put("unlockState", ackReceived ? "EXECUTION_FAILED" : "RESULT_UNKNOWN");
        payload.put("remoteUnlockAvailable", false);
        payload.put("remoteUnlockUnavailableReason", respVO.getMessage());
        payload.put("message", respVO.getMessage());
        respVO.setPayload(payload);
        return respVO;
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

    private boolean isRcuAckExplicitFailure(BeancommRemoteControlRespVO respVO) {
        if (respVO == null || respVO.getPayload() == null) {
            return false;
        }
        return Boolean.TRUE.equals(respVO.getPayload().get("rcuAckReceived"))
                && Boolean.FALSE.equals(respVO.getPayload().get("rcuAckSuccess"));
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
            // API 超时、空响应不构成设备真正离线的证据。
            return false;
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
                "_beancommOnline", "online", "isOnline", "is_online", "deviceOnline", "device_online",
                "connected", "isConnected", "connect", "connectStatus", "connectionStatus",
                "netStatus", "networkStatus", "onlineStatus", "deviceStatus", "gatewayStatus");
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

    private boolean isRcuDefinitelyOnline(BeancommRemoteControlRespVO respVO) {
        if (respVO == null) {
            return false;
        }
        Map<String, Object> status = respVO.getStatus();
        if (status == null || status.isEmpty()) {
            return false;
        }

        Object missing = firstStatusValue(status, "_beancommStatusMissing", "statusMissing");
        if (isTrueValue(missing)) {
            return false;
        }

        Object online = firstStatusValue(status,
                "_beancommOnline", "online", "isOnline", "is_online", "deviceOnline", "device_online",
                "connected", "isConnected", "connect", "connectStatus", "connectionStatus",
                "netStatus", "networkStatus", "onlineStatus", "deviceStatus", "gatewayStatus");
        return isTrueValue(online);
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

    private RoomDeviceBindDO selectOnlineGatewayBind(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return null;
        }
        List<RoomDeviceBindDO> bindList = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, 0)
                .orderByDesc(RoomDeviceBindDO::getPrimaryFlag)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .orderByAsc(RoomDeviceBindDO::getDeviceType)
                .orderByAsc(RoomDeviceBindDO::getId));
        if (bindList == null || bindList.isEmpty()) {
            return null;
        }
        for (RoomDeviceBindDO bind : bindList) {
            if (isRemoteGatewayBind(bind) && isBeancommOnline(bind)) {
                return bind;
            }
        }
        return null;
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


    private boolean isRemoteGatewayBind(RoomDeviceBindDO bind) {
        return isRemoteGateway(bind);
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
