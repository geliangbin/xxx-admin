package com.nexloko.lkl.module.hotel.dal.mysql.billcompany;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.billcompany.BillCompanyDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 发票抬头 Mapper
 *
 * 用途：
 * 1. 给 BillCompanyDO 注册 MyBatis-Plus Mapper
 * 2. 让 MyBatis-Plus-Join 能识别 BillCompanyDO 的表字段信息
 * 3. 解决：
 *    mapper not find by class <BillCompanyDO>
 */
@Mapper
public interface BillCompanyMapper extends BaseMapperX<BillCompanyDO> {
}