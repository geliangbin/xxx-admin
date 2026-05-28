package com.nexloko.lkl.module.hotel.service.bedtype;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.bedtype.BedTypeDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 床位类型 Service 接口
 *
 * @author 耐克斯
 */
public interface BedTypeService {

    /**
     * 创建床位类型
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createBedType(@Valid BedTypeSaveReqVO createReqVO);

    /**
     * 更新床位类型
     *
     * @param updateReqVO 更新信息
     */
    void updateBedType(@Valid BedTypeSaveReqVO updateReqVO);

    /**
     * 删除床位类型
     *
     * @param id 编号
     */
    void deleteBedType(Long id);

    /**
    * 批量删除床位类型
    *
    * @param ids 编号
    */
    void deleteBedTypeListByIds(List<Long> ids);

    /**
     * 获得床位类型
     *
     * @param id 编号
     * @return 床位类型
     */
    BedTypeDO getBedType(Long id);

    /**
     * 获得床位类型分页
     *
     * @param pageReqVO 分页查询
     * @return 床位类型分页
     */
    PageResult<BedTypeDO> getBedTypePage(BedTypePageReqVO pageReqVO);

}