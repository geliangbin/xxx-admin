package com.nexloko.lkl.module.hotel.dal.mysql.message;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.message.vo.*;

/**
 * 消息列 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface MessageMapper extends BaseMapperX<MessageDO> {

    default PageResult<MessageDO> selectPage(MessagePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<MessageDO>()
                .eqIfPresent(MessageDO::getRequestId, reqVO.getRequestId())
                .eqIfPresent(MessageDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(MessageDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(MessageDO::getPhone, reqVO.getPhone())
                .eqIfPresent(MessageDO::getTitle, reqVO.getTitle())
                .eqIfPresent(MessageDO::getContent, reqVO.getContent())
                .betweenIfPresent(MessageDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(MessageDO::getType, reqVO.getType())
                .eqIfPresent(MessageDO::getStatus, reqVO.getStatus())
                .eqIfPresent(MessageDO::getTargetRole, reqVO.getTargetRole())
                .orderByDesc(MessageDO::getId));
    }

}