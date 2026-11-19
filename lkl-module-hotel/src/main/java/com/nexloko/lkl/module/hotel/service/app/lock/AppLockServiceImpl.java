package com.nexloko.lkl.module.hotel.service.app.lock;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import cn.hutool.json.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LockLogEventReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.LockB0SourceEnum;
import com.nexloko.lkl.module.hotel.enums.LockExecuteResultEnum;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastSnapshotService;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import com.nexloko.lkl.module.hotel.util.LockUtil5;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;

@Service
@Slf4j
public class AppLockServiceImpl implements AppLockService {

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private LogService logService;

    @Resource
    private UnifiedLockLogService unifiedLockLogService;

    @Resource
    private LogMongoRepository logMongoRepository;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    private static final AtomicLong MESSAGE_ID_COUNTER = new AtomicLong(System.currentTimeMillis() % 1000000);

    private static final String CODE_A0 = "A0";
    private static final String CODE_A1 = "A1";
    private static final String CODE_A2 = "A2";
    private static final String CODE_A4 = "A4";
    private static final String CODE_PWD = "PWD";
    private static final String CODE_QRCODE = "QRCODE";
    private static final String A2_FUNCTION_MODE = "09"; // 激活

    @Override
    public LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone,
            String content, String platformSource) {
        return reportLockReply(roomId, storeId, storeCode, deviceMac, phone, content, platformSource, false);
    }

    @Override
    public LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone,
            String content, boolean unifiedLog) {
        return reportLockReply(roomId, storeId, storeCode, deviceMac, phone, content,
                LockLogPlatformConstants.PLATFORM_B_CLIENT, unifiedLog);
    }

    private LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone,
            String content, String platformSource, boolean unifiedLog) {
        log.info("【AppLockService】上报门锁回包: roomId={}, storeId={}, deviceMac={}, content={}, phone={}, platformSource={}",
                roomId, storeId, deviceMac, content, phone, platformSource);

        Long finalStoreId = storeId;
        RoomDO room = null;
        if (roomId != null) {
            room = roomMapper.selectById(roomId);
            if (room != null) {
                finalStoreId = room.getStoreId();
                log.info("【AppLockService】根据roomId获取storeId: roomId={}, storeId={}", roomId, finalStoreId);
            }
        }

        if (!LockLogPlatformConstants.PLATFORM_OPEN_API.equalsIgnoreCase(platformSource)) {
            deviceMac = validateBusinessReplyTarget(room, storeId, deviceMac);
        }

        if (StrUtil.isBlank(content)) {
            return LockReplyRespVO.builder()
                    .resMsg("回包内容为空")
                    .success(false)
                    .build();
        }

        String hex = normalizeHex(content);

        // 校验回包格式：B端直连 BLE 只处理 B0/B1/B2/B3。
        // B4/B5 属于翼数/网关链路，不在 B端蓝牙接口入库，避免误显示“干接点”。
        if (!hex.startsWith("B0") && !hex.startsWith("B1") && !hex.startsWith("B2")
                && !hex.startsWith("B3")) {
            log.warn("【AppLockService】非有效回包格式（B0/B1/B2/B3），跳过处理: content={}", hex);
            return LockReplyRespVO.builder()
                    .resMsg("非有效回包格式，暂不处理")
                    .success(true)
                    .build();
        }

        // 根据回包类型进行不同处理
        String cmd = hex.substring(0, 2);
        try {
            switch (cmd) {
                case "B0":
                    return processB0Reply(hex, deviceMac, room, finalStoreId, phone, storeCode, platformSource, unifiedLog);
                case "B1":
                    return processB1Reply(hex, deviceMac, room, finalStoreId, phone, storeCode, platformSource, unifiedLog);
                case "B2":
                    return processB2Reply(hex, deviceMac, room, finalStoreId, phone, storeCode, platformSource, unifiedLog);
                case "B3":
                    return processB3Reply(hex, deviceMac, room, finalStoreId, phone, storeCode, platformSource, unifiedLog);
                default:
                    return LockReplyRespVO.builder()
                            .resMsg("未知回包类型")
                            .success(true)
                            .build();
            }
        } catch (Exception ex) {
            log.error("【AppLockService】【reportLockReply】【处理回包异常】cmd={}, content={}, error={}", cmd, hex,
                    ex.getMessage(), ex);
            return LockReplyRespVO.builder()
                    .resMsg("处理回包异常")
                    .success(false)
                    .build();
        }
    }

    @Override
    public LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone,
            String content) {
        return reportLockReply(roomId, storeId, storeCode, deviceMac, phone, content,
                LockLogPlatformConstants.PLATFORM_B_CLIENT);
    }

    @Override
    public LockReplyRespVO reportLockBroadcast(LockBroadcastReqVO reqVO, String phone) {
        if (reqVO == null) {
            return LockReplyRespVO.builder().success(false).resMsg("广播上报内容为空").build();
        }
        String deviceMac = normalizeMac(reqVO.getDeviceMac());
        if (!isValidMac(deviceMac)) {
            return LockReplyRespVO.builder().success(false).resMsg("设备MAC不合法").build();
        }

        // Resolve the MAC's actual binding before trusting either client-supplied ID.
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(deviceMac);
        if (bind == null || bind.getStoreId() == null || bind.getRoomId() == null
                || !userStoreService.hasStorePermission(bind.getStoreId())
                || (reqVO.getStoreId() != null && !Objects.equals(reqVO.getStoreId(), bind.getStoreId()))
                || (reqVO.getRoomId() != null && !Objects.equals(reqVO.getRoomId(), bind.getRoomId()))) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        RoomDO room = roomMapper.selectById(bind.getRoomId());
        if (room == null || Boolean.TRUE.equals(room.getDeleted())
                || !Objects.equals(room.getStoreId(), bind.getStoreId())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        Long storeId = room.getStoreId();

        // 发布过的 B 端同样可用完整、可验证的实际广播进入统一服务。
        String rawHex = StrUtil.trimToNull(reqVO.getRawData());
        if (LockBroadcastSnapshotService.isFactoryBroadcast(rawHex)) {
            return LockReplyRespVO.builder().success(true).resMsg("已跳过工厂测试广播").build();
        }
        // 新 B 端已按真实扫描事件上报统一日志，旧电量接口不再重复投影广播。
        if (!Boolean.TRUE.equals(reqVO.getUnifiedLog()) && DeviceTypeEnum.isDoorLock(bind.getDeviceType())
                && LockBroadcastSnapshotService.isVerifiedBroadcast(rawHex, deviceMac)) {
            LockLogEventReqVO event = new LockLogEventReqVO();
            event.setEventId(UUID.randomUUID().toString());
            event.setMac(deviceMac);
            event.setStoreId(storeId);
            event.setRoomId(room.getId());
            event.setRawHex(rawHex);
            event.setObservedAt(System.currentTimeMillis());
            event.setEntrypoint("legacyBroadcast");
            try {
                unifiedLockLogService.recordFromB(event, true);
                return LockReplyRespVO.builder().success(true).resMsg("广播电量已更新").build();
            } catch (RuntimeException ex) {
                log.warn("【AppLockService】旧版广播上报暂未写入统一服务: storeId={}, mac={}", storeId, deviceMac, ex);
            }
        }

        Integer power = reqVO.getPower();
        if (power == null) {
            power = parsePowerHex(reqVO.getPowerHex());
        }
        if (power == null || power < 0 || power > 100) {
            log.info("【AppLockService】【reportLockBroadcast】广播未携带有效电量: mac={}, power={}, powerHex={}, raw={}",
                    deviceMac, reqVO.getPower(), reqVO.getPowerHex(), reqVO.getRawData());
            return LockReplyRespVO.builder().success(true).resMsg("广播无有效电量，已忽略").build();
        }

        updateLockPower(storeId, deviceMac, power, "B端扫描广播");
        log.info(
                "【AppLockService】【reportLockBroadcast】广播电量已更新: roomId={}, storeId={}, mac={}, power={}, phone={}, raw={}",
                room == null ? null : room.getId(), storeId, deviceMac, power, phone, reqVO.getRawData());
        return LockReplyRespVO.builder().success(true).resMsg("广播电量已更新").build();
    }

    private String validateBusinessReplyTarget(RoomDO room, Long requestedStoreId, String requestedMac) {
        if (room == null || Boolean.TRUE.equals(room.getDeleted()) || room.getStoreId() == null
                || !userStoreService.hasStorePermission(room.getStoreId())
                || (requestedStoreId != null && !Objects.equals(requestedStoreId, room.getStoreId()))) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        String mac = normalizeMac(requestedMac);
        RoomDeviceBindDO bind = isValidMac(mac) ? roomDeviceBindMapper.selectActiveByDeviceMac(mac) : null;
        if (bind == null) {
            // Older clients can send an empty/pseudo MAC for B1/B2/B3; use only an actual
            // owned room binding as the fallback, never an arbitrary unbound device.
            mac = resolveRoomMasterLockMac(room, room.getStoreId());
            bind = isValidMac(mac) ? roomDeviceBindMapper.selectActiveByDeviceMac(mac) : null;
        }
        if (bind == null || !Objects.equals(bind.getStoreId(), room.getStoreId())
                || !Objects.equals(bind.getRoomId(), room.getId())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        return mac;
    }

    /**
     * 处理B0回包（通用指令回包）。
     *
     * <p>
     * 关键约束：
     * </p>
     * <ul>
     * <li>B0 是设备回包，日志 cmd 必须保存为 B0，原下发指令保存到 sendCmd；</li>
     * <li>B端直连 BLE 的设备身份优先使用当前连接门锁 MAC，禁止从 B1/B2/B3 业务字段截伪 MAC；</li>
     * <li>A0 对时 B0 不展示为业务日志，但仍然要更新电量。</li>
     * </ul>
     */
    private LockReplyRespVO processB0Reply(String hex, String deviceMac, RoomDO room, Long storeId, String phone,
            String storeCode, String platformSource, boolean unifiedLog) {
        if (hex.length() < 38) {
            return LockReplyRespVO.builder()
                    .resMsg("B0回包长度不足")
                    .success(false)
                    .build();
        }

        String cmd = hex.substring(2, 4);
        String message = hex.substring(4, 10);
        String source = hex.substring(10, 12);
        String executeResult = hex.substring(12, 14);
        String power = hex.substring(14, 16);
        String version = hex.substring(16, 18);
        String time = hex.substring(18, 26);
        String reportDeviceMac = resolveBClientReplyDeviceMac(room, storeId, resolveB0ReplyDeviceMac(hex, deviceMac));
        String crc = hex.length() >= 40 ? hex.substring(hex.length() - 2) : null;

        String utcTimeStr = utcHexToBeijingTimeStr(time);
        Integer powerDecimal = parsePowerHex(power);
        String executeResultText = parseB0ResultName(executeResult);
        String sourceText = parseB0Source(source);

        log.info(
                "【AppLockService】B0解析: originalCmd={}, messageId={}, source={}({}), executeResult={}({}), powerHex={}, powerDecimal={}, version={}, utcHex={}, utcTime={}, deviceMac={}, crc={}",
                cmd, message, source, sourceText, executeResult, executeResultText, power, powerDecimal, version, time,
                utcTimeStr, reportDeviceMac, crc);

        if (powerDecimal != null) {
            updateLockPower(storeId, reportDeviceMac, powerDecimal, "B端B0回包-" + cmd);
        }

        // 旧版本小程序的 A0 对时回包仍沿用原业务规则，统一接口记录新版本实际收到的 A0 回包。
        if (CODE_A0.equalsIgnoreCase(cmd)) {
            log.info("【AppLockService】B端A0对时B0回包已更新电量并忽略入库: messageId={}, deviceMac={}, power={}", message,
                    reportDeviceMac, powerDecimal);
            return LockReplyRespVO.builder()
                    .resMsg("A0对时回包已用于更新电量")
                    .success(true)
                    .build();
        }

        if (unifiedLog) {
            return LockReplyRespVO.builder().resMsg(executeResultText).success(isB0SuccessCode(executeResult)).build();
        }

        if (room == null && StrUtil.isNotBlank(reportDeviceMac)) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(reportDeviceMac);
            if (bind != null) {
                room = roomMapper.selectById(bind.getRoomId());
                storeId = bind.getStoreId();
                log.info("【AppLockService】根据deviceMac找到绑定房间: deviceMac={}, roomId={}, storeId={}", reportDeviceMac,
                        bind.getRoomId(), storeId);
            }
        }

        if (room == null) {
            log.warn("【AppLockService】未找到绑定房间，无法保存B0日志: deviceMac={}", reportDeviceMac);
            return LockReplyRespVO.builder()
                    .resMsg(executeResultText)
                    .success(isB0SuccessCode(executeResult))
                    .build();
        }

        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(room.getStoreId());
            logVO.setDeviceId(room.getId());
            logVO.setRoom(room.getNum());
            logVO.setType(2);
            logVO.setLogScene(platformSource);
            logVO.setPlatformSource(platformSource);
            logVO.setCmd("B0");
            logVO.setSendCmd(cmd);
            logVO.setMessageId(message);
            logVO.setSource(sourceText);
            logVO.setExecuteResult(executeResultText);
            logVO.setPower(powerDecimal == null ? null : powerDecimal + "");
            logVO.setVersion(version);
            logVO.setLockEventTime(parseBeijingDateTime(utcTimeStr));
            logVO.setDeviceMac(reportDeviceMac);
            logVO.setCrc(crc);
            logVO.setContent(hex);
            // contentStr 专门保存原始报文，展示描述放 description，避免解析器把中文文本当 HEX。
            logVO.setContentStr(hex);
            logVO.setDescription(buildB0Description(cmd, message, source, sourceText, executeResult, executeResultText,
                    powerDecimal == null ? -1 : powerDecimal, version, utcTimeStr, reportDeviceMac, hex));
            logVO.setSendTime(LocalDateTime.now());
            logVO.setPhone(phone);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info(
                    "【AppLockService】B0日志保存完成: roomId={}, roomNo={}, deviceMac={}, originalCmd={}, messageId={}, executeResult={}",
                    logVO.getDeviceId(), logVO.getRoom(), logVO.getDeviceMac(), cmd, logVO.getMessageId(),
                    logVO.getExecuteResult());

            // A2指令执行成功时，如果是基准ID设置（0A/0B/0E），更新门店对应基准字段 20260821不更新数据
            // if (CODE_A2.equalsIgnoreCase(cmd) && isB0SuccessCode(executeResult)) {
            // try {
            // updateStoreBaseIdByB0Reply(storeId, message, cmd);
            // } catch (Exception ex) {
            // log.error("【AppLockService】【processB0Reply】【更新门店基准ID失败】storeId={},
            // messageId={}, error={}",
            // storeId, message, ex.getMessage(), ex);
            // }
            // }
        } catch (Exception ex) {
            log.error(
                    "【AppLockService】【processB0Reply】【写入Mongo门锁日志失败】roomId={}, roomNo={}, deviceMac={}, originalCmd={}, messageId={}, error={}",
                    room.getId(), room.getNum(), reportDeviceMac, cmd, message, ex.getMessage(), ex);
        }

        return LockReplyRespVO.builder()
                .resMsg(executeResultText)
                .success(isB0SuccessCode(executeResult))
                .build();
    }

    /**
     * 处理B1回包（物理动作记录回包）。
     *
     * <p>
     * B1 是飞房/非入住外开/入住期非客人开锁的核心依据，必须保存完整原始报文到 contentStr。
     * </p>
     */
    private LockReplyRespVO processB1Reply(String hex, String deviceMac, RoomDO room, Long storeId, String phone,
            String storeCode, String platformSource, boolean unifiedLog) {
        String messageId = extractMessageIdFromReply(hex);
        String reportDeviceMac = resolveBClientReplyDeviceMac(room, storeId, deviceMac);
        B1Fields fields = parseB1Fields(hex);
        String executeResultText = StrUtil.blankToDefault(fields.getResultName(), "B1物理动作回包");
        boolean isSuccess = fields.getResultCode() == null || "01".equals(fields.getResultCode());
        if (!isValidMac(reportDeviceMac) || isProbablyB1PseudoMac(reportDeviceMac)) {
            log.error(
                    "【AppLockService】B1物理记录无法解析到真实门锁MAC，已拒绝入库避免页面出现伪MAC: roomId={}, roomNo={}, requestMac={}, resolvedMac={}, content={}",
                    room == null ? null : room.getId(), room == null ? null : room.getNum(), deviceMac, reportDeviceMac,
                    hex);
            return LockReplyRespVO.builder()
                    .resMsg("B1物理记录缺少真实门锁MAC，已忽略")
                    .success(true)
                    .build();
        }

        if (unifiedLog) {
            return LockReplyRespVO.builder().resMsg(executeResultText).success(isSuccess).build();
        }

        log.info("【AppLockService】B1解析: content={}, deviceMac={}, physical={}({}), operation={}({}), result={}({})",
                hex, reportDeviceMac,
                fields.getPhysicalCode(), fields.getPhysicalName(),
                fields.getOperationCode(), fields.getOperationName(),
                fields.getResultCode(), fields.getResultName());

        if (room == null && StrUtil.isNotBlank(reportDeviceMac)) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(reportDeviceMac);
            if (bind != null) {
                room = roomMapper.selectById(bind.getRoomId());
                storeId = bind.getStoreId();
                log.info("【AppLockService】根据deviceMac找到绑定房间: deviceMac={}, roomId={}, storeId={}", reportDeviceMac,
                        bind.getRoomId(), storeId);
            }
        }

        if (room == null) {
            log.warn("【AppLockService】未找到绑定房间，无法保存B1日志: deviceMac={}", reportDeviceMac);
            return LockReplyRespVO.builder()
                    .resMsg(executeResultText)
                    .success(isSuccess)
                    .build();
        }

        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(room.getStoreId());
            logVO.setDeviceId(room.getId());
            logVO.setRoom(room.getNum());
            logVO.setType(2);
            logVO.setLogScene(platformSource);
            logVO.setPlatformSource(platformSource);
            logVO.setCmd("B1");
            logVO.setSendCmd(null);
            logVO.setMessageId(messageId);
            logVO.setSource("OpenAPI蓝牙上传");
            logVO.setFunctionMode(fields.getPhysicalCode());
            logVO.setExecuteResult(executeResultText);
            logVO.setDeviceMac(reportDeviceMac);
            logVO.setLockEventTime(fields.getEventTime());
            logVO.setContent(fields.getCredentialContent());
            logVO.setContentStr(hex);
            logVO.setDescription(buildB1Description(fields, reportDeviceMac, hex));
            logVO.setSendTime(LocalDateTime.now());
            logVO.setPhone(phone);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info("【AppLockService】B1日志保存完成: roomId={}, deviceMac={}, physical={}, operation={}, result={}",
                    logVO.getDeviceId(), logVO.getDeviceMac(), fields.getPhysicalCode(), fields.getOperationCode(),
                    fields.getResultCode());
        } catch (Exception ex) {
            log.error("【AppLockService】【processB1Reply】【写入Mongo门锁日志失败】deviceMac={}, error={}", reportDeviceMac,
                    ex.getMessage(), ex);
        }

        return LockReplyRespVO.builder()
                .resMsg(executeResultText)
                .success(isSuccess)
                .build();
    }

    /**
     * 处理B4回包（A4干接点开锁执行回调）
     */
    private LockReplyRespVO processB4Reply(String hex, String deviceMac, RoomDO room, Long storeId, String phone,
            String storeCode) {
        String messageId = extractMessageIdFromReply(hex);
        String reportDeviceMac = resolveBClientReplyDeviceMac(room, storeId, deviceMac);
        String resultCode = hex.length() >= 10 ? hex.substring(8, 10) : null;
        String executeResultText = "A4干接点开锁执行回调" + (resultCode != null ? ", 结果码=" + resultCode : "");
        boolean isSuccess = true;

        log.info("【AppLockService】B4解析: content={}, messageId={}, deviceMac={}, resultCode={}", hex, messageId,
                reportDeviceMac, resultCode);

        // 去掉去重检查，每次回包都保存
        // if (StrUtil.isNotBlank(messageId) &&
        // logService.existsByCmdAndMessageIdAndDeviceMac("B4", messageId,
        // reportDeviceMac)) {
        // log.info("【AppLockService】B4回包去重跳过: cmd=B4, messageId={}, deviceMac={}",
        // messageId, reportDeviceMac);
        // return LockReplyRespVO.builder()
        // .resMsg(executeResultText)
        // .success(isSuccess)
        // .build();
        // }

        if (room == null && StrUtil.isNotBlank(reportDeviceMac)) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(reportDeviceMac);
            if (bind != null) {
                room = roomMapper.selectById(bind.getRoomId());
                storeId = bind.getStoreId();
                log.info("【AppLockService】根据deviceMac找到绑定房间: deviceMac={}, roomId={}, storeId={}", reportDeviceMac,
                        bind.getRoomId(), storeId);
            }
        }

        if (room == null) {
            log.warn("【AppLockService】未找到绑定房间，无法保存B4日志: deviceMac={}", reportDeviceMac);
            return LockReplyRespVO.builder()
                    .resMsg(executeResultText)
                    .success(isSuccess)
                    .build();
        }

        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(room.getStoreId());
            logVO.setDeviceId(room.getId());
            logVO.setRoom(room.getNum());
            logVO.setType(2);
            logVO.setLogScene("B_CLIENT");
            logVO.setPlatformSource(LockLogPlatformConstants.PLATFORM_B_CLIENT);
            logVO.setCmd("B4");
            logVO.setSendCmd(hex);
            logVO.setMessageId(messageId);
            logVO.setExecuteResult(executeResultText);
            logVO.setDeviceMac(reportDeviceMac);
            logVO.setContent(hex);
            logVO.setContentStr(buildGenericDescription(hex, "B4 A4干接点开锁执行回调"));
            logVO.setDescription(logVO.getContentStr());
            logVO.setSendTime(LocalDateTime.now());
            logVO.setPhone(phone);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info("【AppLockService】B4日志保存完成: roomId={}, deviceMac={}, messageId={}", logVO.getDeviceId(),
                    logVO.getDeviceMac(), logVO.getMessageId());
        } catch (Exception ex) {
            log.error("【AppLockService】【processB4Reply】【写入Mongo门锁日志失败】deviceMac={}, messageId={}, error={}",
                    reportDeviceMac, messageId, ex.getMessage(), ex);
        }

        return LockReplyRespVO.builder()
                .resMsg(executeResultText)
                .success(isSuccess)
                .build();
    }

    /**
     * 处理B2回包（上传配置信息回包）
     */
    private LockReplyRespVO processB2Reply(String hex, String deviceMac, RoomDO room, Long storeId, String phone,
            String storeCode, String platformSource, boolean unifiedLog) {
        String messageId = extractMessageIdFromReply(hex);
        String reportDeviceMac = resolveBClientReplyDeviceMac(room, storeId, deviceMac);
        String executeResultText = "B2配置信息上传回包";
        boolean isSuccess = true;

        if (unifiedLog) {
            return LockReplyRespVO.builder().resMsg(executeResultText).success(isSuccess).build();
        }

        log.info("【AppLockService】B2解析: content={}, messageId={}, deviceMac={}", hex, messageId, reportDeviceMac);

        // 去掉去重检查，每次回包都保存
        // if (StrUtil.isNotBlank(messageId) &&
        // logService.existsByCmdAndMessageIdAndDeviceMac("B2", messageId,
        // reportDeviceMac)) {
        // log.info("【AppLockService】B2回包去重跳过: cmd=B2, messageId={}, deviceMac={}",
        // messageId, reportDeviceMac);
        // return LockReplyRespVO.builder()
        // .resMsg(executeResultText)
        // .success(isSuccess)
        // .build();
        // }

        if (room == null && StrUtil.isNotBlank(reportDeviceMac)) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(reportDeviceMac);
            if (bind != null) {
                room = roomMapper.selectById(bind.getRoomId());
                storeId = bind.getStoreId();
                log.info("【AppLockService】根据deviceMac找到绑定房间: deviceMac={}, roomId={}, storeId={}", reportDeviceMac,
                        bind.getRoomId(), storeId);
            }
        }

        if (room == null) {
            log.warn("【AppLockService】未找到绑定房间，无法保存B2日志: deviceMac={}", reportDeviceMac);
            return LockReplyRespVO.builder()
                    .resMsg(executeResultText)
                    .success(isSuccess)
                    .build();
        }

        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(room.getStoreId());
            logVO.setDeviceId(room.getId());
            logVO.setRoom(room.getNum());
            logVO.setType(2);
            logVO.setLogScene(platformSource);
            logVO.setPlatformSource(platformSource);
            logVO.setCmd("B2");
            logVO.setSendCmd(hex);
            logVO.setMessageId(messageId);
            logVO.setExecuteResult(executeResultText);
            logVO.setDeviceMac(reportDeviceMac);
            logVO.setContent(hex);
            logVO.setContentStr(buildGenericDescription(hex, "B2 配置信息上传回包"));
            logVO.setDescription(logVO.getContentStr());
            logVO.setSendTime(LocalDateTime.now());
            logVO.setPhone(phone);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info("【AppLockService】B2日志保存完成: roomId={}, deviceMac={}, messageId={}", logVO.getDeviceId(),
                    logVO.getDeviceMac(), logVO.getMessageId());
        } catch (Exception ex) {
            log.error("【AppLockService】【processB2Reply】【写入Mongo门锁日志失败】deviceMac={}, messageId={}, error={}",
                    reportDeviceMac, messageId, ex.getMessage(), ex);
        }

        return LockReplyRespVO.builder()
                .resMsg(executeResultText)
                .success(isSuccess)
                .build();
    }

    /**
     * 处理B3回包（上传凭证值回包）
     */
    private LockReplyRespVO processB3Reply(String hex, String deviceMac, RoomDO room, Long storeId, String phone,
            String storeCode, String platformSource, boolean unifiedLog) {
        String messageId = extractMessageIdFromReply(hex);
        String reportDeviceMac = resolveBClientReplyDeviceMac(room, storeId, deviceMac);
        String executeResultText = "B3凭证值上传回包";
        boolean isSuccess = true;

        if (unifiedLog) {
            return LockReplyRespVO.builder().resMsg(executeResultText).success(isSuccess).build();
        }

        log.info("【AppLockService】B3解析: content={}, messageId={}, deviceMac={}", hex, messageId, reportDeviceMac);

        // 去掉去重检查，每次回包都保存
        // if (StrUtil.isNotBlank(messageId) &&
        // logService.existsByCmdAndMessageIdAndDeviceMac("B3", messageId,
        // reportDeviceMac)) {
        // log.info("【AppLockService】B3回包去重跳过: cmd=B3, messageId={}, deviceMac={}",
        // messageId, reportDeviceMac);
        // return LockReplyRespVO.builder()
        // .resMsg(executeResultText)
        // .success(isSuccess)
        // .build();
        // }

        if (room == null && StrUtil.isNotBlank(reportDeviceMac)) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(reportDeviceMac);
            if (bind != null) {
                room = roomMapper.selectById(bind.getRoomId());
                storeId = bind.getStoreId();
                log.info("【AppLockService】根据deviceMac找到绑定房间: deviceMac={}, roomId={}, storeId={}", reportDeviceMac,
                        bind.getRoomId(), storeId);
            }
        }

        if (room == null) {
            log.warn("【AppLockService】未找到绑定房间，无法保存B3日志: deviceMac={}", reportDeviceMac);
            return LockReplyRespVO.builder()
                    .resMsg(executeResultText)
                    .success(isSuccess)
                    .build();
        }

        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(room.getStoreId());
            logVO.setDeviceId(room.getId());
            logVO.setRoom(room.getNum());
            logVO.setType(2);
            logVO.setLogScene(platformSource);
            logVO.setPlatformSource(platformSource);
            logVO.setCmd("B3");
            logVO.setSendCmd(hex);
            logVO.setMessageId(messageId);
            logVO.setExecuteResult(executeResultText);
            logVO.setDeviceMac(reportDeviceMac);
            logVO.setContent(hex);
            logVO.setContentStr(buildGenericDescription(hex, "B3 凭证值上传回包"));
            logVO.setDescription(logVO.getContentStr());
            logVO.setSendTime(LocalDateTime.now());
            logVO.setPhone(phone);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info("【AppLockService】B3日志保存完成: roomId={}, deviceMac={}, messageId={}", logVO.getDeviceId(),
                    logVO.getDeviceMac(), logVO.getMessageId());
        } catch (Exception ex) {
            log.error("【AppLockService】【processB3Reply】【写入Mongo门锁日志失败】deviceMac={}, messageId={}, error={}",
                    reportDeviceMac, messageId, ex.getMessage(), ex);
        }

        return LockReplyRespVO.builder()
                .resMsg(executeResultText)
                .success(isSuccess)
                .build();
    }

    private B1Fields parseB1Fields(String hex) {
        B1Fields fields = new B1Fields();
        String clean = normalizeHex(hex);
        if (clean.length() >= 10) {
            fields.setEventTime(parseBeijingDateTime(utcHexToBeijingTimeStr(clean.substring(2, 10))));
        }
        if (clean.length() >= 40) {
            fields.setPhysicalCode(clean.substring(16, 18));
            fields.setOperationCode(clean.substring(28, 30));
            fields.setCredentialContent(clean.substring(30, clean.length() - 2));
            fields.setResultCode(clean.substring(clean.length() - 2));
        }
        fields.setPhysicalName(parseB1PhysicalName(fields.getPhysicalCode()));
        fields.setOperationName(parseB1OperationName(fields.getOperationCode()));
        fields.setResultName(parseB0ResultName(fields.getResultCode()));
        return fields;
    }

    private String buildB1Description(B1Fields fields, String deviceMac, String rawHex) {
        if (fields == null) {
            return "B端小程序B1物理动作回包：设备MAC=" + deviceMac + "，原始数据=" + rawHex;
        }
        return String.format("B端小程序B1物理动作回包：物理动作=%s(%s)，操作模式=%s(%s)，执行结果=%s(%s)，发生时间=%s，设备MAC=%s，原始数据=%s",
                StrUtil.blankToDefault(fields.getPhysicalCode(), "--"),
                StrUtil.blankToDefault(fields.getPhysicalName(), "未知物理动作"),
                StrUtil.blankToDefault(fields.getOperationCode(), "--"),
                StrUtil.blankToDefault(fields.getOperationName(), "未知操作模式"),
                StrUtil.blankToDefault(fields.getResultCode(), "--"),
                StrUtil.blankToDefault(fields.getResultName(), "未知执行结果"),
                fields.getEventTime(), deviceMac, rawHex);
    }

    private String parseB1PhysicalName(String code) {
        String c = normalizeHexByte(code);
        if ("01".equals(c))
            return "外开门";
        if ("02".equals(c))
            return "内开门";
        if ("03".equals(c))
            return "钥匙开门";
        if ("04".equals(c))
            return "关门成功";
        if ("05".equals(c))
            return "反锁开启";
        if ("06".equals(c))
            return "反锁关闭";
        if ("07".equals(c))
            return "斜舌出";
        if ("08".equals(c))
            return "斜舌进去";
        if ("09".equals(c))
            return "低于40%电量报警";
        if ("0A".equals(c))
            return "低于20%电量报警";
        if ("0B".equals(c))
            return "假锁预警";
        if ("0C".equals(c))
            return "离合延时暂时关闭";
        if ("0D".equals(c))
            return "离合自动关闭";
        if ("0E".equals(c))
            return "离合电机开启";
        if ("0F".equals(c))
            return "门磁开关舌-开";
        if ("10".equals(c))
            return "门磁开关舌-关";
        return null;
    }

    private String parseB1OperationName(String code) {
        String c = normalizeHexByte(code);
        if ("10".equals(c))
            return "客户卡刷卡";
        if ("11".equals(c))
            return "其他卡刷卡";
        if ("12".equals(c))
            return "楼层卡刷卡";
        if ("13".equals(c))
            return "楼栋卡刷卡";
        if ("14".equals(c))
            return "身份证刷卡";
        if ("15".equals(c))
            return "蓝牙开锁";
        if ("16".equals(c))
            return "密码按键开锁";
        if ("17".equals(c))
            return "扫码开锁";
        if ("18".equals(c))
            return "干接点开锁";
        if ("19".equals(c))
            return "测试A卡";
        if ("1A".equals(c))
            return "测试B卡开锁";
        if ("1B".equals(c))
            return "离线制卡开锁";
        if ("FF".equals(c))
            return "物理动作";
        return null;
    }

    private String normalizeHexByte(String value) {
        String clean = normalizeHex(value);
        if (clean.length() != 2) {
            return null;
        }
        return clean;
    }

    /**
     * 从回包中提取 messageId（序号）。
     *
     * <p>
     * 注意：B1/B5 是门锁物理记录，协议字段里没有“下发指令序号”。旧代码把 UTC 片段当 messageId，
     * 会导致日志误关联，这里统一不为 B1/B5 生成伪 messageId。
     * </p>
     */
    private String extractMessageIdFromReply(String hex) {
        String clean = normalizeHex(hex);
        if (StrUtil.isBlank(clean) || clean.length() < 10) {
            return null;
        }
        if (clean.startsWith("B1") || clean.startsWith("B5")) {
            return null;
        }
        return clean.substring(4, 10);
    }

    /**
     * B端 BLE 上报设备 MAC 解析。
     *
     * <p>
     * B0 回包末尾携带设备 MAC，可以从包内取；B1/B2/B3/B4 不携带设备 MAC，必须使用页面当前连接/上报的设备 MAC。
     * 旧代码对 B1 使用 hex[10,22] 截取，实际截到的是 physical + operation + content 业务字段，
     * 所以页面出现 000C6A0C0102、00029A0C0104 这类“伪 MAC”。
     * </p>
     */
    /**
     * B端小程序直连 BLE 回包设备 MAC 最终裁决。
     *
     * <p>
     * B1/B2/B3 这类回包自身不携带门锁 MAC，前端如果从报文中截取，会把
     * “记录序号 + 物理动作 + 楼栋 + 楼层”误当成 MAC，例如 000C98FF0102。
     * 因此只要本次上报带了 roomId，并且房间当前绑定了主门锁，就必须以后端绑定关系为准。
     * </p>
     */
    private String resolveBClientReplyDeviceMac(RoomDO room, Long storeId, String requestOrPacketMac) {
        // 第一优先级：当前房间绑定的真实门锁。B1/B2/B3 本身不携带 MAC，不能从报文截取。
        String roomMac = resolveRoomMasterLockMac(room, storeId);
        String requestMac = normalizeMac(requestOrPacketMac);
        if (isValidMac(roomMac)) {
            if (isValidMac(requestMac) && !StrUtil.equalsIgnoreCase(roomMac, requestMac)) {
                log.warn("【AppLockService】B端回包MAC已按房间真实门锁纠正: roomId={}, roomNo={}, requestMac={}, roomLockMac={}",
                        room == null ? null : room.getId(), room == null ? null : room.getNum(), requestMac, roomMac);
            }
            return roomMac;
        }

        // 第二优先级：前端当前连接设备 MAC，但必须排除 B1 伪 MAC。
        if (isValidMac(requestMac)) {
            if (isProbablyB1PseudoMac(requestMac)) {
                log.error(
                        "【AppLockService】识别到B1伪MAC，禁止作为设备保存: roomId={}, roomNo={}, requestMac={}, contentFieldHint=记录序号+物理动作+楼栋+楼层",
                        room == null ? null : room.getId(), room == null ? null : room.getNum(), requestMac);
                return null;
            }
            return requestMac;
        }
        return null;
    }

    /**
     * 查询房间当前绑定的真实门锁 MAC。
     *
     * <p>
     * 线上数据里并不一定都规范填了 bind_role=MASTER_LOCK 或 device_type=1，所以这里不能只查一种字段。
     * 否则 B1 会回退到前端传入的伪 MAC（例如 000C9C0C0102）。
     * </p>
     */
    private String resolveRoomMasterLockMac(RoomDO room, Long storeId) {
        if (room == null || room.getId() == null) {
            return null;
        }
        Long sid = storeId != null ? storeId : room.getStoreId();
        if (sid == null) {
            sid = room.getStoreId();
        }
        if (sid == null) {
            return null;
        }

        String mac = null;
        try {
            mac = pickBestLockMac(roomDeviceBindMapper.selectActiveListByRoomId(sid, room.getId()));
        } catch (Exception ex) {
            log.warn("【AppLockService】查询房间全部绑定失败: storeId={}, roomId={}, error={}", sid, room.getId(), ex.getMessage());
        }
        if (isValidMac(mac)) {
            return mac;
        }

        RoomDeviceBindDO bind = null;
        try {
            bind = roomDeviceBindMapper.selectMasterLockByRoomId(sid, room.getId());
        } catch (Exception ex) {
            log.warn("【AppLockService】查询房间主门锁绑定失败: storeId={}, roomId={}, error={}", sid, room.getId(),
                    ex.getMessage());
        }
        if (bind == null) {
            try {
                bind = roomDeviceBindMapper.selectActiveByRoomDeviceType(sid, room.getId(), 1);
            } catch (Exception ex) {
                log.warn("【AppLockService】按设备类型查询房间门锁绑定失败: storeId={}, roomId={}, error={}", sid, room.getId(),
                        ex.getMessage());
            }
        }
        mac = bind == null ? null : normalizeMac(bind.getDeviceMac());
        if (isValidMac(mac)) {
            return mac;
        }
        // 兼容部分接口临时填充到 RoomDO 的非表字段。selectById 通常不会有这些值，但这里保留兜底。
        mac = normalizeMac(room.getMasterLockDeviceMac());
        if (isValidMac(mac)) {
            return mac;
        }
        mac = normalizeMac(room.getDeviceId());
        return isValidMac(mac) && !isProbablyB1PseudoMac(mac) ? mac : null;
    }

    private String pickBestLockMac(List<RoomDeviceBindDO> binds) {
        if (binds == null || binds.isEmpty()) {
            return null;
        }
        for (RoomDeviceBindDO bind : binds) {
            if (isRoomMasterLockBind(bind)) {
                String mac = normalizeMac(bind.getDeviceMac());
                if (isValidMac(mac))
                    return mac;
            }
        }
        for (RoomDeviceBindDO bind : binds) {
            if (bind != null && bind.getDeviceType() != null && bind.getDeviceType() == 1) {
                String mac = normalizeMac(bind.getDeviceMac());
                if (isValidMac(mac))
                    return mac;
            }
        }
        for (RoomDeviceBindDO bind : binds) {
            if (isProductLockBind(bind)) {
                String mac = normalizeMac(bind.getDeviceMac());
                if (isValidMac(mac))
                    return mac;
            }
        }
        return null;
    }

    private boolean isRoomMasterLockBind(RoomDeviceBindDO bind) {
        if (bind == null)
            return false;
        String role = StrUtil.blankToDefault(bind.getBindRole(), "").toUpperCase();
        return StrUtil.contains(role, "MASTER_LOCK");
    }

    private boolean isProductLockBind(RoomDeviceBindDO bind) {
        if (bind == null)
            return false;
        String name = StrUtil.blankToDefault(bind.getProductName(), "");
        return StrUtil.containsIgnoreCase(name, "门锁") || StrUtil.containsIgnoreCase(name, "lock");
    }

    private String resolveBleReplyDeviceMac(String defaultMac) {
        String mac = normalizeMac(defaultMac);
        return isValidMac(mac) && !isProbablyB1PseudoMac(mac) ? mac : null;
    }

    private String resolveB0ReplyDeviceMac(String hex, String defaultMac) {
        // B端直连时，当前连接设备 MAC 最可靠；包内 MAC 只作为兜底，避免历史错误切片再次污染日志设备列。
        String requestMac = resolveBleReplyDeviceMac(defaultMac);
        if (isValidMac(requestMac)) {
            return requestMac;
        }
        String clean = normalizeHex(hex);
        if (clean.startsWith("B0") && clean.length() >= 38) {
            String packetMac = clean.substring(26, 38);
            if (isValidMac(packetMac)) {
                return packetMac;
            }
        }
        if (clean.startsWith("B0") && clean.length() >= 36) {
            String packetMac = clean.substring(24, 36);
            if (isValidMac(packetMac)) {
                return packetMac;
            }
        }
        if (clean.length() >= 12) {
            String packetMac = clean.substring(clean.length() - 12);
            if (isValidMac(packetMac)) {
                return packetMac;
            }
        }
        return requestMac;
    }

    private boolean isProbablyB1PseudoMac(String mac) {
        String value = normalizeMac(mac);
        if (!isValidMacPattern(value)) {
            return false;
        }
        // 典型错误：B1 报文第 10~22 位 = 记录序号3B + 物理动作1B + 楼栋1B + 楼层1B。
        // 例如 000C9C0C0102、000C9BFF0102、000C9A0E0102，绝不是门锁 MAC。
        if (!value.startsWith("000")) {
            return false;
        }
        String physical = value.substring(6, 8);
        if ("FF".equals(physical)) {
            return true;
        }
        try {
            int physicalCode = Integer.parseInt(physical, 16);
            return (physicalCode >= 0x01 && physicalCode <= 0x1F)
                    || (physicalCode >= 0xE0 && physicalCode <= 0xF0);
        } catch (Exception ignore) {
            return false;
        }
    }

    private boolean isValidMacPattern(String mac) {
        return StrUtil.isNotBlank(mac) && mac.matches("(?i)^[0-9a-f]{12}$");
    }

    private boolean isValidMac(String mac) {
        return isValidMacPattern(mac);
    }

    private Integer parsePowerHex(String hexByte) {
        String clean = normalizeHexByte(hexByte);
        if (StrUtil.isBlank(clean)) {
            return null;
        }
        try {
            int value = Integer.parseInt(clean, 16);
            return value >= 0 && value <= 100 ? value : null;
        } catch (Exception ignore) {
            return null;
        }
    }

    private void updateLockPower(Long storeId, String deviceMac, Integer power, String scene) {
        if (power == null || power < 0 || power > 100) {
            return;
        }
        String mac = normalizeMac(deviceMac);
        if (!isValidMac(mac)) {
            log.warn("【AppLockService】【updateLockPower】MAC无效，跳过电量更新: scene={}, mac={}, power={}", scene, deviceMac,
                    power);
            return;
        }
        if (storeId != null) {
            int roomRows = roomMapper.updateRoomPowerByStoreIdAndDeviceId(storeId, String.valueOf(power), mac);
            log.info("【AppLockService】【updateLockPower】房间电量更新: scene={}, storeId={}, mac={}, power={}, rows={}", scene,
                    storeId, mac, power, roomRows);
        }
        try {
            int deviceRows = deviceMapper.update(null, new LambdaUpdateWrapper<DeviceDO>()
                    .set(DeviceDO::getPower, power)
                    .eq(DeviceDO::getDeviceMac, mac)
                    .eq(DeviceDO::getDeleted, false));
            log.info("【AppLockService】【updateLockPower】设备电量更新: scene={}, mac={}, power={}, rows={}", scene, mac, power,
                    deviceRows);
        } catch (Exception ex) {
            log.warn("【AppLockService】【updateLockPower】更新h_device电量失败，不影响主链路: scene={}, mac={}, power={}, error={}",
                    scene, mac, power, ex.getMessage(), ex);
        }
    }

    private String normalizeHex(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase();
    }

    private String normalizeMac(String value) {
        String mac = normalizeHex(value);
        if (mac.length() > 12) {
            mac = mac.substring(mac.length() - 12);
        }
        return mac;
    }

    private String buildGenericDescription(String hex, String prefix) {
        return String.format("%s：原始数据=%s", prefix, hex);
    }

    private String utcHexToBeijingTimeStr(String utcHex) {
        if (StrUtil.isBlank(utcHex) || utcHex.length() != 8) {
            return null;
        }
        try {
            long unixSeconds = Long.parseUnsignedLong(utcHex, 16);
            LocalDateTime beijingTime = LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond(unixSeconds),
                    ZoneOffset.ofHours(8));
            return beijingTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("【AppLockService】UTC时间转换失败: utcHex={}", utcHex, e);
            return null;
        }
    }

    private LocalDateTime parseBeijingDateTime(String dateTimeStr) {
        if (StrUtil.isBlank(dateTimeStr)) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateTimeStr,
                    java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * B0回包成功后，更新门店基准ID字段
     *
     * @param storeId   门店ID
     * @param messageId 消息ID
     * @param cmd       指令类型
     */
    private void updateStoreBaseIdByB0Reply(Long storeId, String messageId, String cmd) {
        LogDO downLog = logMongoRepository.findDownCommandLogByMessageId(cmd, messageId);
        if (downLog == null || StrUtil.isBlank(downLog.getFunctionMode())) {
            log.warn("【AppLockService】未找到下发指令日志或functionMode为空: messageId={}", messageId);
            return;
        }

        String functionMode = downLog.getFunctionMode().toUpperCase();
        // 从完整指令hex中提取content部分（基准ID值）
        // A2指令结构: A2(2) + messageId(6) + timeUTC(8) + functionMode(2) + content(12) +
        // pwd(6) + crc(2) = 38 chars
        String fullCmdHex = downLog.getContent();
        String baseIdValue = null;
        if (StrUtil.isNotBlank(fullCmdHex) && fullCmdHex.length() >= 30) {
            baseIdValue = fullCmdHex.substring(18, 30);
        }

        if (StrUtil.isBlank(baseIdValue)) {
            log.warn("【AppLockService】无法从下发指令中提取基准ID值: messageId={}, fullCmdHex={}", messageId, fullCmdHex);
            return;
        }

        String fieldName;
        switch (functionMode) {
            case "0A":
                fieldName = "客户基准ID(baseIdCustomer)";
                storeMapper.updateStoreBaseIdCustomer(baseIdValue, storeId);
                break;
            case "0B":
                fieldName = "楼栋基准ID(baseIdBuild)";
                storeMapper.update(null, new LambdaUpdateWrapper<StoreDO>()
                        .eq(StoreDO::getId, storeId)
                        .set(StoreDO::getBaseIdBuild, baseIdValue));
                break;
            case "0E":
                fieldName = "楼层基准ID(baseIdFloor)";
                storeMapper.update(null, new LambdaUpdateWrapper<StoreDO>()
                        .eq(StoreDO::getId, storeId)
                        .set(StoreDO::getBaseIdFloor, baseIdValue));
                break;
            default:
                log.info("【AppLockService】A2指令functionMode={}不是基准ID设置，跳过更新门店基准字段", functionMode);
                return;
        }

        log.info("【AppLockService】B0回包成功，已更新门店基准ID: storeId={}, functionMode={}, fieldName={}, baseIdValue={}",
                storeId, functionMode, fieldName, baseIdValue);
    }

    private String buildB0Description(String cmd, String message, String source, String sourceText,
            String executeResult, String executeResultText, int power, String version, String utcTimeStr,
            String deviceMac, String rawHex) {
        return String.format("B端小程序B0门锁回包：指令=%s，序号=%s，来源=%s(%s)，结果=%s(%s)，电量=%d%%，版本=%s，时间=%s，设备MAC=%s，原始数据=%s",
                cmd, message, source, sourceText, executeResult, executeResultText, power, version, utcTimeStr,
                deviceMac, rawHex);
    }

    private String parseB0Source(String source) {
        return LockB0SourceEnum.getByCode(source).getName();
    }

    private String parseB0ResultName(String resultCode) {
        return LockExecuteResultEnum.getByCode(resultCode).getName();
    }

    private boolean isB0SuccessCode(String code) {
        if (StrUtil.isBlank(code)) {
            return false;
        }
        String c = code.toUpperCase();
        return "01".equals(c) || "02".equals(c) || "03".equals(c);
    }

    private void saveBClientDownCommandLog(String cmd, String commandHex, String messageId,
            Long storeId, String storeCode, String macValue, String phone,
            String functionMode, String description) {
        saveDownCommandLog(cmd, commandHex, messageId, storeId, storeCode, macValue, phone,
                functionMode, description, LockLogPlatformConstants.PLATFORM_B_CLIENT, "B端小程序");
    }

    private void saveOpenApiDownCommandLog(String cmd, String commandHex, String messageId,
            Long storeId, String storeCode, String macValue, String phone,
            String functionMode, String description) {
        saveDownCommandLog(cmd, commandHex, messageId, storeId, storeCode, macValue, phone,
                functionMode, description, LockLogPlatformConstants.PLATFORM_OPEN_API, "OpenAPI");
    }

    private void saveDownCommandLog(String cmd, String commandHex, String messageId,
            Long storeId, String storeCode, String macValue, String phone,
            String functionMode, String description, String platformSource, String sourceName) {
        try {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(macValue);
            Long roomId = null;
            String roomNum = null;
            if (bind != null) {
                RoomDO room = roomMapper.selectById(bind.getRoomId());
                if (room != null) {
                    roomId = room.getId();
                    roomNum = room.getNum();
                    storeId = bind.getStoreId();
                }
            }

            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(storeId);
            logVO.setDeviceId(roomId);
            logVO.setRoom(roomNum);
            logVO.setType(1);
            logVO.setLogScene(platformSource);
            logVO.setPlatformSource(platformSource);
            logVO.setCmd(cmd);
            logVO.setSendCmd(commandHex);
            logVO.setMessageId(messageId);
            logVO.setSource(sourceName);
            logVO.setPhone(phone);
            logVO.setExecuteResult(sourceName + "下发");
            logVO.setSendTime(LocalDateTime.now());
            logVO.setLockEventTime(LocalDateTime.now());
            logVO.setDeviceMac(macValue);
            logVO.setContent(commandHex);
            logVO.setContentStr(description);
            logVO.setDescription(description);
            logVO.setStoreCode(storeCode);
            if (StrUtil.isNotBlank(functionMode)) {
                logVO.setFunctionMode(functionMode);
            }

            logService.createLog(logVO);
            log.info(
                    "【AppLockService】【saveDownCommandLog】下发指令日志保存成功: cmd={}, messageId={}, mac={}, roomId={}, functionMode={}, platformSource={}",
                    cmd, messageId, macValue, roomId, functionMode, platformSource);
        } catch (Exception ex) {
            log.error("【AppLockService】【saveDownCommandLog】【写入Mongo门锁日志失败】cmd={}, mac={}, error={}",
                    cmd, macValue, ex.getMessage(), ex);
        }
    }

    @Override
    public LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone,
            String content, String functionMode,
            String building, String floor, String baseId, Integer validSeconds) throws Exception {
        return getLockCommand(code, macValue, storeId, storeCode, phone, content, functionMode,
                building, floor, baseId, validSeconds, LockLogPlatformConstants.PLATFORM_B_CLIENT);
    }

    @Override
    public LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone,
            String content, String functionMode,
            String building, String floor, String baseId, Integer validSeconds, String platformSource)
            throws Exception {
        return getLockCommand(code, macValue, storeId, storeCode, phone, content, functionMode, building, floor,
                baseId, validSeconds, platformSource, false);
    }

    @Override
    public LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone,
            String content, String functionMode, String building, String floor, String baseId, Integer validSeconds,
            boolean unifiedLog) throws Exception {
        return getLockCommand(code, macValue, storeId, storeCode, phone, content, functionMode, building, floor,
                baseId, validSeconds, LockLogPlatformConstants.PLATFORM_B_CLIENT, unifiedLog);
    }

    private LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone,
            String content, String functionMode, String building, String floor, String baseId, Integer validSeconds,
            String platformSource, boolean unifiedLog) throws Exception {
        log.info("【AppLockService】生成门锁指令: code={}, macValue={}, storeId={}, storeCode={}, platformSource={}",
                code, macValue, storeId, storeCode, platformSource);

        String codeUpper = code.toUpperCase();
        String command;
        String password = null;
        String qrcode = null;
        String qrcodeBase64 = null;
        String cmd1 = null;
        String cmd2 = null;

        boolean isOpenApi = LockLogPlatformConstants.PLATFORM_OPEN_API.equalsIgnoreCase(platformSource);
        // OpenAPI has its own authenticated store boundary. Every B-client call is checked here,
        // before generating credentials or writing command logs.
        if (!isOpenApi) {
            validateBusinessCommandTarget(codeUpper, macValue, storeId, storeCode, functionMode);
        }

        if (CODE_A4.equals(codeUpper)) {
            String messageIdForA4 = generateMessageId();
            String storeIdHex = normalizeStoreIdToHex(storeCode);
            String buildingHex = StrUtil.blankToDefault(building, "00");
            String floorHex = StrUtil.blankToDefault(floor, "0000");
            String baseIdHex = StrUtil.blankToDefault(baseId, "00000000");
            int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 20;
            String bleFunctionMode = isOpenApi ? normalizeOpenApiA4FunctionMode(functionMode)
                    : normalizeBClientA4FunctionMode(functionMode);
            command = LockUtil2.buildA4OpenLockCommand(
                    storeIdHex,
                    macValue,
                    messageIdForA4,
                    baseIdHex,
                    buildingHex,
                    floorHex,
                    validSec,
                    bleFunctionMode);
            if (command != null && command.length() == 40) {
                cmd1 = command.substring(0, 32);
                cmd2 = command.substring(32);
            }
            if (isOpenApi) {
                saveOpenApiDownCommandLog(CODE_A4, command, messageIdForA4, storeId, storeCode, macValue, phone,
                        bleFunctionMode,
                        "OpenAPI下发A4蓝牙开锁指令：指令=A4，序号=" + messageIdForA4 + "，MAC=" + macValue + "，功能模式=" + bleFunctionMode
                                + "，下发指令=" + command);
            } else if (!unifiedLog) {
                saveBClientDownCommandLog(CODE_A4, command, messageIdForA4, storeId, storeCode, macValue, phone,
                        bleFunctionMode,
                        "B端小程序下发A4蓝牙开锁指令：指令=A4，序号=" + messageIdForA4 + "，MAC=" + macValue + "，功能模式=" + bleFunctionMode
                                + "，下发指令=" + command);
            }
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_PWD.equals(codeUpper)) {
            int effectiveValidSeconds = validSeconds != null && validSeconds > 0 ? validSeconds : 300;
            password = generateOfflinePassword(storeCode, macValue, effectiveValidSeconds);
            command = "pwd";
        } else if (CODE_QRCODE.equals(codeUpper)) {
            int effectiveValidSeconds = validSeconds != null && validSeconds > 0 ? validSeconds : 300;
            password = generateOfflinePassword(storeCode, macValue, effectiveValidSeconds);
            String a4Command = buildA4CommandWithParams(storeCode, macValue, building, floor, baseId, validSeconds,
                    functionMode);
            JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, a4Command, password);
            qrcode = qrcodeJson.toString();
            QrConfig config = new QrConfig(256, 256);
            byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcode, config);
            qrcodeBase64 = "data:image/png;base64," + Base64.encode(qrcodeBytes);
            command = "qrcode";
        } else if (CODE_A0.equals(codeUpper)) {
            String messageId = generateMessageId();
            command = buildA0Command(storeCode, macValue, messageId);
            if (isOpenApi) {
                saveOpenApiDownCommandLog(CODE_A0, command, messageId, storeId, storeCode, macValue, phone,
                        null,
                        "OpenAPI下发A0对时指令：指令=A0，序号=" + messageId + "，MAC=" + macValue + "，下发指令=" + command);
            } else if (!unifiedLog) {
                saveBClientDownCommandLog(CODE_A0, command, messageId, storeId, storeCode, macValue, phone,
                        null,
                        "B端小程序下发A0对时指令：指令=A0，序号=" + messageId + "，MAC=" + macValue + "，下发指令=" + command);
            }
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_A1.equals(codeUpper)) {
            String storeIdHex = normalizeStoreIdToHex(storeCode);
            String messageId = generateMessageId();
            if (isOpenApi) {
                int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 20;
                command = LockUtil2.cmdA1(CODE_A1, storeIdHex, macValue, messageId, functionMode, validSec);
                saveOpenApiDownCommandLog(CODE_A1, command, messageId, storeId, storeCode, macValue, phone,
                        functionMode,
                        "OpenAPI下发A1功能指令：指令=A1，序号=" + messageId + "，MAC=" + macValue + "，功能模式=" + functionMode
                                + "，下发指令=" + command);
            } else {
                int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 3;
                command = LockUtil2.cmdA1(CODE_A1, storeIdHex, macValue, messageId, functionMode, validSec);
                if (!unifiedLog) {
                    saveBClientDownCommandLog(CODE_A1, command, messageId, storeId, storeCode, macValue, phone,
                            functionMode,
                            "B端小程序下发A1功能指令：指令=A1，序号=" + messageId + "，MAC=" + macValue + "，功能模式=" + functionMode + "，下发指令="
                                    + command);
                }
            }
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_A2.equals(codeUpper)) {
            String messageId = generateMessageId();
            if (isOpenApi) {
                Integer validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 20;
                command = buildA2Command(storeCode, macValue, content, functionMode, messageId, validSec);
                saveOpenApiDownCommandLog(CODE_A2, command, messageId, storeId, storeCode, macValue, phone,
                        functionMode,
                        "OpenAPI下发A2指令：指令=A2，序号=" + messageId + "，MAC=" + macValue + "，功能模式=" + functionMode + "，下发指令="
                                + command);
            } else {
                Integer validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 3;
                command = buildA2Command(storeCode, macValue, content, functionMode, messageId, validSec);
                if (!unifiedLog) {
                    saveBClientDownCommandLog(CODE_A2, command, messageId, storeId, storeCode, macValue, phone,
                            functionMode,
                            "B端小程序下发A2指令：指令=A2，序号=" + messageId + "，MAC=" + macValue + "，功能模式=" + functionMode + "，下发指令="
                                    + command);
                }
            }
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else {
            throw exception(HOTEL_APP_LOCK_409, code);
        }

        log.info("【AppLockService】指令生成成功: code={}, command={}, password={}", codeUpper, command, password);

        return LockCmdRespVO.builder()
                .command(command)
                .password(password)
                .qrcode(qrcode)
                .qrcodeBase64(qrcodeBase64)
                .cmd1(cmd1)
                .cmd2(cmd2)
                .build();
    }

    /**
     * OpenAPI 链路 A4 开锁功能模式规范化。
     */
    private String normalizeOpenApiA4FunctionMode(String functionMode) {
        String mode = StrUtil.blankToDefault(functionMode, "02").replaceAll("[^0-9A-Fa-f]", "").toUpperCase();
        if (mode.length() != 2) {
            return "02";
        }
        return mode;
    }

    /**
     * B端小程序直连 BLE 开锁只能使用 BLE A4 功能模式。
     * 0D/0E 是翼数网关 10B 小指令的干接点开锁模式，不能从 B端蓝牙链路下发，否则日志会被正确解析成“干接点”。
     */
    private String normalizeBClientA4FunctionMode(String functionMode) {
        String mode = StrUtil.blankToDefault(functionMode, "02").replaceAll("[^0-9A-Fa-f]", "").toUpperCase();
        if ("0D".equals(mode) || "0E".equals(mode)) {
            log.warn("【AppLockService】B端小程序A4开锁收到翼数干接点模式，已强制改为BLE普通开锁: inputMode={}", functionMode);
            return "02";
        }
        if (mode.length() != 2) {
            return "02";
        }
        return mode;
    }

    private String buildA4CommandWithParams(String storeCode, String macValue, String building, String floor,
            String baseId, Integer validSeconds, String functionMode) throws Exception {
        String messageId = generateMessageId();
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String buildingHex = StrUtil.blankToDefault(building, "00");
        String floorHex = StrUtil.blankToDefault(floor, "0000");
        String baseIdHex = StrUtil.blankToDefault(baseId, "00000000");
        int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 10;

        return LockUtil2.buildA4OpenLockCommand(
                storeIdHex,
                macValue,
                messageId,
                baseIdHex,
                buildingHex,
                floorHex,
                validSec,
                functionMode);
    }

    private String generateOfflinePassword(String storeCode, String macValue, int validSeconds) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        return LockUtil2.offlineSecret(storeIdHex, macValue, "00", validSeconds);
    }

    private JSONObject buildQrcodeContent(String storeCode, String macValue, String command, String password) {
        JSONObject json = new JSONObject();
        json.put("storeCode", storeCode);
        json.put("mac", macValue);
        json.put("cmd", command);
        if (password != null) {
            json.put("pwd", password);
        }
        json.put("timestamp", System.currentTimeMillis());
        return json;
    }

    private String buildQrcodeCommand(String storeCode, String macValue) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String password = LockUtil2.offlineSecret(storeIdHex, macValue, "00");
        String a4Command = buildA4CommandWithParams(storeCode, macValue, null, null, null, 10, null);
        JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, a4Command, password);
        QrConfig config = new QrConfig(256, 256);
        byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcodeJson.toString(), config);
        return "data:image/png;base64," + Base64.encode(qrcodeBytes);
    }

    private String buildA0Command(String storeCode, String macValue, String messageId) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        return LockUtil2.cmdA0(CODE_A0, storeIdHex, macValue, messageId);
    }

    private String buildA1Command(String storeCode, String macValue, String content, String functionMode,
            String messageId) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String mode = StrUtil.blankToDefault(functionMode, "01");
        return LockUtil2.cmdA1(CODE_A1, storeIdHex, macValue, messageId, mode);
    }

    private String buildA2Command(String storeCode, String macValue, String content, String functionMode,
            String messageId, Integer validSec) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String mode = StrUtil.blankToDefault(functionMode, A2_FUNCTION_MODE);

        // A2-09 激活模式时，content 和 storeId 都使用 storeCode
        String cmdContent;
        if (A2_FUNCTION_MODE.equals(mode)) {
            cmdContent = storeCode; // 激活时 content 为 shopId
            log.info("【AppLockService】A2-09激活: storeCode={}, content={}", storeCode, cmdContent);
        } else if ("01".equalsIgnoreCase(mode)) {
            // 设置卡扇区：从数据库获取
            StoreDO store = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                    .eq(StoreDO::getCode, storeCode)
                    .eq(StoreDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (store == null) {
                throw exception(HOTEL_APP_LOCK_410, storeCode);
            }
            Integer sector = store.getCardSector();
            if (sector == null || sector < 0 || sector > 15) {
                throw exception(HOTEL_APP_LOCK_411);
            }
            cmdContent = String.format("%012x", sector);
            log.info("【AppLockService】A2-01设置卡扇区: 后端数据库读取 sector={}, content={}", sector, cmdContent);
        } else if ("02".equalsIgnoreCase(mode)) {
            // 设置卡扇区密码：从数据库获取
            StoreDO store = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                    .eq(StoreDO::getCode, storeCode)
                    .eq(StoreDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (store == null) {
                throw exception(HOTEL_APP_LOCK_410, storeCode);
            }
            String sectorPwd = store.getCardSectorPwd();
            if (StrUtil.isBlank(sectorPwd)) {
                throw exception(HOTEL_APP_LOCK_412);
            }
            cmdContent = padTo12Chars(sectorPwd);
            log.info("【AppLockService】A2-02设置卡扇区密码: 后端数据库读取 sectorPwd={}", sectorPwd);
        } else if ("0A".equalsIgnoreCase(mode) || "0B".equalsIgnoreCase(mode) || "0E".equalsIgnoreCase(mode)) {
            // 基准ID设置（0A/0B/0E）：从数据库获取
            StoreDO store = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                    .eq(StoreDO::getCode, storeCode)
                    .eq(StoreDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (store == null) {
                throw exception(HOTEL_APP_LOCK_410, storeCode);
            }
            if ("0A".equalsIgnoreCase(mode)) {
                // 客户基准Id
                cmdContent = store.getBaseIdCustomer();
                if (StrUtil.isBlank(cmdContent)) {
                    throw exception(HOTEL_APP_LOCK_413);
                }
                cmdContent = padTo12Chars(cmdContent);
            } else if ("0B".equalsIgnoreCase(mode)) {
                // 楼栋/通卡基准ID
                cmdContent = store.getBaseIdGeneral();
                if (StrUtil.isBlank(cmdContent)) {
                    throw exception(HOTEL_APP_LOCK_414);
                }
                cmdContent = padTo12Chars(cmdContent);
            } else {
                // 0E 楼层卡基准ID/通卡公用ID
                cmdContent = store.getBaseIdFloor();
                if (StrUtil.isBlank(cmdContent)) {
                    throw exception(HOTEL_APP_LOCK_415);
                }
                cmdContent = padTo12Chars(cmdContent);
            }
            log.info("【AppLockService】A2-{}基准ID: 后端数据库读取 content={}", mode, cmdContent);
        } else if ("06".equalsIgnoreCase(mode)) {
            // A2-06 楼栋楼层标识：使用 bit 掩码计算（与制卡逻辑一致）
            if (StrUtil.isBlank(content) || !content.contains("-")) {
                throw exception(HOTEL_APP_LOCK_416);
            }
            String[] parts = content.split("-");
            Long buildId = Long.parseLong(parts[0]);
            Long floorId = Long.parseLong(parts[1]);

            // 查询门店信息获取 storeId
            StoreDO store = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                    .eq(StoreDO::getCode, storeCode)
                    .eq(StoreDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (store == null) {
                throw exception(HOTEL_APP_LOCK_410, storeCode);
            }

            // 查询楼栋和楼层信息
            BuildDO build = buildMapper.selectByIdAndStoreId(buildId, store.getId());
            if (build == null) {
                throw exception(HOTEL_APP_LOCK_417, buildId);
            }

            FloorDO floor = floorMapper.selectByIdAndStoreId(floorId, store.getId());
            if (floor == null) {
                throw exception(HOTEL_APP_LOCK_418, floorId);
            }

            // 计算楼栋标识（bit掩码）
            String buildingHex = calculateBuildingHex(store.getId(), buildId);

            // 计算楼层标识（bit掩码）
            String floorHex = calculateFloorHex(store.getId(), buildId, floorId);
            cmdContent = buildingHex + floorHex;
            log.info(
                    "【AppLockService】A2-06楼栋楼层标识(bit掩码): buildId={}, floorId={}, buildingHex={}, floorHex={}, content={}",
                    buildId, floorId, buildingHex, floorHex, cmdContent);
        } else {
            // 其他情况（包括 0C 读取功能）：使用前端传入的 content，不够 12 位前面补 0
            if (StrUtil.isNotBlank(content)) {
                cmdContent = padTo12Chars(content);
                log.info("【AppLockService】A2-{}读取: 前端传入 content={}, 补0后={}", mode, content, cmdContent);
            } else {
                cmdContent = padTo12Chars(macValue);
                log.info("【AppLockService】A2-{}: 无 content，使用 macValue={}", mode, macValue);
            }
        }
        if (validSec != null) {
            return LockUtil2.cmdA2("A2", storeIdHex, macValue, messageId, mode, cmdContent, validSec);
        }
        return LockUtil2.cmdA2("A2", storeIdHex, macValue, messageId, mode, cmdContent);
    }

    /**
     * 将字符串补齐到12位，不足时前面补0
     * 
     * @param content 原始内容
     * @return 补齐后的12位字符串
     */
    private String padTo12Chars(String content) {
        if (StrUtil.isBlank(content)) {
            return "000000000000";
        }
        return String.format("%12s", content).replace(' ', '0');
    }

    private String buildA3Command(String cardUuid) throws Exception {
        return LockUtil2.cmdA3(cardUuid);
    }

    private String buildA4Command(String storeCode, String macValue) throws Exception {
        return buildA4CommandWithParams(storeCode, macValue, null, null, null, null, null);
    }

    private String generateMessageId() {
        long id = MESSAGE_ID_COUNTER.incrementAndGet() % 1000000;
        return String.format("%06d", id);
    }

    private String normalizeStoreIdToHex(String storeCode) {
        if (StrUtil.isBlank(storeCode)) {
            return "FFFFFFFFFFFF";
        }
        String hex = storeCode.replaceAll("[^0-9A-Fa-f]", "");
        if (hex.length() != 12) {
            throw exception(HOTEL_APP_LOCK_419, storeCode);
        }
        return hex.toUpperCase();
    }

    private static class B1Fields {
        private String physicalCode;
        private String physicalName;
        private String operationCode;
        private String operationName;
        private String credentialContent;
        private String resultCode;
        private String resultName;
        private LocalDateTime eventTime;

        public String getPhysicalCode() {
            return physicalCode;
        }

        public void setPhysicalCode(String physicalCode) {
            this.physicalCode = physicalCode;
        }

        public String getPhysicalName() {
            return physicalName;
        }

        public void setPhysicalName(String physicalName) {
            this.physicalName = physicalName;
        }

        public String getOperationCode() {
            return operationCode;
        }

        public void setOperationCode(String operationCode) {
            this.operationCode = operationCode;
        }

        public String getOperationName() {
            return operationName;
        }

        public void setOperationName(String operationName) {
            this.operationName = operationName;
        }

        public String getCredentialContent() {
            return credentialContent;
        }

        public void setCredentialContent(String credentialContent) {
            this.credentialContent = credentialContent;
        }

        public String getResultCode() {
            return resultCode;
        }

        public void setResultCode(String resultCode) {
            this.resultCode = resultCode;
        }

        public String getResultName() {
            return resultName;
        }

        public void setResultName(String resultName) {
            this.resultName = resultName;
        }

        public LocalDateTime getEventTime() {
            return eventTime;
        }

        public void setEventTime(LocalDateTime eventTime) {
            this.eventTime = eventTime;
        }
    }

    private void validateBusinessCommandTarget(String code, String mac, Long storeId, String storeCode,
                                               String functionMode) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null || Boolean.TRUE.equals(store.getDeleted()) || StrUtil.isBlank(store.getCode())
                || StrUtil.isBlank(storeCode)
                || !normalizeStoreIdToHex(store.getCode()).equals(normalizeStoreIdToHex(storeCode))) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(normalizeMac(mac));
        if (bind == null) {
            // Installation can precede binding: only time sync and activation mode may target
            // an unbound lock. Sector/password/configuration modes require an owned binding.
            boolean activation = CODE_A2.equals(code)
                    && (StrUtil.isBlank(functionMode) || A2_FUNCTION_MODE.equalsIgnoreCase(functionMode));
            if (!CODE_A0.equals(code) && !activation) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
            return;
        }
        if (!Objects.equals(storeId, bind.getStoreId())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        if (bind.getRoomId() != null) {
            RoomDO room = roomMapper.selectById(bind.getRoomId());
            if (room == null || Boolean.TRUE.equals(room.getDeleted())
                    || !Objects.equals(storeId, room.getStoreId())) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
        }
    }

    @Override
    public LockBleRespVO getBleData(LockBleReqVO reqVO) {
        log.info("【AppLockService】获取门锁蓝牙数据: roomId={}, storeId={}", reqVO.getRoomId(), reqVO.getStoreId());

        if (reqVO.getRoomId() == null || reqVO.getStoreId() == null) {
            throw exception(HOTEL_APP_LOCK_420);
        }

        // 查询房间信息
        RoomDO room = roomMapper.selectById(reqVO.getRoomId());
        if (room == null || Boolean.TRUE.equals(room.getDeleted())) {
            throw exception(HOTEL_APP_LOCK_421);
        }
        if (!Objects.equals(room.getStoreId(), reqVO.getStoreId()) || room.getStoreId() == null
                || !userStoreService.hasStorePermission(room.getStoreId())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }

        // 查询门店信息
        StoreDO store = storeMapper.selectById(reqVO.getStoreId());
        if (store == null || Boolean.TRUE.equals(store.getDeleted())) {
            throw exception(HOTEL_APP_LOCK_422);
        }

        LockBleRespVO respVO = new LockBleRespVO();
        respVO.setRoomId(room.getId());
        respVO.setRoomNickName(room.getNickNum());
        respVO.setStoreId(store.getId());
        respVO.setNickNum(room.getNickNum());

        // 设置扇区和扇区密码
        respVO.setCardSector(store.getCardSector() != null ? String.valueOf(store.getCardSector()) : null);
        respVO.setCardSectorPwd(store.getCardSectorPwd());

        // 设置基准ID
        respVO.setBaseIdGeneral(store.getBaseIdGeneral());
        respVO.setBaseIdFloor(store.getBaseIdFloor());
        respVO.setBaseIdCustomer(store.getBaseIdCustomer());
        respVO.setBaseIdBuild(store.getBaseIdBuild());

        // 查询楼栋信息
        if (room.getBuildId() != null) {
            BuildDO build = buildMapper.selectById(room.getBuildId());
            if (build != null && Objects.equals(build.getStoreId(), store.getId())) {
                respVO.setBuildName(build.getName());
                // 使用 bit 掩码计算楼栋标识（与制卡逻辑一致）
                String buildingHex = calculateBuildingHex(store.getId(), room.getBuildId());
                respVO.setBuildBitNumber(padLeftZeros(buildingHex, 6));
                respVO.setBuildId(build.getId());
            }
        }

        // 查询楼层信息
        if (room.getFloorId() != null) {
            FloorDO floor = floorMapper.selectById(room.getFloorId());
            if (floor != null && Objects.equals(floor.getStoreId(), store.getId())
                    && Objects.equals(floor.getBuildId(), room.getBuildId())) {
                respVO.setFloorNumber(floor.getFloorNumber() != null ? String.valueOf(floor.getFloorNumber()) : null);
                // 使用 bit 掩码计算楼层标识（与制卡逻辑一致）
                String floorHex = calculateFloorHex(store.getId(), room.getBuildId(), room.getFloorId());
                respVO.setFloorBitNumber(padLeftZeros(floorHex, 6));
                respVO.setFloorId(floor.getId());
            }
        }

        // 设置套房标识
        // respVO.setSuite(room.getSuite());

        // 设置同步更新时间
        respVO.setSyncTime(LockUtil2.getFutureUTCTime(10));

        log.info("【AppLockService】获取门锁蓝牙数据成功: roomId={}, storeId={}", reqVO.getRoomId(), reqVO.getStoreId());
        return respVO;
    }

    /**
     * 左侧补0到指定长度
     *
     * @param value  原始值
     * @param length 目标长度
     * @return 补0后的字符串
     */
    private String padLeftZeros(String value, int length) {
        if (StrUtil.isBlank(value)) {
            return value;
        }
        return String.format("%" + length + "s", value).replace(' ', '0');
    }

    /**
     * 计算楼栋标识（bit掩码）
     */
    private String calculateBuildingHex(Long storeId, Long buildId) {
        try {
            List<Integer> allBuildCodeList = buildMapper.selectListByStoreId(storeId)
                    .stream()
                    .map(BuildDO::getCode)
                    .filter(c -> StrUtil.isNotBlank(c))
                    .map(c -> Integer.parseInt(c.trim()))
                    .collect(Collectors.toList());

            BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
            if (build == null || StrUtil.isBlank(build.getCode())) {
                return "000000";
            }

            List<Integer> selectedBuildCodes = new ArrayList<>();
            selectedBuildCodes.add(Integer.parseInt(build.getCode().trim()));

            if (selectedBuildCodes.isEmpty()) {
                return "000000";
            }

            Collections.sort(selectedBuildCodes);
            Collections.sort(allBuildCodeList);
            String result = LockUtil5.buildCalculate(allBuildCodeList, selectedBuildCodes);
            return String.format("%6s", result).replace(' ', '0');
        } catch (Exception e) {
            log.warn("[A2指令] 计算楼栋标识异常 storeId={}, buildId={}", storeId, buildId, e);
            return "000000";
        }
    }

    /**
     * 计算楼层标识（bit掩码）
     */
    private String calculateFloorHex(Long storeId, Long buildId, Long floorId) {
        try {
            // 查询该楼栋下所有楼层
            List<FloorDO> allFloors = floorMapper.selectListByStoreIdAndBuildId(storeId, buildId);
            List<Integer> allFloorNumbers = allFloors.stream()
                    .filter(f -> f.getFloorNumber() != null)
                    .map(f -> f.getFloorNumber())
                    .collect(Collectors.toList());

            FloorDO floor = floorMapper.selectByIdAndStoreId(floorId, storeId);
            if (floor == null || floor.getFloorNumber() == null) {
                return "00FFFF";
            }

            List<Integer> selectedFloorNumbers = new ArrayList<>();
            selectedFloorNumbers.add(floor.getFloorNumber());

            if (selectedFloorNumbers.isEmpty()) {
                return "00FFFF";
            }

            Collections.sort(selectedFloorNumbers);
            Collections.sort(allFloorNumbers);
            String result = LockUtil5.floorCalculate(allFloorNumbers, selectedFloorNumbers);
            return String.format("%6s", result).replace(' ', '0');
        } catch (Exception e) {
            log.warn("[A2指令] 计算楼层标识异常 storeId={}, buildId={}, floorId={}", storeId, buildId, floorId, e);
            return "00FFFF";
        }
    }

}
