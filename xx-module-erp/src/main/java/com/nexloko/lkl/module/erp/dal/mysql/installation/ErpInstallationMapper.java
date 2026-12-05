package com.nexloko.lkl.module.erp.dal.mysql.installation;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationPageReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installation.ErpInstallationDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ERP 安装 Mapper
 *
 * @author lkl
 */
@Mapper
public interface ErpInstallationMapper extends BaseMapperX<ErpInstallationDO> {

    default PageResult<ErpInstallationDO> selectPage(ErpInstallationPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ErpInstallationDO>()
                .likeIfPresent(ErpInstallationDO::getOrderNo, reqVO.getOrderNo())
                .likeIfPresent(ErpInstallationDO::getInstallerName, reqVO.getInstallerName())
                .eqIfPresent(ErpInstallationDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ErpInstallationDO::getStoreId, reqVO.getStoreId())
                .betweenIfPresent(ErpInstallationDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(ErpInstallationDO::getId));
    }

    default java.util.List<ErpInstallationDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return selectList();
        }
        return selectList(new LambdaQueryWrapperX<ErpInstallationDO>()
                .eq(ErpInstallationDO::getStoreId, storeId));
    }

}