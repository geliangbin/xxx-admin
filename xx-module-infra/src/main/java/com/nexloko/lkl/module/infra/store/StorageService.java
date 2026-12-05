package com.nexloko.lkl.module.infra.store;

import com.nexloko.lkl.framework.common.exception.ServerException;
import com.nexloko.lkl.module.infra.store.config.StorageConstant;
import com.nexloko.lkl.module.infra.store.config.StorageProperties;
import com.nexloko.lkl.module.infra.store.local.LocalService;
import com.nexloko.lkl.module.infra.store.minio.MinioService;
import com.nexloko.lkl.module.infra.store.oss.OssService;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import com.nexloko.lkl.module.infra.store.util.FileUploadUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

/**
 * 统一文件存储服务
 */
@Service
@Slf4j
public class StorageService {

    @Resource
    private StorageProperties storageProperties;

    @Resource
    private MinioService minioService;

    @Resource
    private OssService ossService;

    @Resource
    private LocalService localService;

    @PostConstruct
    public void init() {
        // StorageProperties includes MinIO credentials; never print the whole object.
        log.info("初始化文件存储 provider={}", storageProperties.getProvider());

        String provider = storageProperties.getProvider();
        if (StringUtils.isBlank(provider)) {
            throw new ServerException(-1, "storage.provider 未配置");
        }

        if (StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            minioService.init();
        } else if (StorageConstant.PROVIDER_OSS.equalsIgnoreCase(provider)) {
            ossService.init();
        } else if (StorageConstant.PROVIDER_LOCAL.equalsIgnoreCase(provider)) {
            localService.init();
        } else {
            throw new ServerException(-1, "未知云存储提供商: " + provider);
        }
    }

    /**
     * 默认上传
     */
    public UploadRetVo uploadFile(MultipartFile file, String fileName) {
        return uploadFile(file, fileName, "public");
    }

    /**
     * 指定业务目录上传
     */
    public UploadRetVo uploadFile(MultipartFile file, String fileName, String bizDir) {
        FileUploadUtils.validateFile(file);

        String provider = storageProperties.getProvider();
        if (StringUtils.isBlank(provider)) {
            throw new ServerException(-1, "storage.provider 未配置");
        }

        if (StringUtils.isBlank(bizDir)) {
            bizDir = "public";
        }

        if (StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            return minioService.uploadFile(file, fileName);
        } else if (StorageConstant.PROVIDER_OSS.equalsIgnoreCase(provider)) {
            return ossService.uploadFile(file, fileName);
        } else if (StorageConstant.PROVIDER_LOCAL.equalsIgnoreCase(provider)) {
            return localService.uploadFile(file, fileName, bizDir);
        }

        throw new ServerException(-1, "未知云存储提供商: " + provider);
    }

    /**
     * 覆盖旧文件对象，保持原下载地址不变。
     *
     * @param file         新文件内容
     * @param targetFileId 旧文件对象 ID，可为空；为空时会尝试从 targetUrl 解析
     * @param targetUrl    旧下载地址，可为空；为空时用 targetFileId 重新构建地址
     */
    public UploadRetVo replaceFile(MultipartFile file, String targetFileId, String targetUrl) {
        FileUploadUtils.validateFile(file);

        String provider = storageProperties.getProvider();
        if (StringUtils.isBlank(provider)) {
            throw new ServerException(-1, "storage.provider 未配置");
        }

        if (StringUtils.isBlank(targetFileId) && StringUtils.isBlank(targetUrl)) {
            throw new ServerException(-1, "替换文件失败：旧文件地址或 fileId 不能为空");
        }

        if (StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            return minioService.replaceFile(file, targetFileId, targetUrl);
        } else if (StorageConstant.PROVIDER_OSS.equalsIgnoreCase(provider)) {
            return ossService.replaceFile(file, targetFileId, targetUrl);
        } else if (StorageConstant.PROVIDER_LOCAL.equalsIgnoreCase(provider)) {
            return localService.replaceFile(file, targetFileId, targetUrl);
        }

        throw new ServerException(-1, "未知云存储提供商: " + provider);
    }

    /** 固定网关 OTA 固件上传，仅 MinIO 支持该稳定对象语义。 */
    public UploadRetVo uploadFixedGatewayFirmware(MultipartFile file, String slot) {
        FileUploadUtils.validateFile(file);
        String provider = storageProperties.getProvider();
        if (!StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            throw new ServerException(500, "固定网关固件当前只支持 MinIO 存储");
        }
        return minioService.uploadFixedGatewayFirmware(file, slot);
    }

    public String getFixedGatewayFirmwareUrl(String slot) {
        String provider = storageProperties.getProvider();
        if (!StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            throw new ServerException(500, "固定网关固件当前只支持 MinIO 存储");
        }
        return minioService.getFixedGatewayFirmwareUrl(slot);
    }

    public String getFixedGatewayFirmwareFileName(String slot) {
        String provider = storageProperties.getProvider();
        if (!StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            throw new ServerException(500, "固定网关固件当前只支持 MinIO 存储");
        }
        return minioService.getFixedGatewayFirmwareFileName(slot);
    }

    public void assertFixedGatewayFirmwareExists(String slot) {
        if (!StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(storageProperties.getProvider())) {
            throw new ServerException(500, "固定网关固件当前只支持 MinIO 存储");
        }
        minioService.assertFixedGatewayFirmwareExists(slot);
    }

    /**
     * 删除文件
     */
    public boolean deleteFile(String fileId) {
        String provider = storageProperties.getProvider();

        if (StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider)) {
            return minioService.deleteFile(fileId);
        } else if (StorageConstant.PROVIDER_OSS.equalsIgnoreCase(provider)) {
            return ossService.deleteFile(fileId);
        } else if (StorageConstant.PROVIDER_LOCAL.equalsIgnoreCase(provider)) {
            return localService.deleteFile(fileId);
        }

        throw new ServerException(-1, "未知云存储提供商: " + provider);
    }

    /**
     * 校验下载代理来源，仅允许代理到配置的存储域名，避免 SSRF。
     */
    public void assertDownloadAllowed(String url) {
        String provider = storageProperties.getProvider();
        Set<String> allowedHosts = new HashSet<>();
        if (StorageConstant.PROVIDER_MINIO.equalsIgnoreCase(provider) && storageProperties.getMinio() != null) {
            addHost(allowedHosts, storageProperties.getMinio().getEndpoint());
            addHost(allowedHosts, storageProperties.getMinio().getPublicEndpoint());
            addHost(allowedHosts, storageProperties.getMinio().getFirmwarePublicEndpoint());
        } else if (StorageConstant.PROVIDER_OSS.equalsIgnoreCase(provider) && storageProperties.getOss() != null) {
            addHost(allowedHosts, storageProperties.getOss().getEndpoint());
            addHost(allowedHosts, storageProperties.getOss().getDomainUrl());
        } else if (StorageConstant.PROVIDER_LOCAL.equalsIgnoreCase(provider) && storageProperties.getLocal() != null) {
            addHost(allowedHosts, storageProperties.getLocal().getDomainUrl());
        }
        String host = extractHost(url);
        if (host == null || !allowedHosts.contains(host)) {
            throw new ServerException(500, "不允许下载该来源的文件: " + host);
        }
    }

    private void addHost(Set<String> set, String endpoint) {
        if (StringUtils.isBlank(endpoint)) {
            return;
        }
        String host = extractHost(endpoint);
        if (host != null) {
            set.add(host);
        }
    }

    private String extractHost(String endpoint) {
        try {
            return new URL(endpoint).getHost();
        } catch (Exception e) {
            return null;
        }
    }
}
