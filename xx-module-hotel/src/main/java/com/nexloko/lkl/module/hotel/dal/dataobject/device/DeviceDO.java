package com.nexloko.lkl.module.hotel.dal.dataobject.device;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@TableName("h_device")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class DeviceDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String deviceMac;

    private String deviceSn;

    private String deviceName;

    private String productName;

    /** 匹配到的设备型号ID，对应 h_device_model.id */
    private Long modelId;

    private Integer deviceType;

    private Integer deviceSource;

    private String protocolVersion;

    private String hardwareVersion;

    private String firmwareVersion;

    private String hardwareConfig;

    private String functionDesc;

    private Integer activationStatus;

    private String lockStatus;

    private Integer power;

    private String readCardRegion;

    private String lastBroadcast;

    private LocalDateTime lastBroadcastTime;

    private Long latestLockTestRecordId;

    private Long latestFactoryTestRecordId;

    private Integer testStatus;

    private Integer bindStatus;

    private Integer onlineStatus;

    private Integer status;

    private String testerPhone;

    private String installerPhone;

    private String remark;

    private Boolean deleted;
}