package com.nexloko.lkl.module.hotel.dal.mysql.operationlog;

import com.github.yulichang.base.MPJBaseMapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.operationlog.OperationLogDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 入住订单操作日志 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface OperationLogMapper extends BaseMapperX<OperationLogDO>, MPJBaseMapper<OperationLogDO> {

}