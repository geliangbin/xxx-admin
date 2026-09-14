package com.nexloko.lkl.module.erp.dal.mysql.sign;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.sign.ErpSignDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 签收 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpSignMapper extends BaseMapperX<ErpSignDO> {

    default PageResult<ErpSignDO> selectPage(ErpSignPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpSignDO>()
                .likeIfPresent(ErpSignDO::getOrderNo, reqVO.getOrderNo())
                .eqIfPresent(ErpSignDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(ErpSignDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpSignDO::getId));
    }

}