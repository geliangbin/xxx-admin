package com.nexloko.lkl.module.hotel.dal.mysql.device;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DevicePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mapper
public interface DeviceMapper extends BaseMapperX<DeviceDO> {

    /** 串行化同一网关的F0/04槽位分配。调用者必须运行在数据库事务中。 */
    @Select("SELECT id FROM h_device WHERE id = #{gatewayId} AND deleted = 0 FOR UPDATE")
    Long lockGatewayForPhysicalBinding(@Param("gatewayId") Long gatewayId);


    /** 对每把门锁加数据库行锁：串行化“两个不同网关争抢同一门锁”的操作。 */
    @Select("SELECT id FROM h_device WHERE id = #{childId} AND deleted = 0 FOR UPDATE")
    Long lockChildForPhysicalBinding(@Param("childId") Long childId);



    default PageResult<DeviceDO> selectPage(DevicePageReqVO reqVO) {
        return selectPage(reqVO, buildDeviceQueryWrapper(reqVO, true));
    }

    /**
     * 查询可绑定设备列表。
     *
     * 核心原则：
     * 1. 可绑定状态以 h_room_device_bind 当前有效绑定关系为准；
     * 2. h_device.bind_status 只作为冗余展示字段，不能作为唯一判断依据；
     * 3. 这样可以避免 h_device.bind_status 为 NULL、1 或历史脏数据时，明明未绑定却不出现在绑定弹窗。
     */
    default List<DeviceDO> selectAvailableList(DevicePageReqVO reqVO) {
        return selectAvailableListForBindSearch(reqVO, false);
    }

    /**
     * 绑定弹窗专用的未绑定设备查询。
     *
     * <p>门店端没有全局库存浏览权限，因此只能在已通过服务层门店权限校验、且带有明确
     * keyword/deviceType 的搜索请求中调用本方法。scopedSearch=true 时限制最多返回 50 条，
     * 防止通过绑定弹窗枚举全平台未绑定库存。</p>
     */
    default List<DeviceDO> selectAvailableListForBindSearch(DevicePageReqVO reqVO, boolean scopedSearch) {
        LambdaQueryWrapperX<DeviceDO> wrapper = buildDeviceQueryWrapper(reqVO, false);

        wrapper.notExists("SELECT 1 "
                + "FROM h_room_device_bind b "
                + "WHERE b.deleted = 0 "
                + "AND (b.device_id = h_device.id OR (b.device_mac IS NOT NULL AND h_device.device_mac IS NOT NULL "
                + "AND REPLACE(REPLACE(REPLACE(UPPER(b.device_mac), ':', ''), '-', ''), ' ', '') = "
                + "REPLACE(REPLACE(REPLACE(UPPER(h_device.device_mac), ':', ''), '-', ''), ' ', '')))");

        if (scopedSearch) {
            // 固定常量，不接收前端控制，避免动态 SQL 片段风险。
            wrapper.last("LIMIT 50");
        }
        return selectList(wrapper);
    }

    /**
     * 已绑定
     * @param reqVO
     * @return
     */
    default List<DeviceDO> selectBindedList(DevicePageReqVO reqVO) {
        return selectBindedListForBindSearch(reqVO, false);
    }

    /**
     * 绑定弹窗专用的已绑定设备查询。
     *
     * <p>已绑定设备必须按全局有效绑定关系查询，不能再叠加当前用户授权门店 EXISTS 条件。
     * 否则设备如果绑定在用户当前未授权的门店，会同时被“未绑定查询”的 NOT EXISTS
     * 和“已绑定查询”的门店范围过滤，最终在两个列表中都消失。</p>
     *
     * <p>门店端只允许在明确门店、设备类型及至少 4 位关键字的请求中调用；限制最多返回 50 条，
     * 避免绑定弹窗成为全局设备枚举接口。是否允许换绑仍由绑定业务服务按原门店权限二次校验。</p>
     */
    default List<DeviceDO> selectBindedListForBindSearch(DevicePageReqVO reqVO, boolean scopedSearch) {
        LambdaQueryWrapperX<DeviceDO> wrapper = buildDeviceQueryWrapper(reqVO, false);

        wrapper.exists("SELECT 1 "
                + "FROM h_room_device_bind b "
                + "WHERE b.deleted = 0 "
                + "AND (b.device_id = h_device.id OR (b.device_mac IS NOT NULL AND h_device.device_mac IS NOT NULL "
                + "AND REPLACE(REPLACE(REPLACE(UPPER(b.device_mac), ':', ''), '-', ''), ' ', '') = "
                + "REPLACE(REPLACE(REPLACE(UPPER(h_device.device_mac), ':', ''), '-', ''), ' ', '')))");

        if (scopedSearch) {
            wrapper.last("LIMIT 50");
        }
        return selectList(wrapper);
    }


