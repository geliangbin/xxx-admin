package com.nexloko.lkl.module.hotel.dal.mysql.roomclean;

import java.util.*;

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

}