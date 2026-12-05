package com.nexloko.lkl.module.hotel.dal.dataobject.selfiot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

@TableName("h_self_iot_ota_task")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class SelfIotOtaTaskDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String taskNo;
    private Long firmwareId;
    private Long deviceId;
    private String deviceMac;
    private Long storeId;
    private Long roomId;
    private Long bindId;
    private String upgradeMode;
    private Integer status;
    private Integer progress;
    private String oldVersion;
    private String targetVersion;
    private String commandNo;
    private String resultMsg;
    private LocalDateTime startTime;
    private LocalDateTime finishTime;
    private Boolean deleted;
}
