package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
/** 网关真实门锁每把独立配置，通卡基准ID和楼栋楼层权限位不可从时间或房号推测。 */
@Data
@TableName("h_self_iot_remote_lock_device_config")
public class SelfRemoteLockDeviceConfigDO {
    @TableId private Long lockDeviceId;
    private Long storeId;
    private Long baseId;
    private Integer buildingMask;
    private Integer floorMask;
    private Integer protocolVerified;
    private Integer sequenceVerified;
}
