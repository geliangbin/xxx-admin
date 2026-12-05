package com.nexloko.lkl.module.infra.framework.file.core.client;

import cn.hutool.core.util.ReflectUtil;
import com.nexloko.lkl.framework.common.util.validation.ValidationUtils;
import com.nexloko.lkl.module.infra.config.LklFileProperties;
import com.nexloko.lkl.module.infra.framework.file.core.client.local.LocalFileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.client.s3.S3FileClientConfig;
import com.nexloko.lkl.module.infra.framework.file.core.enums.FileStorageEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

import javax.validation.Validator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Slf4j
@RequiredArgsConstructor
public class FileClientFactoryImpl implements FileClientFactory, InitializingBean {

    private final LklFileProperties fileProperties;
    private final Validator validator;

    /**
     * key = clientCode
     */
    private final ConcurrentMap<String, AbstractFileClient<?>> clients = new ConcurrentHashMap<>();

    @Override
    public void afterPropertiesSet() {
        Assert.notEmpty(fileProperties.getClients(), "文件客户端配置不能为空");

        for (Map.Entry<String, LklFileProperties.ClientDefinition> entry : fileProperties.getClients().entrySet()) {
            String clientCode = entry.getKey();
            LklFileProperties.ClientDefinition definition = entry.getValue();
            AbstractFileClient<?> client = createFileClient(clientCode, definition);
            client.init();
            clients.put(clientCode, client);
            log.info("[afterPropertiesSet][文件客户端初始化完成][clientCode={}][storage={}]", clientCode, definition.getStorage());
        }

        Assert.notNull(clients.get(fileProperties.getMasterClient()),
                "master-client 未配置或不存在: " + fileProperties.getMasterClient());
    }

    @Override
    public FileClient getFileClient(String clientCode) {
        FileClient client = clients.get(clientCode);
        Assert.notNull(client, "找不到文件客户端: " + clientCode);
        return client;
    }

    @Override
    public FileClient getMasterFileClient() {
        return getFileClient(fileProperties.getMasterClient());
    }

    @Override
    public String getMasterClientCode() {
        return fileProperties.getMasterClient();
    }

    @SuppressWarnings("unchecked")
    private AbstractFileClient<?> createFileClient(String clientCode, LklFileProperties.ClientDefinition definition) {
        FileStorageEnum storageEnum = FileStorageEnum.getByStorage(definition.getStorage());
        Assert.notNull(storageEnum, "不支持的文件存储类型: " + definition.getStorage());

        FileClientConfig config = resolveClientConfig(clientCode, storageEnum, definition);
        return (AbstractFileClient<?>) ReflectUtil.newInstance(storageEnum.getClientClass(), clientCode, config);
    }

    private FileClientConfig resolveClientConfig(String clientCode,
                                                 FileStorageEnum storageEnum,
                                                 LklFileProperties.ClientDefinition definition) {
        FileClientConfig config;
        switch (storageEnum) {

            case LOCAL:
                config = requireConfig(clientCode, "local", definition.getLocal(), LocalFileClientConfig.class);
                break;
            case S3:
                config = requireConfig(clientCode, "s3", definition.getS3(), S3FileClientConfig.class);
                break;
            default:
                throw new IllegalArgumentException("不支持的文件存储类型: " + storageEnum.getStorage());
        }

        ValidationUtils.validate(validator, config);
        return config;
    }

    private <T extends FileClientConfig> T requireConfig(String clientCode,
                                                         String storage,
                                                         T config,
                                                         Class<T> clazz) {
        Assert.notNull(config,
                String.format("client[%s] 的 storage=%s，但对应配置节点为空，应配置 %s", clientCode, storage, clazz.getSimpleName()));
        return config;
    }
}