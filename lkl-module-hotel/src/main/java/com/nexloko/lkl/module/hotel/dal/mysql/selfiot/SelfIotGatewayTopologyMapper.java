package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 自有 IoT 网关拓扑 Mapper。
 *
 * 主要负责：
 * 1. 查询网关与子设备之间的有效拓扑关系；
 * 2. 根据房间、设备、绑定关系、MAC 等条件查询拓扑；
 * 3. 维护拓扑逻辑删除状态；
 * 4. 更新子设备配置状态；
 * 5. 更新子设备运行状态、在线状态、信号强度等动态信息。
 *
 * 网关与子设备拓扑主要存储于 h_self_iot_gateway_topology。
 */
@Mapper
public interface SelfIotGatewayTopologyMapper
        extends BaseMapperX<SelfIotGatewayTopologyDO> {

    /**
     * 在事务内锁住该子设备的全部有效拓扑，避免插件重写 ORDER BY/LIMIT/FOR UPDATE 的顺序。
     *
     * 注意：这里的 SQL 刻意不包含 ORDER BY 和 LIMIT，数据库只在语句末尾使用 FOR UPDATE；
     * 由 Java 做最新记录选择，且遇到重复有效拓扑直接拒绝修改，避免解绑误删或绑错网关。
     * 上层正式业务先锁 h_device 子设备行，保持跨网关的锁顺序一致。
     */
    @Select("SELECT * FROM h_self_iot_gateway_topology " +
            "WHERE child_device_id = #{childDeviceId} AND deleted = 0 FOR UPDATE")
    List<SelfIotGatewayTopologyDO> selectActiveRowsByChildForUpdate(@Param("childDeviceId") Long childDeviceId);

    default SelfIotGatewayTopologyDO selectActiveByChildForUpdate(Long childDeviceId) {
        if (childDeviceId == null) return null;
        List<SelfIotGatewayTopologyDO> rows = selectActiveRowsByChildForUpdate(childDeviceId);
        if (rows == null || rows.isEmpty()) return null;
        if (rows.size() > 1) {
            throw exception(HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_089, childDeviceId);
        }
        return rows.get(0);
    }

    /**
     * 同一事务中先锁 h_device 网关行，再对相关拓扑作 current read 行锁。
     * SQL 不带 ORDER BY，避免 MyBatis/JSQLParser 把 FOR UPDATE 移到排序前；
     * Java 中恢复原有 direct_index、id 升序返回顺序。
     */
    @Select("SELECT * FROM h_self_iot_gateway_topology " +
            "WHERE gateway_device_id = #{gatewayId} AND deleted = 0 FOR UPDATE")
    List<SelfIotGatewayTopologyDO> selectGatewayRowsForUpdate(@Param("gatewayId") Long gatewayId);

    default List<SelfIotGatewayTopologyDO> selectGatewayChildrenForUpdate(Long gatewayId) {
        if (gatewayId == null) return Collections.emptyList();
        List<SelfIotGatewayTopologyDO> rows = selectGatewayRowsForUpdate(gatewayId);
        if (rows == null || rows.isEmpty()) return Collections.emptyList();
        rows.sort(Comparator.comparing(SelfIotGatewayTopologyDO::getDirectIndex,
                        Comparator.nullsLast(Integer::compareTo))
                .thenComparing(SelfIotGatewayTopologyDO::getId, Comparator.nullsLast(Long::compareTo)));
        return rows;
    }

    /** 正式ACK按完整拓扑主键及双方设备ID精确删除，避免旧数据重复时误删其它网关关系。 */
    default int logicDeleteByIdAndGateway(Long topologyId, Long gatewayId, Long childId, String operator) {
        if (topologyId == null || gatewayId == null || childId == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                .set(SelfIotGatewayTopologyDO::getDeleted, true)
                .set(SelfIotGatewayTopologyDO::getUpdater, operator)
                .set(SelfIotGatewayTopologyDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotGatewayTopologyDO::getId, topologyId)
                .eq(SelfIotGatewayTopologyDO::getGatewayDeviceId, gatewayId)
                .eq(SelfIotGatewayTopologyDO::getChildDeviceId, childId)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false));
    }

    /** 兼容旧版待确认记录：只有原行仍为未确认状态时才原子提升为有效关系。 */
    default int confirmByIdAndGateway(Long topologyId, Long gatewayId, Long childId) {
        if (topologyId == null || gatewayId == null || childId == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                .set(SelfIotGatewayTopologyDO::getConfiguredFlag, 1)
                .set(SelfIotGatewayTopologyDO::getLastEventType, "mqtt_bind_ack")
                .set(SelfIotGatewayTopologyDO::getLastEventName, "网关业务回执确认BLE子设备绑定成功")
                .set(SelfIotGatewayTopologyDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotGatewayTopologyDO::getId, topologyId)
                .eq(SelfIotGatewayTopologyDO::getGatewayDeviceId, gatewayId)
                .eq(SelfIotGatewayTopologyDO::getChildDeviceId, childId)
                .eq(SelfIotGatewayTopologyDO::getConfiguredFlag, 0)
                .eq(SelfIotGatewayTopologyDO::getDeleted, false));
    }

    /**
     * 查询指定网关的全部拓扑历史（包含已经逻辑删除的解绑记录）。
     *
     * <p>MyBatis-Plus 的普通 selectList 会自动附加 deleted=0，无法读取历史解绑行，
     * 因此这里使用显式 SQL 绕过逻辑删除过滤，仅用于只读审计查询。</p>
     */
    @Select("SELECT * FROM h_self_iot_gateway_topology " +
            "WHERE gateway_device_id = #{gatewayDeviceId} ORDER BY id DESC")
    List<SelfIotGatewayTopologyDO> selectHistoryByGatewayDeviceId(@Param("gatewayDeviceId") Long gatewayDeviceId);

    /**
     * 分页查询某门店下的网关绑定生命周期，包含已逻辑删除（已解绑）记录。
     *
     * <p>这里不能使用普通 selectPage，因为 MyBatis-Plus 会自动追加 deleted=0，
     * 从而把已经解绑的审计记录过滤掉。SQL 显式按 store_id 做业务隔离，
     * 并通过设备/房间 JOIN 实现“名称、MAC、房间、操作人”统一关键字搜索。</p>
     */
    @Select({
            "<script>",
            "SELECT t.* ",
            "FROM h_self_iot_gateway_topology t ",
            "LEFT JOIN h_device gateway_device ON gateway_device.id = t.gateway_device_id ",
            "LEFT JOIN h_device child_device ON child_device.id = t.child_device_id ",
            "LEFT JOIN h_room room ON room.id = t.room_id ",
            "WHERE t.store_id = #{storeId} ",
            "<if test='gatewayDeviceId != null'> AND t.gateway_device_id = #{gatewayDeviceId} </if>",
            "<if test='deleted != null'> AND t.deleted = #{deleted} </if>",
            "<if test='keyword != null and keyword != &quot;&quot;'>",
            " AND (",
            "      t.gateway_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR gateway_device.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR t.child_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR child_device.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR room.name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR room.num LIKE CONCAT('%', #{keyword}, '%')",
            "   OR room.nickNum LIKE CONCAT('%', #{keyword}, '%')",
            "   OR t.creator LIKE CONCAT('%', #{keyword}, '%')",
            "   OR t.updater LIKE CONCAT('%', #{keyword}, '%')",
            " )",
            "</if>",
            "ORDER BY CASE WHEN t.deleted = 1 THEN t.update_time ELSE t.create_time END DESC, t.id DESC",
            "</script>"
    })
    IPage<SelfIotGatewayTopologyDO> selectHistoryPage(
            IPage<SelfIotGatewayTopologyDO> page,
            @Param("storeId") Long storeId,
            @Param("gatewayDeviceId") Long gatewayDeviceId,
            @Param("deleted") Boolean deleted,
            @Param("keyword") String keyword);

    /**
     * 统计指定门店、房间当前有效的自有 IoT 网关拓扑数量。
     *
     * <p>
     * 正常情况下，拓扑关系应由有效的 h_room_device_bind 派生。
     * 此处主要作为删除房间时的防御性兜底，
     * 防止历史异常数据仍残留有效拓扑时直接删除房间。
     * </p>
     *
     * @param storeId 门店 ID
     * @param roomId  房间 ID
     * @return 有效拓扑数量
     */
    default Long countActiveByRoomId(
            Long storeId,
            Long roomId) {

        if (storeId == null || roomId == null) {
            return 0L;
        }

        return selectCount(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getStoreId,
                                storeId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getRoomId,
                                roomId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
        );
    }

    /**
     * 判断指定门店、房间是否存在有效 IoT 网关拓扑。
     *
     * @param storeId 门店 ID
     * @param roomId  房间 ID
     * @return true：存在有效拓扑；false：不存在
     */
    default boolean existsActiveByRoomId(
            Long storeId,
            Long roomId) {

        Long count = countActiveByRoomId(
                storeId,
                roomId
        );

        return count != null && count > 0;
    }

    /**
     * 根据子设备绑定记录 ID 查询有效拓扑。
     *
     * 一个有效的 childBindId 正常情况下只应该对应一条有效拓扑记录。
     *
     * @param childBindId 子设备房间绑定 ID
     * @return 有效拓扑；不存在时返回 null
     */
    default SelfIotGatewayTopologyDO selectActiveByChildBindId(
            Long childBindId) {

        if (childBindId == null) {
            return null;
        }

        return selectOne(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getChildBindId,
                                childBindId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .last("LIMIT 1")
        );
    }

    /**
     * 根据子设备 ID 查询当前有效拓扑。
     *
     * 如果历史数据中存在多条记录，
     * 优先返回 ID 最大、即较新的有效拓扑。
     *
     * @param childDeviceId 子设备 ID
     * @return 当前有效拓扑；不存在时返回 null
     */
    default SelfIotGatewayTopologyDO selectActiveByChildDeviceId(
            Long childDeviceId) {

        if (childDeviceId == null) {
            return null;
        }

        return selectOne(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getChildDeviceId,
                                childDeviceId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .orderByDesc(
                                SelfIotGatewayTopologyDO::getId
                        )
                        .last("LIMIT 1")
        );
    }

    /**
     * 查询指定网关设备下的全部有效子设备拓扑。
     *
     * 排序规则：
     * 1. directIndex 升序；
     * 2. ID 升序。
     *
     * 主要用于网关一对多绑定子设备场景。
     *
     * @param gatewayDeviceId 网关设备 ID
     * @return 子设备拓扑列表
     */
    default List<SelfIotGatewayTopologyDO>
    selectActiveChildrenByGatewayDeviceId(Long gatewayDeviceId) {

        if (gatewayDeviceId == null) {
            return Collections.emptyList();
        }

        return selectList(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getGatewayDeviceId,
                                gatewayDeviceId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .orderByAsc(
                                SelfIotGatewayTopologyDO::getDirectIndex
                        )
                        .orderByAsc(
                                SelfIotGatewayTopologyDO::getId
                        )
        );
    }

    /**
     * 统计指定设备参与的有效拓扑数量。
     *
     * 设备既可能作为：
     * 1. 网关设备 gatewayDeviceId；
     * 2. 子设备 childDeviceId。
     *
     * 该方法通常用于删除设备前检查设备是否仍存在拓扑绑定。
     *
     * @param deviceId 设备 ID
     * @return 有效拓扑数量
     */
    default Long countActiveByDeviceId(Long deviceId) {
        if (deviceId == null) {
            return 0L;
        }

        return selectCount(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .and(
                                wrapper -> wrapper
                                        .eq(
                                                SelfIotGatewayTopologyDO::getGatewayDeviceId,
                                                deviceId
                                        )
                                        .or()
                                        .eq(
                                                SelfIotGatewayTopologyDO::getChildDeviceId,
                                                deviceId
                                        )
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
        );
    }

    /**
     * 根据网关设备 ID + 直连索引查询有效拓扑。
     *
     * directIndex 用于标识网关下的子设备直连槽位/索引。
     *
     * @param gatewayDeviceId 网关设备 ID
     * @param directIndex     直连索引
     * @return 有效拓扑；不存在时返回 null
     */
    default SelfIotGatewayTopologyDO
    selectActiveByGatewayDeviceAndDirectIndex(
            Long gatewayDeviceId,
            Integer directIndex) {

        if (gatewayDeviceId == null || directIndex == null) {
            return null;
        }

        return selectOne(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getGatewayDeviceId,
                                gatewayDeviceId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDirectIndex,
                                directIndex
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .last("LIMIT 1")
        );
    }

    /**
     * 根据网关绑定 ID + 直连索引查询有效拓扑。
     *
     * 与 selectActiveByGatewayDeviceAndDirectIndex 的区别：
     * 此方法使用 gatewayBindId 查询，
     * 主要兼容基于房间设备绑定记录建立的拓扑关系。
     *
     * @param gatewayBindId 网关房间绑定 ID
     * @param directIndex   直连索引
     * @return 有效拓扑；不存在时返回 null
     */
    default SelfIotGatewayTopologyDO
    selectActiveByGatewayAndDirectIndex(
            Long gatewayBindId,
            Integer directIndex) {

        if (gatewayBindId == null || directIndex == null) {
            return null;
        }

        return selectOne(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getGatewayBindId,
                                gatewayBindId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDirectIndex,
                                directIndex
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .last("LIMIT 1")
        );
    }

    /**
     * 根据网关 MAC + 子设备 MAC 查询有效拓扑。
     *
     * 查询前统一对 MAC 地址执行标准化：
     * - 去除冒号 ":"
     * - 去除横线 "-"
     * - 去除空格
     * - 转换为大写
     *
     * @param gatewayMac 网关 MAC
     * @param childMac   子设备 MAC
     * @return 有效拓扑；不存在时返回 null
     */
    default SelfIotGatewayTopologyDO selectActiveByGatewayChildMac(
            String gatewayMac,
            String childMac) {

        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);

        if (gateway == null || child == null) {
            return null;
        }

        return selectOne(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getGatewayMac,
                                gateway
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getChildMac,
                                child
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .last("LIMIT 1")
        );
    }

    /**
     * 根据网关绑定 ID 查询全部有效子设备拓扑。
     *
     * 按 directIndex 升序排列。
     *
     * @param gatewayBindId 网关房间绑定 ID
     * @return 子设备拓扑列表
     */
    default List<SelfIotGatewayTopologyDO>
    selectActiveChildrenByGatewayBindId(Long gatewayBindId) {

        if (gatewayBindId == null) {
            return Collections.emptyList();
        }

        return selectList(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getGatewayBindId,
                                gatewayBindId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .orderByAsc(
                                SelfIotGatewayTopologyDO::getDirectIndex
                        )
        );
    }

    /**
     * 根据网关 MAC 查询全部有效子设备拓扑。
     *
     * 该方法适用于只有网关 MAC、
     * 暂时无法确定 gatewayDeviceId / gatewayBindId 的协议处理场景。
     *
     * @param gatewayMac 网关 MAC
     * @return 子设备拓扑列表
     */
    default List<SelfIotGatewayTopologyDO>
    selectActiveChildrenByGatewayMac(String gatewayMac) {

        String gateway = normalizeMac(gatewayMac);

        if (gateway == null) {
            return Collections.emptyList();
        }

        return selectList(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(
                                SelfIotGatewayTopologyDO::getGatewayMac,
                                gateway
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
                        .orderByAsc(
                                SelfIotGatewayTopologyDO::getDirectIndex
                        )
        );
    }

    /**
     * 根据子设备绑定 ID 逻辑删除有效拓扑。
     *
     * 删除时同步记录：
     * - deleted = true
     * - updater
     * - updateTime
     *
     * @param childBindId 子设备绑定 ID
     * @param updater     更新人/来源
     * @return 受影响记录数
     */
    default int logicDeleteByChildBindId(
            Long childBindId,
            String updater) {

        if (childBindId == null) {
            return 0;
        }

        return update(
                null,
                new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                        .set(
                                SelfIotGatewayTopologyDO::getDeleted,
                                true
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getUpdater,
                                updater
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getUpdateTime,
                                LocalDateTime.now()
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getChildBindId,
                                childBindId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
        );
    }

    /**
     * 根据子设备 ID 逻辑删除有效拓扑。
     *
     * 主要用于设备管理层解除网关与子设备之间的逻辑拓扑关系。
     *
     * @param childDeviceId 子设备 ID
     * @param updater       更新人/来源
     * @return 受影响记录数
     */
    default int logicDeleteByChildDeviceId(
            Long childDeviceId,
            String updater) {

        if (childDeviceId == null) {
            return 0;
        }

        return update(
                null,
                new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                        .set(
                                SelfIotGatewayTopologyDO::getDeleted,
                                true
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getUpdater,
                                updater
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getUpdateTime,
                                LocalDateTime.now()
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getChildDeviceId,
                                childDeviceId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
        );
    }

    /**
     * 更新指定子设备的配置状态。
     *
     * 可同时记录最近一次设备事件类型、事件名称和最后活跃时间。
     *
     * configuredFlag 通常用于表示：
     * - 是否已经完成网关侧配置；
     * - 是否已经完成 F004 / BLE_DIRECT 等实际物理配置。
     *
     * 具体状态值以业务枚举定义为准。
     *
     * @param childDeviceId 子设备 ID
     * @param configuredFlag 配置状态
     * @param eventType      最近事件类型，可为空
     * @param eventName      最近事件名称，可为空
     * @return 受影响记录数
     */
    default int updateConfiguredFlagByChildDeviceId(
            Long childDeviceId,
            Integer configuredFlag,
            String eventType,
            String eventName) {

        if (childDeviceId == null || configuredFlag == null) {
            return 0;
        }

        return update(
                null,
                new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                        .set(
                                SelfIotGatewayTopologyDO::getConfiguredFlag,
                                configuredFlag
                        )
                        .set(
                                eventType != null,
                                SelfIotGatewayTopologyDO::getLastEventType,
                                eventType
                        )
                        .set(
                                eventName != null,
                                SelfIotGatewayTopologyDO::getLastEventName,
                                eventName
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getLastSeenTime,
                                LocalDateTime.now()
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getChildDeviceId,
                                childDeviceId
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        )
        );
    }

    /**
     * 将 BLE_DIRECT 绑定重新置为“待设备确认”。
     *
     * <p>用于重新下发 F0/04 绑定前清理历史成功态，避免 configured_flag=1、
     * direct_connect_status=1 与本次新事务并存造成 UI/业务误判。在线状态不在这里强制修改，
     * 因为“设备是否在线”和“本次绑定是否已确认”是两个独立维度。</p>
     */
    default int markBindPendingByChildDeviceId(Long childDeviceId, String eventType, String eventName) {
        if (childDeviceId == null) {
            return 0;
        }
        return update(
                null,
                new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                        .set(SelfIotGatewayTopologyDO::getConfiguredFlag, 0)
                        .set(SelfIotGatewayTopologyDO::getDirectConnectStatus, 0)
                        .set(eventType != null, SelfIotGatewayTopologyDO::getLastEventType, eventType)
                        .set(eventName != null, SelfIotGatewayTopologyDO::getLastEventName, eventName)
                        .set(SelfIotGatewayTopologyDO::getLastSeenTime, LocalDateTime.now())
                        .eq(SelfIotGatewayTopologyDO::getChildDeviceId, childDeviceId)
                        .eq(SelfIotGatewayTopologyDO::getDeleted, false)
        );
    }

    /**
     * 更新网关子设备拓扑运行时状态。
     *
     * 可更新内容包括：
     * 1. 子设备在线状态；
     * 2. 直连状态；
     * 3. 信号强度；
     * 4. 最近广播原始 HEX；
     * 5. 最近事件类型；
     * 6. 最近事件名称；
     * 7. 原始 JSON；
     * 8. 最后上报时间；
     * 9. 最后活跃时间。
     *
     * <p>
     * 当 reportTime 不为空时，
     * 仅允许 reportTime 大于等于数据库 lastReportTime 的数据更新，
     * 避免 MQTT 延迟消息或乱序消息使用旧状态覆盖新状态。
     * </p>
     *
     * @param id                  拓扑记录 ID
     * @param onlineStatus        在线状态
     * @param directConnectStatus 直连状态
     * @param signalStrength      信号强度
     * @param lastBroadcastHex    最近广播 HEX
     * @param lastEventType       最近事件类型
     * @param lastEventName       最近事件名称
     * @param rawJson             原始 JSON
     * @param reportTime          设备实际上报时间
     * @return 受影响记录数
     */
    default int updateRuntimeStatus(
            Long id,
            Integer onlineStatus,
            Integer directConnectStatus,
            Integer signalStrength,
            String lastBroadcastHex,
            String lastEventType,
            String lastEventName,
            String rawJson,
            LocalDateTime reportTime) {

        if (id == null) {
            return 0;
        }

        LambdaUpdateWrapper<SelfIotGatewayTopologyDO> wrapper =
                new LambdaUpdateWrapper<SelfIotGatewayTopologyDO>()
                        .set(
                                onlineStatus != null,
                                SelfIotGatewayTopologyDO::getOnlineStatus,
                                onlineStatus
                        )
                        .set(
                                directConnectStatus != null,
                                SelfIotGatewayTopologyDO::getDirectConnectStatus,
                                directConnectStatus
                        )
                        .set(
                                signalStrength != null,
                                SelfIotGatewayTopologyDO::getSignalStrength,
                                signalStrength
                        )
                        .set(
                                lastBroadcastHex != null,
                                SelfIotGatewayTopologyDO::getLastBroadcastHex,
                                lastBroadcastHex
                        )
                        .set(
                                lastEventType != null,
                                SelfIotGatewayTopologyDO::getLastEventType,
                                lastEventType
                        )
                        .set(
                                lastEventName != null,
                                SelfIotGatewayTopologyDO::getLastEventName,
                                lastEventName
                        )
                        .set(
                                rawJson != null,
                                SelfIotGatewayTopologyDO::getRawJson,
                                rawJson
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getLastReportTime,
                                reportTime == null
                                        ? LocalDateTime.now()
                                        : reportTime
                        )
                        .set(
                                SelfIotGatewayTopologyDO::getLastSeenTime,
                                LocalDateTime.now()
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getId,
                                id
                        )
                        .eq(
                                SelfIotGatewayTopologyDO::getDeleted,
                                false
                        );

        /*
         * 如果设备明确携带 reportTime：
         *
         * 只允许：
         * 1. 数据库还没有 lastReportTime；
         * 2. 数据库 lastReportTime <= 当前 reportTime。
         *
         * 从而避免旧 MQTT 消息覆盖较新的设备运行状态。
         */
        if (reportTime != null) {
            wrapper.and(
                    w -> w
                            .isNull(
                                    SelfIotGatewayTopologyDO::getLastReportTime
                            )
                            .or()
                            .le(
                                    SelfIotGatewayTopologyDO::getLastReportTime,
                                    reportTime
                            )
            );
        }

        return update(null, wrapper);
    }

    /**
     * 标准化 MAC 地址。
     *
     * 统一规则：
     * 1. 去除首尾空白；
     * 2. 去除 ":"；
     * 3. 去除 "-"；
     * 4. 去除空格；
     * 5. 转换为大写。
     *
     * 示例：
     *
     * aa:bb:cc:dd:ee:ff
     * ->
     * AABBCCDDEEFF
     *
     * @param mac 原始 MAC 地址
     * @return 标准化 MAC；空值返回 null
     */
    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }

        String value = mac.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();

        return value.isEmpty()
                ? null
                : value;
    }

}
