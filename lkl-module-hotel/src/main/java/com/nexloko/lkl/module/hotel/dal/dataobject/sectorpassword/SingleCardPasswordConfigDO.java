package com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword;

import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/** Each row is a saved target for one card. Physical authentication is recorded separately. */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("h_single_card_password_config")
public class SingleCardPasswordConfigDO extends BaseDO {
    private Long id;
    private Long storeId;
    private String cardNumber;
    private Long operatorId;
    private String operatorName;
    @ToString.Exclude private String oldPassword;
    @ToString.Exclude private String newPassword;
}
