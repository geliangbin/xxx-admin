package com.nexloko.lkl.module.infra.store.config;

import lombok.Data;

/**
 * 本地文件存储配置
 *
 * @author ykl
 * @since 2023/11/9
 */
@Data
public class LocalProperties {

    /**
     * 本地文件根目录
     * 例如：/home/ruoyi/uploadPath/upload
     */
    private String basePath;

    /**
     * 对外访问域名
     * 例如：http://files.example.com:8080/profile/upload
     */
    private String domainUrl;
}