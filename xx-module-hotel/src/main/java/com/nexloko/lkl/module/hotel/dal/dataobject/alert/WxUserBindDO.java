package com.nexloko.lkl.module.hotel.dal.dataobject.alert;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 微信服务号用户绑定 DO。
 */
@TableName("h_wx_user_bind")
@KeySequence("h_wx_user_bind_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WxUserBindDO extends BaseDO {

    @TableId
    private Long id;
    private String openid;
    private String unionid;
    private Long userId;
    private Long storeId;
    private String phone;
    private String nickname;
    /** 0未关注 1已关注。 */
    private Integer subscribeStatus;
    /** 0未绑定 1已绑定。 */
    private Integer bindStatus;
    private String bindScene;
    private LocalDateTime bindTime;
    /** Last deliberate bind operation (not silent authorization sync). */
    private LocalDateTime lastOperationTime;
    private LocalDateTime unsubscribeTime;
}
