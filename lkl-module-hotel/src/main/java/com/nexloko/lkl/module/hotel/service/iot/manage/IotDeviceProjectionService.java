package com.nexloko.lkl.module.hotel.service.iot.manage;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceMessageLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDevicePropertyHistoryDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDevicePropertyLatestDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceShadowDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceMessageLogMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDevicePropertyHistoryMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDevicePropertyLatestMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceShadowMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * IoT 设备数据投影 Service。
 *
 * 将 EMQX 上下线事件、私有 0x51 上行数据、
 * 正式下行命令记录等数据投影到统一的 IoT 设备管理视图中。
 *
 * 原始数据真相仍保存在：
 * 1. h_device
 * 2. iot_device_session
 * 3. h_self_iot_device_event
 * 4. h_self_iot_command
 *
 * 当前 Service 主要负责：
 * 1. 设备在线状态投影
 * 2. 设备属性最新值投影
 * 3. 设备属性历史记录
 * 4. 设备影子 reported 数据维护
 * 5. 上下行消息日志记录
 */
@Service
public class IotDeviceProjectionService {

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private IotProductMapper productMapper;

    @Resource
    private IotDevicePropertyLatestMapper latestMapper;

    @Resource
    private IotDevicePropertyHistoryMapper historyMapper;

    @Resource
    private IotDeviceShadowMapper shadowMapper;

    @Resource
    private IotDeviceMessageLogMapper iotDeviceMessageLogMapper;

    /**
     * 上报设备在线状态。
     *
     * 在线状态作为特殊属性 "_online" 统一投影。
     *
     * @param deviceId 设备 ID
     * @param online   是否在线
     * @param time     上报时间
     * @param source   数据来源
     */
    @Transactional(rollbackFor = Exception.class)
    public void reportOnline(
            Long deviceId,
            boolean online,
            LocalDateTime time,
            String source) {

        reportProperty(
                deviceId,
                "_online",
                online,
                time,
                source == null ? "EMQX" : source
        );
    }

    /**
     * 处理设备上行数据。
     *
     * 将可投影的基础属性写入属性表，
     * 同时保存一条 IoT 设备消息日志。
     *
     * @param deviceId  设备 ID
     * @param payload   上行 Payload
     * @param time      上报时间
     * @param rawHex    原始 HEX 数据
     * @param method    消息方法
     * @param requestId 请求 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void reportUplink(
            Long deviceId,
            Map<String, Object> payload,
            LocalDateTime time,
            String rawHex,
            String method,
            String requestId) {

        if (deviceId == null) {
            return;
        }

        LocalDateTime reportTime = time == null
                ? LocalDateTime.now()
                : time;

        // 将基础类型字段投影为设备属性
        if (payload != null) {
            for (Map.Entry<String, Object> entry : payload.entrySet()) {
                if (isProjectable(entry.getValue())) {
                    reportProperty(
                            deviceId,
                            entry.getKey(),
                            entry.getValue(),
                            reportTime,
                            "UPLINK"
                    );
                }
            }
        }

        // 保存设备上行消息日志
        IotDeviceMessageLogDO log = new IotDeviceMessageLogDO();
        log.setDeviceId(deviceId);
        log.setRequestId(requestId);
        log.setMethod(
                method == null
                        ? "thing.event.post"
                        : method
        );
        log.setUpstream(true);
        log.setReply(false);
        log.setParamsJson(JsonUtils.toJsonString(payload));
        log.setRawHex(rawHex);
        log.setSource("UPLINK");
        log.setReportTime(reportTime);
        log.setCode(0);
        log.setMsg("设备上报");
        log.setDeleted(false);

        iotDeviceMessageLogMapper.insert(log);
    }

    /**
     * 记录正式下行命令。
     *
     * 将 h_self_iot_command 中的正式命令同步到
     * IoT 设备消息管理视图中。
     *
     * @param command 正式下行命令
     */
    @Transactional(rollbackFor = Exception.class)
    public void recordCommand(SelfIotCommandDO command) {
        if (command == null || command.getDeviceId() == null) {
            return;
        }

        IotDeviceMessageLogDO log = new IotDeviceMessageLogDO();

        log.setDeviceId(command.getDeviceId());
        log.setRequestId(command.getCommandNo());
        log.setMethod("thing.raw.command." + command.getCommandType());

        log.setUpstream(false);
        log.setReply(false);

        log.setParamsJson(command.getPayloadJson());
        log.setSource("COMMAND");
        log.setReportTime(LocalDateTime.now());

        log.setCode(0);
        log.setMsg("正式下行命令已入队");
        log.setDeleted(false);

        iotDeviceMessageLogMapper.insert(log);
    }

