package com.nexloko.lkl.module.hotel.dal.mysql.evaluate;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 酒店评价 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface EvaluateMapper extends BaseMapperX<EvaluateDO> {

    default PageResult<EvaluateDO> selectPage(EvaluatePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<EvaluateDO>()
                .eqIfPresent(EvaluateDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(EvaluateDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(EvaluateDO::getRoomId, reqVO.getRoomId())
                .eqIfPresent(EvaluateDO::getSubmitPhone, reqVO.getSubmitPhone())
                .eqIfPresent(EvaluateDO::getImage, reqVO.getImage())
                .likeIfPresent(EvaluateDO::getName, reqVO.getName())
                .likeIfPresent(EvaluateDO::getContent, reqVO.getContent())
                .eqIfPresent(EvaluateDO::getStatus, reqVO.getStatus())
                .eqIfPresent(EvaluateDO::getScore, reqVO.getScore())
                .geIfPresent(EvaluateDO::getCreateTime, reqVO.getBeginCreateTime())
                .leIfPresent(EvaluateDO::getCreateTime, reqVO.getEndCreateTime())
                .eqIfPresent(EvaluateDO::getUpdateBy, reqVO.getUpdateBy())
                .orderByDesc(EvaluateDO::getId));
    }

}