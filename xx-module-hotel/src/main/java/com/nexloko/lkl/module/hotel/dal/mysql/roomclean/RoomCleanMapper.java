package com.nexloko.lkl.module.hotel.dal.mysql.roomclean;

import java.util.*;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomclean.RoomCleanDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo.*;

/**
 * 酒店房间打扫记录 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface RoomCleanMapper extends BaseMapperX<RoomCleanDO> {

    default PageResult<RoomCleanDO> selectPage(RoomCleanPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<RoomCleanDO>()
                .eqIfPresent(RoomCleanDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(RoomCleanDO::getRoomId, reqVO.getRoomId())
                .eqIfPresent(RoomCleanDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(RoomCleanDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(RoomCleanDO::getRemark, reqVO.getRemark())
                .orderByDesc(RoomCleanDO::getId));
    }

    /**
     * 飞房告警识别：判断事件时间附近是否存在清洁工单/打扫记录。
     *
     * <p>LockLink 文档中“疑似飞房、非订单期开锁”都要求排除清洁工单。
     * 当前项目没有更细的 PMS 清洁工单计划时间字段，因此按 h_room_clean.create_time 做兜底判断：</p>
     * <ul>
     *   <li>事件前 lookBackMinutes 分钟内存在清洁记录：认为可能是正常保洁；</li>
     *   <li>事件后 lookForwardMinutes 分钟内补录清洁记录：也暂不按无工单飞房处理。</li>
     * </ul>
     */
    default boolean existsCleanWorkOrderForAlert(Long storeId, Long roomId, LocalDateTime eventTime,
                                                Integer lookBackMinutes, Integer lookForwardMinutes) {
        if (storeId == null || roomId == null || eventTime == null) {
            return false;
        }
        int before = lookBackMinutes == null || lookBackMinutes < 0 ? 180 : lookBackMinutes;
        int after = lookForwardMinutes == null || lookForwardMinutes < 0 ? 30 : lookForwardMinutes;

        LocalDateTime beginTime = eventTime.minusMinutes(before);
        LocalDateTime endTime = eventTime.plusMinutes(after);

        Long count = selectCount(new LambdaQueryWrapper<RoomCleanDO>()
                .eq(RoomCleanDO::getStoreId, storeId)
                .eq(RoomCleanDO::getRoomId, roomId)
                .eq(RoomCleanDO::getDeleted, false)
                .between(RoomCleanDO::getCreateTime, beginTime, endTime));
        return count != null && count > 0;
    }

}