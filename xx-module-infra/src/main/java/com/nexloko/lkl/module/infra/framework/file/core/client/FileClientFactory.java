package com.nexloko.lkl.module.infra.framework.file.core.client;

public interface FileClientFactory {

    /**
     * 获取指定客户端
     */
    FileClient getFileClient(String clientCode);

    /**
     * 获取主客户端
     */
    FileClient getMasterFileClient();

    /**
     * 获取主客户端编码
     */
    String getMasterClientCode();
}