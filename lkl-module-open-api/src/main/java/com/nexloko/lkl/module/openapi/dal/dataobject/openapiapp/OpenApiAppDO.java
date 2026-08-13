package com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

@TableName("open_api_app")
@KeySequence("open_api_app_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpenApiAppDO extends BaseDO {

    @TableId
    private Long id;

    private Long storeId;

    private String appName;

    private String appId;

    private String appSecret;

    private Integer status;

    private String apiScope;

    private String ipWhitelist;

    private Integer rateLimit;

    private LocalDateTime expireTime;

    private String remark;

}