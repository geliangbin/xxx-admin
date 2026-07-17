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
        log.info("init... storageProperties = {}", storageProperties);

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
}
