package com.nexloko.lkl.module.openapi.dal.mongo.dataobject;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Document(collection = "open_api_log")
public class OpenApiLogDO {

    @Id
    private String id;

    private Long storeId;

    private String appId;

    private String appName;

    private String interfacePath;

    private String requestMethod;

    private String requestParams;

    private String responseResult;

    private Integer resultCode;

    private String resultMessage;

    private String clientIp;

    private Integer executeTime;

    private LocalDateTime createTime;

}