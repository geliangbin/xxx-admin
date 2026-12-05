package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@TableName("h_self_iot_firmware")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotFirmwareDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String firmwareName;
    private Integer deviceType;
    private String productName;
    private String hardwareVersion;
    private String protocolVersion;
    private String firmwareVersion;
    private String fileUrl;
    private Long fileSize;
    private String fileMd5;
    private String upgradeMode;
    private Integer status;
    private String remark;
    private Boolean deleted;
}
