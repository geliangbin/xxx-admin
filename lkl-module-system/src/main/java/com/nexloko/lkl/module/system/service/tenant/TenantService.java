package com.nexloko.lkl.module.system.service.tenant;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.system.controller.admin.tenant.vo.tenant.TenantPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.tenant.vo.tenant.TenantSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.tenant.TenantDO;
import com.nexloko.lkl.module.system.service.tenant.handler.TenantInfoHandler;
import com.nexloko.lkl.module.system.service.tenant.handler.TenantMenuHandler;

import javax.validation.Valid;
import java.util.List;
import java.util.Set;

/**
 * 物业 Service 接口
 *
 * @author jack
 */
public interface TenantService {

    /**
     * 创建物业
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createTenant(@Valid TenantSaveReqVO createReqVO);

    /**
     * 更新物业
     *
     * @param updateReqVO 更新信息
     */
    void updateTenant(@Valid TenantSaveReqVO updateReqVO);

    /**
     * 更新物业的角色菜单
     *
     * @param tenantId 物业编号
     * @param menuIds  菜单编号数组
     */
    void updateTenantRoleMenu(Long tenantId, Set<Long> menuIds);

    /**
     * 删除物业
     *
     * @param id 编号
     */
    void deleteTenant(Long id);

    /**
     * 批量删除物业
     *
     * @param ids 编号数组
     */
    void deleteTenantList(List<Long> ids);

    /**
     * 获得物业
     *
     * @param id 编号
     * @return 物业
     */
    TenantDO getTenant(Long id);

    /**
     * 获得物业分页
     *
     * @param pageReqVO 分页查询
     * @return 物业分页
     */
    PageResult<TenantDO> getTenantPage(TenantPageReqVO pageReqVO);

    /**
     * 获得名字对应的物业
     *
     * @param name 物业名
     * @return 物业
     */
    TenantDO getTenantByName(String name);


    /**
     * 获得手机号对应的物业
     *
     * @param mobile 手机号
     * @return 物业
     */
    TenantDO getTenantByMobile(String mobile);

    /**
     * 获得域名对应的物业
     *
     * @param website 域名
     * @return 物业
     */
    TenantDO getTenantByWebsite(String website);

    /**
     * 获得使用指定套餐的物业数量
     *
     * @param packageId 物业套餐编号
     * @return 物业数量
     */
    Long getTenantCountByPackageId(Long packageId);

    /**
     * 获得使用指定套餐的物业数组
     *
     * @param packageId 物业套餐编号
     * @return 物业数组
     */
    List<TenantDO> getTenantListByPackageId(Long packageId);

    /**
     * 获得指定状态的物业列表
     *
     * @param status 状态
     * @return 物业列表
     */
    List<TenantDO> getTenantListByStatus(Integer status);

    /**
     * 进行物业的信息处理逻辑
     * 其中，物业编号从 {@link TenantContextHolder} 上下文中获取
     *
     * @param handler 处理器
     */
    void handleTenantInfo(TenantInfoHandler handler);

    /**
     * 进行物业的菜单处理逻辑
     * 其中，物业编号从 {@link TenantContextHolder} 上下文中获取
     *
     * @param handler 处理器
     */
    void handleTenantMenu(TenantMenuHandler handler);

    /**
     * 获得所有物业
     *
     * @return 物业编号数组
     */
    List<Long> getTenantIdList();

    /**
     * 校验物业是否合法
     *
     * @param id 物业编号
     */
    void validTenant(Long id);

}
