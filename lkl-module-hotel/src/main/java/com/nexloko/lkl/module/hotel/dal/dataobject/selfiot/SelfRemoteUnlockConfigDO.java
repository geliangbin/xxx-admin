package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
/** 每店唯一店标识及协议验收开关；不存放网关MQTT凭证。 */
@Data
@TableName("h_self_iot_remote_unlock_config")
public class SelfRemoteUnlockConfigDO {
    @TableId private Long storeId;
    private String storeMarkerHex;
    private Integer enabled;
    private Integer protocolVerified;
    private Integer maxExpirySeconds;
}