    /**
     * 构建设备通用查询条件。
     *
     * @param includeBindStatus 是否使用 h_device.bind_status 过滤。普通设备分页可以使用；
     *                          可绑定设备列表不能使用，因为绑定状态应该从 h_room_device_bind 推导。
     */
    static LambdaQueryWrapperX<DeviceDO> buildDeviceQueryWrapper(DevicePageReqVO reqVO, boolean includeBindStatus) {
        DevicePageReqVO query = reqVO == null ? new DevicePageReqVO() : reqVO;

        LambdaQueryWrapperX<DeviceDO> wrapper = new LambdaQueryWrapperX<DeviceDO>()
                .likeIfPresent(DeviceDO::getDeviceMac, normalizeMac(query.getDeviceMac()))
                .likeIfPresent(DeviceDO::getDeviceSn, query.getDeviceSn())
                .likeIfPresent(DeviceDO::getDeviceName, query.getDeviceName())
                .likeIfPresent(DeviceDO::getProductName, query.getProductName())
                .eqIfPresent(DeviceDO::getDeviceType, query.getDeviceType())
                .eqIfPresent(DeviceDO::getModelId, query.getModelId())
                .eqIfPresent(DeviceDO::getDeviceSource, query.getDeviceSource())
                .eqIfPresent(DeviceDO::getProtocolVersion, normalizeVersion(query.getProtocolVersion()))
                .eqIfPresent(DeviceDO::getHardwareVersion, query.getHardwareVersion())
                .eqIfPresent(DeviceDO::getFirmwareVersion, query.getFirmwareVersion())
                .eqIfPresent(DeviceDO::getActivationStatus, query.getActivationStatus())
                .eqIfPresent(DeviceDO::getLockStatus, query.getLockStatus())
                .eqIfPresent(DeviceDO::getPower, query.getPower())
                .eqIfPresent(DeviceDO::getTestStatus, query.getTestStatus())
                .eqIfPresent(DeviceDO::getOnlineStatus, query.getOnlineStatus())
                .eqIfPresent(DeviceDO::getStatus, query.getStatus())
                .likeIfPresent(DeviceDO::getTesterPhone, query.getTesterPhone())
                .likeIfPresent(DeviceDO::getInstallerPhone, query.getInstallerPhone())
                .betweenIfPresent(DeviceDO::getCreateTime, query.getCreateTime())
                .eq(DeviceDO::getDeleted, false)
                .orderByDesc(DeviceDO::getId);

        // 根据 subType 转换为 hardware_version 查询
        // deviceType=7, subType='BLE' → hardware_version='51' (蓝牙网关)
        // deviceType=4, subType='BLE' → hardware_version IN ('11', '12') (蓝牙取电开关)
        // deviceType=4, subType='WIFI' → hardware_version='10' (联网取电开关)
        // deviceType=7, subType='WIFI' → hardware_version='50' (wifi网关)
        if (StrUtil.isNotBlank(query.getSubType()) && query.getDeviceType() != null) {
            DeviceTypeEnum deviceTypeEnum = DeviceTypeEnum.ofType(query.getDeviceType());
            List<String> hardwareVersions = deviceTypeEnum.getHardwareVersions(query.getSubType());
            
            if (hardwareVersions != null && !hardwareVersions.isEmpty()) {
                if (hardwareVersions.size() == 1) {
                    wrapper.eq(DeviceDO::getHardwareVersion, hardwareVersions.get(0));
                } else {
                    wrapper.in(DeviceDO::getHardwareVersion, hardwareVersions);
                }
            }
        }

        // 绑定弹窗使用 keyword 做模糊搜索：输入一段 MAC、SN、设备名称或产品名称，都可以从 h_device 中查到候选设备。
        // 注意：MAC 先统一去掉冒号/横杠/空格并转大写，避免用户输入格式不同导致查不到。
        if (StrUtil.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            String macKeyword = normalizeMac(keyword);
            if (StrUtil.isNotBlank(macKeyword)) {
                wrapper.and(w -> w
                        .like(DeviceDO::getDeviceMac, macKeyword)
                        // 兼容历史设备 MAC 带冒号/横杠/空格的存量数据；动态值使用参数绑定。
                        .or().apply(
                                "REPLACE(REPLACE(REPLACE(UPPER(device_mac), ':', ''), '-', ''), ' ', '') LIKE {0}",
                                "%" + macKeyword + "%")
                        .or().like(DeviceDO::getDeviceSn, keyword)
                        .or().like(DeviceDO::getDeviceName, keyword)
                        .or().like(DeviceDO::getProductName, keyword));
            } else {
                wrapper.and(w -> w.like(DeviceDO::getDeviceSn, keyword)
                        .or().like(DeviceDO::getDeviceName, keyword)
                        .or().like(DeviceDO::getProductName, keyword));
            }
        }

        if (includeBindStatus) {
            wrapper.eqIfPresent(DeviceDO::getBindStatus, query.getBindStatus());
        }

        return wrapper;
    }



