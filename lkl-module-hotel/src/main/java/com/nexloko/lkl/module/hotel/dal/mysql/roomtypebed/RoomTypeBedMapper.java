package com.nexloko.lkl.module.hotel.dal.mysql.roomtypebed;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtypebed.RoomTypeBedDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo.*;

/**
 * 房间类型-床位类型关联 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface RoomTypeBedMapper extends BaseMapperX<RoomTypeBedDO> {

    default PageResult<RoomTypeBedDO> selectPage(RoomTypeBedPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<RoomTypeBedDO>()
                .eqIfPresent(RoomTypeBedDO::getRoomTypeId, reqVO.getRoomTypeId())
                .eqIfPresent(RoomTypeBedDO::getBedTypeId, reqVO.getBedTypeId())
                .eqIfPresent(RoomTypeBedDO::getQuantity, reqVO.getQuantity())
                .eqIfPresent(RoomTypeBedDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(RoomTypeBedDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(RoomTypeBedDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(RoomTypeBedDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(RoomTypeBedDO::getRemark, reqVO.getRemark())
                .orderByDesc(RoomTypeBedDO::getId));
    }

    /**
     * 根据 房型ID + 床位类型ID 查询唯一关联
     */
    default RoomTypeBedDO selectByRoomTypeIdAndBedTypeId(Long roomTypeId, Long bedTypeId) {
        return selectOne(new LambdaQueryWrapperX<RoomTypeBedDO>()
                .eq(RoomTypeBedDO::getRoomTypeId, roomTypeId)
                .eq(RoomTypeBedDO::getBedTypeId, bedTypeId)
                .last("LIMIT 1"));
    }

    /**
     * 统计某个床位类型被关联使用的次数
     */
    default Long selectCountByBedTypeId(Long bedTypeId) {
        return selectCount(new LambdaQueryWrapperX<RoomTypeBedDO>()
                .eq(RoomTypeBedDO::getBedTypeId, bedTypeId));
    }

}