    /**
     * 记录设备管理模拟器消息。
     *
     * @param deviceId  设备 ID
     * @param method    消息方法
     * @param params    消息参数
     * @param upstream  是否为上行消息
     * @param requestId 请求 ID
     * @param msg       消息说明
     */
    @Transactional(rollbackFor = Exception.class)
    public void recordManagementMessage(
            Long deviceId,
            String method,
            Object params,
            boolean upstream,
            String requestId,
            String msg) {

        IotDeviceMessageLogDO log = new IotDeviceMessageLogDO();

        log.setDeviceId(deviceId);
        log.setRequestId(requestId);
        log.setMethod(method);

        log.setUpstream(upstream);
        log.setReply(false);

        log.setParamsJson(JsonUtils.toJsonString(params));
        log.setSource("MANAGEMENT_SIMULATOR");
        log.setReportTime(LocalDateTime.now());

        log.setCode(0);
        log.setMsg(msg);
        log.setDeleted(false);

        iotDeviceMessageLogMapper.insert(log);
    }

    /**
     * 上报设备属性。
     *
     * 同时处理：
     * 1. 最新属性值
     * 2. 属性历史记录
     * 3. 设备影子 reported 数据
     *
     * @param deviceId   设备 ID
     * @param identifier 属性标识符
     * @param value      属性值
     * @param reportTime 上报时间
     * @param source     数据来源
     */
    @Transactional(rollbackFor = Exception.class)
    public void reportProperty(
            Long deviceId,
            String identifier,
            Object value,
            LocalDateTime reportTime,
            String source) {

        if (deviceId == null
                || identifier == null
                || identifier.trim().isEmpty()) {
            return;
        }

        // 查询设备
        DeviceDO device = deviceMapper.selectById(deviceId);

        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            return;
        }

        // 根据设备型号匹配产品
        IotProductDO product = device.getModelId() == null
                ? null
                : productMapper.selectByModelId(device.getModelId());

        Long productId = product == null
                ? null
                : product.getId();

        LocalDateTime currentReportTime = reportTime == null
                ? LocalDateTime.now()
                : reportTime;

        String valueJson = JsonUtils.toJsonString(value);

        // =========================
        // 1. 更新设备属性最新值
        // =========================

        IotDevicePropertyLatestDO latest = latestMapper.selectByDeviceIdentifier(
                deviceId,
                identifier
        );

        if (latest == null) {
            latest = new IotDevicePropertyLatestDO();

            latest.setDeviceId(deviceId);
            latest.setProductId(productId);
            latest.setIdentifier(identifier);
            latest.setValueJson(valueJson);
            latest.setReportTime(currentReportTime);
            latest.setSource(source);
            latest.setCreateTime(LocalDateTime.now());
            latest.setUpdateTime(LocalDateTime.now());

            try {
                latestMapper.insert(latest);
            } catch (DuplicateKeyException ex) {
                /*
                 * 并发情况下可能同时查询不到记录并尝试 insert。
                 * 唯一索引冲突后退化为 update。
                 */
                updateLatest(
                        deviceId,
                        identifier,
                        productId,
                        valueJson,
                        currentReportTime,
                        source
                );
            }
        } else if (latest.getReportTime() == null
                || !latest.getReportTime().isAfter(currentReportTime)) {

            /*
             * 仅当当前数据不早于数据库中的最新上报时间时，
             * 才覆盖 latest，避免旧消息覆盖新消息。
             */
            updateLatest(
                    deviceId,
                    identifier,
                    productId,
                    valueJson,
                    currentReportTime,
                    source
            );
        }

