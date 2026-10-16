package com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 强制解绑独立审计表 h_gateway_emergency_unbind_log。
 * request_id 是唯一幂等键；如原表存在自增 id，其值仍由数据库自动生成，无须插入。
 * 不继承 BaseDO，因为该审计表不含 BaseDO 的通用 deleted/creator 等字段。
 */
@Data
@TableName("h_gateway_emergency_unbind_log")
public class GatewayEmergencyUnbindLogDO {
    @TableId(value = "request_id", type = IdType.INPUT)
    private String requestId;
    private Long storeId;
    private Long roomId;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private Long childDeviceId;
    private String mode;
    private String reasonType;
    private String reasonDetail;
    private String snapshotHash;
    private Integer childCount;
    private Integer topologyCount;
    private Integer roomRouteCount;
    private Integer cancelledCommandCount;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createTime;
}
