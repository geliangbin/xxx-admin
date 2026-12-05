package com.nexloko.lkl.module.hotel.dal.mysql.log;

import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 日志记录 Mapper
 *
 * @author jack
 */
@Mapper
public interface LogMapper extends BaseMapperX<LogDO> {

    default PageResult<LogDO> selectPage(LogPageReqVO reqVO) {
        LambdaQueryWrapperX<LogDO> wrapper = new LambdaQueryWrapperX<LogDO>()
                // 精确匹配：酒店、类型
                .eqIfPresent(LogDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(LogDO::getType, reqVO.getType())

                // 如果 deviceId 是数值型，继续精确匹配
                .eqIfPresent(LogDO::getDeviceId, reqVO.getDeviceId())

                // 字符串字段模糊查询
                .likeIfPresent(LogDO::getRoom, reqVO.getRoom())
                .likeIfPresent(LogDO::getContentStr, reqVO.getContentStr())
                .likeIfPresent(LogDO::getCmd, reqVO.getCmd())
                .likeIfPresent(LogDO::getSendCmd, reqVO.getSendCmd())
                .likeIfPresent(LogDO::getMessageId, reqVO.getMessageId())
                .likeIfPresent(LogDO::getSource, reqVO.getSource())
                .likeIfPresent(LogDO::getExecuteResult, reqVO.getExecuteResult())
                .likeIfPresent(LogDO::getPower, reqVO.getPower())
                .likeIfPresent(LogDO::getVersion, reqVO.getVersion())
                .likeIfPresent(LogDO::getDeviceMac, reqVO.getDeviceMac())
                .likeIfPresent(LogDO::getStoreCode, reqVO.getStoreCode())
                .likeIfPresent(LogDO::getActivation, reqVO.getActivation())
                .likeIfPresent(LogDO::getProtocol, reqVO.getProtocol())
                .likeIfPresent(LogDO::getHardware, reqVO.getHardware())
                .likeIfPresent(LogDO::getFirmware, reqVO.getFirmware())
                .likeIfPresent(LogDO::getReadCardRegion, reqVO.getReadCardRegion())
                .likeIfPresent(LogDO::getCrc, reqVO.getCrc())
                .likeIfPresent(LogDO::getRecordMessageId, reqVO.getRecordMessageId())
                .likeIfPresent(LogDO::getBuilding, reqVO.getBuilding())
                .likeIfPresent(LogDO::getFloor, reqVO.getFloor())
                .likeIfPresent(LogDO::getFunctionMode, reqVO.getFunctionMode())
                .likeIfPresent(LogDO::getContent, reqVO.getContent())
                .likeIfPresent(LogDO::getBaseId, reqVO.getBaseId())
                .likeIfPresent(LogDO::getPhone, reqVO.getPhone())
                .likeIfPresent(LogDO::getDescription, reqVO.getDescription())

                // 时间范围查询
                .betweenIfPresent(LogDO::getSendTime, reqVO.getSendTime())
                .betweenIfPresent(LogDO::getCreateTime, reqVO.getCreateTime());

        String commandKeyword = StrUtil.trimToNull(reqVO.getCommandKeyword());
        if (StrUtil.isNotBlank(commandKeyword)) {
            wrapper.and(q -> q.like(LogDO::getCmd, commandKeyword)
                    .or()
                    .like(LogDO::getSendCmd, commandKeyword)
                    .or()
                    .like(LogDO::getContent, commandKeyword)
                    .or()
                    .like(LogDO::getContentStr, commandKeyword));
        }

        wrapper.orderByDesc(LogDO::getId);
        return selectPage(reqVO, wrapper);
    }

    default List<LogDO> selectByDeviceIdAndTimeRange(Long deviceId,
                                                     LocalDateTime beginTime,
                                                     LocalDateTime endTime
                                                     ) {
        return this.selectList(new LambdaQueryWrapper<LogDO>()
                .eq(LogDO::getDeviceId, deviceId)
                .ge(beginTime != null, LogDO::getCreateTime, beginTime)
                .le(endTime != null, LogDO::getCreateTime, endTime)
                .eq(LogDO::getDeleted, false)
                .orderByDesc(LogDO::getCreateTime)
                .orderByDesc(LogDO::getId));
    }


    /**
     * 根据房间上下文查询门锁日志
     *
     * 查询策略：
     * 1. 必须带 storeId，避免跨门店查询
     * 2. 优先按 deviceMac 查询
     * 3. 如果房间 deviceId 是纯数字，再兼容按 deviceId 查询
     * 4. 兜底按 room 房间号查询
     * 5. 带入住时间范围，避免查出无关历史日志
     *
     * 最终 SQL 逻辑类似：
     *
     * SELECT *
     * FROM lock_log
     * WHERE deleted = 0
     *   AND tenant_id = 当前租户
     *   AND store_id = 当前门店
     *   AND create_time BETWEEN 入住时间 AND 退房时间
     *   AND (
     *        deviceMac = 房间设备号
     *        OR deviceId = 数字设备ID
     *        OR room = 房间号
     *        OR room = 房间昵称号
     *   )
     * ORDER BY create_time DESC, id DESC
     *
     * @param storeId 当前门店ID
     * @param roomDeviceId 房间表 h_room.device_id，可能是数字，也可能是 MAC/SN
     * @param numericDeviceId 如果 roomDeviceId 是纯数字，则传 Long；否则传 null
     * @param roomNum 房间号
     * @param roomNickNum 房间昵称号
     * @param beginTime 开始时间，一般为入住时间
     * @param endTime 结束时间，一般为退房时间；如果未退房，用当前时间
     * @return 门锁日志列表
     */
    default List<LogDO> selectByRoomLockContextAndStoreIdAndTimeRange(Long storeId,
                                                                      String roomDeviceId,
                                                                      Long numericDeviceId,
                                                                      String roomNum,
                                                                      String roomNickNum,
                                                                      LocalDateTime beginTime,
                                                                      LocalDateTime endTime) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        String deviceMac = StrUtil.trimToNull(roomDeviceId);
        String finalRoomNum = StrUtil.trimToNull(roomNum);
        String finalRoomNickNum = StrUtil.trimToNull(roomNickNum);

        boolean hasDeviceMac = StrUtil.isNotBlank(deviceMac);
        boolean hasNumericDeviceId = numericDeviceId != null;
        boolean hasRoomNum = StrUtil.isNotBlank(finalRoomNum);
        boolean hasRoomNickNum = StrUtil.isNotBlank(finalRoomNickNum)
                && !StrUtil.equals(finalRoomNickNum, finalRoomNum);

        // 没有任何可用查询条件时，直接返回空
        // 避免只按 storeId + 时间范围查出当前门店大量无关日志
        if (!hasDeviceMac && !hasNumericDeviceId && !hasRoomNum && !hasRoomNickNum) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<LogDO> wrapper = new LambdaQueryWrapper<>();

        // 必须限制门店
        wrapper.eq(LogDO::getStoreId, storeId);

        // 时间范围：这里沿用你原来的 create_time 查询逻辑
        if (beginTime != null) {
            wrapper.ge(LogDO::getCreateTime, beginTime);
        }
        if (endTime != null) {
            wrapper.le(LogDO::getCreateTime, endTime);
        }

        // 核心查询条件：
        // deviceMac = roomDeviceId
        // OR deviceId = numericDeviceId
        // OR room = roomNum
        // OR room = roomNickNum
        wrapper.and(q -> {
            if (hasDeviceMac) {
                q.eq(LogDO::getDeviceMac, deviceMac);
            }

            if (hasNumericDeviceId) {
                if (hasDeviceMac) {
                    q.or();
                }
                q.eq(LogDO::getDeviceId, numericDeviceId);
            }

            if (hasRoomNum) {
                if (hasDeviceMac || hasNumericDeviceId) {
                    q.or();
                }
                q.eq(LogDO::getRoom, finalRoomNum);
            }

            if (hasRoomNickNum) {
                if (hasDeviceMac || hasNumericDeviceId || hasRoomNum) {
                    q.or();
                }
                q.eq(LogDO::getRoom, finalRoomNickNum);
            }
        });

        wrapper.orderByDesc(LogDO::getCreateTime)
                .orderByDesc(LogDO::getId);

        return selectList(wrapper);
    }

    /**
     * 旧方法：只适合明确知道 lock_log.deviceId 是数字设备ID时使用。
     *
     * 当前房间详情场景不建议继续调用这个方法。
     * 因为 h_room.device_id 可能是 EF96482708A4 这种字符串，
     * 这种值应该查 lock_log.deviceMac，而不是 lock_log.deviceId。
     */
    @Deprecated
    default List<LogDO> selectByDeviceIdAndStoreIdAndTimeRange(Long deviceId,
                                                               Long storeId,
                                                               LocalDateTime beginTime,
                                                               LocalDateTime endTime) {
        if (deviceId == null || storeId == null) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<LogDO> wrapper = new LambdaQueryWrapper<>();

        wrapper.eq(LogDO::getDeviceId, deviceId)
                .eq(LogDO::getStoreId, storeId);

        if (beginTime != null) {
            wrapper.ge(LogDO::getCreateTime, beginTime);
        }
        if (endTime != null) {
            wrapper.le(LogDO::getCreateTime, endTime);
        }

        wrapper.orderByDesc(LogDO::getCreateTime)
                .orderByDesc(LogDO::getId);

        return selectList(wrapper);
    }

}