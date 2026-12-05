package com.nexloko.lkl.module.erp.dal.mysql.installer;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installer.ErpInstallerDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 安装师傅 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpInstallerMapper extends BaseMapperX<ErpInstallerDO> {

    default PageResult<ErpInstallerDO> selectPage(ErpInstallerPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpInstallerDO>()
                .likeIfPresent(ErpInstallerDO::getName, reqVO.getName())
                .likeIfPresent(ErpInstallerDO::getPhone, reqVO.getPhone())
                .eqIfPresent(ErpInstallerDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpInstallerDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpInstallerDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpInstallerDO::getId));
    }

    default java.util.List<ErpInstallerDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpInstallerDO>()
                .eq(ErpInstallerDO::getStoreId, storeId));
    }

}