        // =========================
        // 2. 保存设备属性历史
        // =========================

        IotDevicePropertyHistoryDO history = new IotDevicePropertyHistoryDO();

        history.setDeviceId(deviceId);
        history.setProductId(productId);
        history.setIdentifier(identifier);
        history.setValueJson(valueJson);
        history.setReportTime(currentReportTime);
        history.setSource(source);
        history.setCreateTime(LocalDateTime.now());

        historyMapper.insert(history);

        // =========================
        // 3. 更新设备影子
        // =========================

        mergeShadowReported(
                deviceId,
                identifier,
                value,
                currentReportTime
        );
    }

    /**
     * 更新设备属性最新值。
     */
    private void updateLatest(
            Long deviceId,
            String identifier,
            Long productId,
            String valueJson,
            LocalDateTime reportTime,
            String source) {

        latestMapper.update(
                null,
                new LambdaUpdateWrapper<IotDevicePropertyLatestDO>()
                        .set(IotDevicePropertyLatestDO::getProductId, productId)
                        .set(IotDevicePropertyLatestDO::getValueJson, valueJson)
                        .set(IotDevicePropertyLatestDO::getReportTime, reportTime)
                        .set(IotDevicePropertyLatestDO::getSource, source)
                        .set(IotDevicePropertyLatestDO::getUpdateTime, LocalDateTime.now())
                        .eq(IotDevicePropertyLatestDO::getDeviceId, deviceId)
                        .eq(IotDevicePropertyLatestDO::getIdentifier, identifier)
        );
    }

    /**
     * 合并设备影子 reported 数据。
     *
     * 每次属性上报时，只覆盖对应 identifier，
     * 其他已上报属性保持不变。
     */
    @SuppressWarnings("unchecked")
    private void mergeShadowReported(
            Long deviceId,
            String identifier,
            Object value,
            LocalDateTime reportTime) {

        IotDeviceShadowDO shadow = shadowMapper.selectByDeviceId(deviceId);

        Map<String, Object> reported = new LinkedHashMap<>();

        // 读取已有 reported 数据
        if (shadow != null && shadow.getReportedJson() != null) {
            try {
                Object parsed = JsonUtils.parseObject(
                        shadow.getReportedJson(),
                        Object.class
                );

                if (parsed instanceof Map) {
                    reported.putAll((Map<String, Object>) parsed);
                }
            } catch (Exception ignored) {
                // 历史影子 JSON 异常时，不影响本次属性上报
            }
        }

        // 合并当前属性
        reported.put(identifier, value);

        if (shadow == null) {
            // 首次创建设备影子
            shadow = new IotDeviceShadowDO();

            shadow.setDeviceId(deviceId);
            shadow.setVersion(1L);
            shadow.setReportedJson(JsonUtils.toJsonString(reported));
            shadow.setLastReportTime(reportTime);

            shadowMapper.insert(shadow);
        } else {
            // 更新现有设备影子
            shadow.setReportedJson(JsonUtils.toJsonString(reported));

            shadow.setVersion(
                    (shadow.getVersion() == null
                            ? 0
                            : shadow.getVersion()) + 1
            );

            shadow.setLastReportTime(reportTime);

            shadowMapper.updateById(shadow);
        }
    }

    /**
     * 判断属性值是否适合直接投影到设备属性表。
     *
     * 当前只投影：
     * - null
     * - Number
     * - Boolean
     * - String
     *
     * Map、List 等复杂对象暂不直接展开。
     */
    private boolean isProjectable(Object value) {
        return value == null
                || value instanceof Number
                || value instanceof Boolean
                || value instanceof String;
    }

}
