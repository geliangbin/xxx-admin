package com.nexloko.lkl.module.hotel.dal.dataobject.userstore;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户门店授权 DO
 *
 * 表：system_user_store
 *
 * 一个用户可以授权多个门店。
 * 登录之后，顶部 StoreVisit 门店下拉只显示该用户被授权的门店。
 */
@TableName("system_user_store")
@KeySequence("system_user_store_seq")
@Data
@EqualsAndHashCode(callSuper = true)
public class UserStoreDO extends BaseDO {

    /**
     * 主键 ID
     */
    @TableId
    private Long id;

    /**
     * 租户 ID
     *
     * 多租户场景下必须保存 tenant_id。
     * 当前租户下，只能给当前租户的用户授权当前租户的门店。
     */
    private Long tenantId;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 门店 ID
     */
    private Long storeId;

}