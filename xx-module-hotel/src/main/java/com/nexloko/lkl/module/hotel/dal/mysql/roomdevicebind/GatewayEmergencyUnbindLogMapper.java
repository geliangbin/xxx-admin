package com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.GatewayEmergencyUnbindLogDO;
import org.apache.ibatis.annotations.Mapper;

/** MyBatis-Plus 统一负责强制解绑审计的幂等查询与新增。 */
@Mapper
public interface GatewayEmergencyUnbindLogMapper extends BaseMapperX<GatewayEmergencyUnbindLogDO> {
}
