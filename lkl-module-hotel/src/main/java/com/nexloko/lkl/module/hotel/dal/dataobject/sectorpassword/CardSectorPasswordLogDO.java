package com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Configuration changes and physical KeyA changes have distinct audit states. Old/new values are stored only in the dedicated audit table as requested; never in application logs. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("h_card_sector_password_log")
public class CardSectorPasswordLogDO extends BaseDO {
    private Long id;
    private Long storeId;
    private Long writeCardId;
    private String deviceMac;
    private String source;
    private Integer sector;
    private String cardNumber;
    private String operationId;
    private String commandId;
    private String evidenceMode;
    private String status;
    private Long operatorId;
    private String operatorName;
    @lombok.ToString.Exclude
    private String oldPassword;
    @lombok.ToString.Exclude
    private String newPassword;
    private String message;
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String responseDigest;
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String targetDigest;
}
