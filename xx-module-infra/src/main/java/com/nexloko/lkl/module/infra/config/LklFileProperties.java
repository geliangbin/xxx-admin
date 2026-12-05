package com.nexloko.lkl.module.infra.config;

import com.nexloko.lkl.module.infra.framework.file.core.client.local.LocalFileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.client.s3.S3FileClientConfig;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Validated
@Component
@ConfigurationProperties(prefix = "lkl.file")
public class LklFileProperties {

    /**
     * 当前默认主客户端
     * 例如：dev-local / test-minio / prod-oss
     */
    @NotBlank(message = "lkl.file.master-client 不能为空")
    private String masterClient;

    /**
     * 所有文件客户端定义
     * key = clientCode
     */
    @Valid
    private Map<String, ClientDefinition> clients = new LinkedHashMap<>();

    @Data
    public static class ClientDefinition {

        /**
         * 存储类型：local/s3
         */
        @NotBlank(message = "storage 不能为空")
        private String storage;

        @Valid
        private LocalFileClientConfig local;

        @Valid
        private S3FileClientConfig s3;
    }
}