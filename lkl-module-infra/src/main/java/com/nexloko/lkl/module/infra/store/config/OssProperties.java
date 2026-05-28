package com.nexloko.lkl.module.infra.store.config;

import lombok.Data;


@Data
public class OssProperties {

    private String endpoint;
    private String domainUrl;

    private String key;
    private String secret;

    private String bucketName;

    private String region;

}
