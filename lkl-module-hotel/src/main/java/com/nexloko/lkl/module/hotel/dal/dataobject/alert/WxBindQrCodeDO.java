package com.nexloko.lkl.module.hotel.dal.dataobject.alert;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 微信服务号绑定二维码 DO。
 */
@TableName("h_wx_bind_qrcode")
@KeySequence("h_wx_bind_qrcode_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WxBindQrCodeDO extends BaseDO {

    @TableId
    private Long id;
    private Long storeId;
    private Long userId;
    private String phone;
    private String sceneStr;
    private String ticket;
    private String qrUrl;
    private LocalDateTime expireTime;
    /** 0未使用 1已使用 2已过期。 */
    private Integer status;
}
