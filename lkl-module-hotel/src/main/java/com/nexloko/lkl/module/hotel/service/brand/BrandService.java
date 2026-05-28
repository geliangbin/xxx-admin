package com.nexloko.lkl.module.hotel.service.brand;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 品牌 Service 接口
 *
 * @author 耐克斯
 */
public interface BrandService {

    /**
     * 创建品牌
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Integer createBrand(@Valid BrandSaveReqVO createReqVO);

    /**
     * 更新品牌
     *
     * @param updateReqVO 更新信息
     */
    void updateBrand(@Valid BrandSaveReqVO updateReqVO);

    /**
     * 删除品牌
     *
     * @param id 编号
     */
    void deleteBrand(Integer id);

    /**
    * 批量删除品牌
    *
    * @param ids 编号
    */
    void deleteBrandListByIds(List<Integer> ids);

    /**
     * 获得品牌
     *
     * @param id 编号
     * @return 品牌
     */
    BrandDO getBrand(Integer id);

    /**
     * 获得品牌分页
     *
     * @param pageReqVO 分页查询
     * @return 品牌分页
     */
    PageResult<BrandDO> getBrandPage(BrandPageReqVO pageReqVO);


    /**
     * 获得品牌列表
     * @return
     */
    List<BrandDO> getBrandList();
}