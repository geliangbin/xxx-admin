package com.nexloko.lkl.module.system.service.tenant;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.system.controller.admin.tenant.vo.packages.TenantPackagePageReqVO;
import com.nexloko.lkl.module.system.controller.admin.tenant.vo.packages.TenantPackageSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.tenant.TenantPackageDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 物业套餐 Service 接口
 *
 * @author jack
 */
public interface TenantPackageService {

    /**
     * 创建物业套餐
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createTenantPackage(@Valid TenantPackageSaveReqVO createReqVO);

    /**
     * 更新物业套餐
     *
     * @param updateReqVO 更新信息
     */
    void updateTenantPackage(@Valid TenantPackageSaveReqVO updateReqVO);

    /**
     * 删除物业套餐
     *
     * @param id 编号
     */
    void deleteTenantPackage(Long id);

    /**
     * 批量删除物业套餐
     *
     * @param ids 编号数组
     */
    void deleteTenantPackageList(List<Long> ids);

    /**
     * 获得物业套餐
     *
     * @param id 编号
     * @return 物业套餐
     */
    TenantPackageDO getTenantPackage(Long id);

    /**
     * 获得物业套餐分页
     *
     * @param pageReqVO 分页查询
     * @return 物业套餐分页
     */
    PageResult<TenantPackageDO> getTenantPackagePage(TenantPackagePageReqVO pageReqVO);

    /**
     * 校验物业套餐
     *
     * @param id 编号
     * @return 物业套餐
     */
    TenantPackageDO validTenantPackage(Long id);

    /**
     * 获得指定状态的物业套餐列表
     *
     * @param status 状态
     * @return 物业套餐
     */
    List<TenantPackageDO> getTenantPackageListByStatus(Integer status);

}
