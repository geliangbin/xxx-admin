package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductCategoryDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IotProductCategoryMapper extends BaseMapperX<IotProductCategoryDO> {
    default PageResult<IotProductCategoryDO> selectPage(Integer pageNo, Integer pageSize, String name, Integer status) {
        com.nexloko.lkl.framework.common.pojo.PageParam page = new com.nexloko.lkl.framework.common.pojo.PageParam();
        page.setPageNo(pageNo); page.setPageSize(pageSize);
        return selectPage(page, new LambdaQueryWrapperX<IotProductCategoryDO>()
                .likeIfPresent(IotProductCategoryDO::getName, name)
                .eqIfPresent(IotProductCategoryDO::getStatus, status)
                .eq(IotProductCategoryDO::getDeleted, false)
                .orderByAsc(IotProductCategoryDO::getSort).orderByDesc(IotProductCategoryDO::getId));
    }
    default IotProductCategoryDO selectByName(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<IotProductCategoryDO>()
                .eq(IotProductCategoryDO::getName, name.trim()).eq(IotProductCategoryDO::getDeleted, false).last("LIMIT 1"));
    }
}