    /**
     * 按型号批量统计当前设备数量。
     *
     * <p>产品分页不能逐条 count，否则一页 20 个产品就会产生 20 次额外 SQL。
     * 这里直接在 h_device 上按 model_id GROUP BY，一次拿回本页所有产品的设备数。</p>
     */
    default Map<Long, Long> selectCountMapByModelIds(Collection<Long> modelIds) {
        if (modelIds == null || modelIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> rows = selectMaps(new QueryWrapper<DeviceDO>()
                .select("model_id", "COUNT(1) AS device_count")
                .in("model_id", modelIds)
                .eq("deleted", false)
                .groupBy("model_id"));
        Map<Long, Long> result = new HashMap<>();
        for (Map<String, Object> row : rows) {
            // 不同 JDBC 驱动对 selectMaps 的列别名大小写处理可能不同，兼容 MySQL 常见的两种返回。
            Object modelId = row.get("model_id");
            if (modelId == null) {
                modelId = row.get("MODEL_ID");
            }
            Object count = row.get("device_count");
            if (count == null) {
                count = row.get("DEVICE_COUNT");
            }
            if (modelId instanceof Number && count instanceof Number) {
                result.put(((Number) modelId).longValue(), ((Number) count).longValue());
            }
        }
        return result;
    }

    default DeviceDO selectByDeviceMac(String deviceMac) {
        if (deviceMac == null || deviceMac.trim().isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getDeviceMac, normalizeMac(deviceMac))
                .eq(DeviceDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default List<DeviceDO> selectActiveByIdsOrMacs(Collection<Long> ids, Collection<String> normalizedMacs) {
        if (ids.isEmpty() && normalizedMacs.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<DeviceDO> query = new LambdaQueryWrapper<DeviceDO>()
                .select(DeviceDO::getId, DeviceDO::getDeviceMac, DeviceDO::getDeviceType,
                        DeviceDO::getHardwareVersion, DeviceDO::getFirmwareVersion,
                        DeviceDO::getPower, DeviceDO::getLastBroadcast, DeviceDO::getLastBroadcastTime)
                .eq(DeviceDO::getDeleted, false);
        if (ids.isEmpty()) {
            query.in(DeviceDO::getDeviceMac, normalizedMacs);
        } else if (normalizedMacs.isEmpty()) {
            query.in(DeviceDO::getId, ids);
        } else {
            query.and(identity -> identity.in(DeviceDO::getId, ids).or().in(DeviceDO::getDeviceMac, normalizedMacs));
        }
        return selectList(query);
    }

    default int updateBindStatus(Long deviceId, Integer bindStatus, String updater) {
        if (deviceId == null || bindStatus == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getBindStatus, bindStatus)
                .set(DeviceDO::getUpdater, updater)
                .eq(DeviceDO::getId, deviceId)
                .eq(DeviceDO::getDeleted, false));
    }


    /** 仅更新固件展示版本，避免携带旧 DeviceDO 整行回写覆盖在线态。 */
    default int updateFirmwareVersionById(Long deviceId, String firmwareVersion, String updater) {
        if (deviceId == null || StrUtil.isBlank(firmwareVersion)) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getFirmwareVersion, firmwareVersion.trim())
                .set(DeviceDO::getUpdater, updater)
                .eq(DeviceDO::getId, deviceId)
                .eq(DeviceDO::getDeleted, false));
    }

    /**
     * MQTT 在线状态同步：只更新 h_device.online_status，EMQX 运行时详情写入 iot_device_session。
     */
    default int updateOnlineStatusById(Long deviceId, Integer onlineStatus, String updater) {
        if (deviceId == null || onlineStatus == null) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getOnlineStatus, onlineStatus)
                .set(DeviceDO::getUpdater, updater)
                .eq(DeviceDO::getId, deviceId)
                .eq(DeviceDO::getDeleted, false));
    }

    /**
     * MQTT 首次/再次成功连接：同步在线状态，并把库存设备标记为“已激活”。
     *
     * <p>h_device.activation_status 的既有语义是：0未知、1未激活、2已激活、3测试模式。
     * 成功通过三元组认证并建立 EMQX 会话，已经足以证明设备完成平台激活；后续离线只更新
     * online_status，不应重新退回“未激活”。</p>
     */
    default int markMqttConnectedById(Long deviceId, String updater) {
        if (deviceId == null) {
            return 0;
        }

        // 在线状态必须无条件推进；测试模式(activation_status=3)属于独立生命周期，不能被覆盖。
        int rows = updateOnlineStatusById(deviceId, 1, updater);
        update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getActivationStatus, 2)
                .set(DeviceDO::getUpdater, updater)
                .eq(DeviceDO::getId, deviceId)
                .eq(DeviceDO::getDeleted, false)
                .and(x -> x.isNull(DeviceDO::getActivationStatus)
                        .or()
                        .ne(DeviceDO::getActivationStatus, 3)));
        return rows;
    }

    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
    }

    static String normalizeVersion(String value) {
        if (value == null) {
            return null;
        }
        return value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }

}
