package com.nexloko.lkl.module.infra.store.local;

import com.nexloko.lkl.framework.common.exception.ServerException;
import com.nexloko.lkl.module.infra.store.config.StorageConstant;
import com.nexloko.lkl.module.infra.store.config.StorageProperties;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.File;
import java.net.URLDecoder;
import java.util.UUID;

/**
 * 本地文件存储服务
 */
@Service
@Slf4j
public class LocalService {

    private static final String PATH_SEPARATOR_CHAR = "/";

    @Resource
    private StorageProperties storageProperties;

    /**
     * 初始化
     */
    public void init() {
        log.info("初始化本地文件存储服务...");
        String basePath = storageProperties.getLocal().getBasePath();
        if (StringUtils.isBlank(basePath)) {
            throw new ServerException(-1, "本地存储 basePath 未配置");
        }

        File baseDir = new File(basePath);
        if (!baseDir.exists()) {
            boolean result = baseDir.mkdirs();
            if (!result) {
                throw new ServerException(-1, "本地存储根目录创建失败: " + basePath);
            }
        }
        log.info("本地文件存储根目录: {}", baseDir.getAbsolutePath());
    }


    public UploadRetVo uploadFile(MultipartFile file, String fileName, String bizDir) {
        try {
            if (file == null || file.isEmpty()) {
                throw new ServerException(-1, "上传文件不能为空");
            }

            String basePath = storageProperties.getLocal().getBasePath();
            String domainUrl = storageProperties.getLocal().getDomainUrl();
            String envName = storageProperties.getEnvName();

            if (StringUtils.isBlank(basePath)) {
                throw new ServerException(-1, "本地存储 basePath 未配置");
            }
            if (StringUtils.isBlank(domainUrl)) {
                throw new ServerException(-1, "本地存储 domainUrl 未配置");
            }
            if (StringUtils.isBlank(bizDir)) {
                bizDir = "public";
            }

            // 文件名为空时自动生成
            if (StringUtils.isBlank(fileName)) {
                String originalFilename = file.getOriginalFilename();
                String suffix = "";
                if (originalFilename != null && originalFilename.contains(".")) {
                    suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
                }
                fileName = UUID.randomUUID().toString().replace("-", "") + suffix;
            } else {
                // 只保留文件名，防止传入路径
                fileName = fileName.replace("\\", "/");
                fileName = fileName.substring(fileName.lastIndexOf("/") + 1);
                fileName = fileName.replace("..", "");
            }

            String datePath = new java.text.SimpleDateFormat("yyyy/MM/dd").format(new java.util.Date());

            // 这里 fileId 只能是“相对路径”，绝不能包含 basePath
            String fileId;
            if (StringUtils.isBlank(envName) || "local".equalsIgnoreCase(envName)) {
                fileId = bizDir + "/" + datePath + "/" + fileName;
            } else {
                fileId = bizDir + "/" + envName + "/" + datePath + "/" + fileName;
            }
            fileId = fileId.replace("\\", "/");

            transferToFile(file, fileId);

            String finalDomainUrl = removeEndSlash(domainUrl);
            String url = finalDomainUrl + "/" + fileId;

            return UploadRetVo.builder()
                    .url(url)
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_LOCAL)
                    .build();

        } catch (Exception e) {
            throw new ServerException(-1, "本地文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 覆盖旧本地文件，保持原下载地址不变。
     */
    public UploadRetVo replaceFile(MultipartFile file, String targetFileId, String targetUrl) {
        try {
            if (file == null || file.isEmpty()) {
                throw new ServerException(-1, "上传文件不能为空");
            }

            String fileId = StringUtils.defaultIfBlank(targetFileId, extractFileIdFromUrl(targetUrl));
            if (StringUtils.isBlank(fileId)) {
                throw new ServerException(-1, "无法从旧下载地址解析本地文件 fileId");
            }
            fileId = normalizeFileId(fileId);

            transferToFile(file, fileId);

            String stableUrl = StringUtils.defaultIfBlank(removeQuery(targetUrl), removeEndSlash(storageProperties.getLocal().getDomainUrl()) + "/" + fileId);
            return UploadRetVo.builder()
                    .url(stableUrl)
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_LOCAL)
                    .build();
        } catch (Exception e) {
            throw new ServerException(-1, "本地文件替换失败: " + e.getMessage());
        }
    }

    private void transferToFile(MultipartFile file, String fileId) throws Exception {
        String basePath = storageProperties.getLocal().getBasePath();
        if (StringUtils.isBlank(basePath)) {
            throw new ServerException(-1, "本地存储 basePath 未配置");
        }

        fileId = normalizeFileId(fileId);

        String fullPath = basePath;
        if (!basePath.endsWith("/") && !basePath.endsWith("\\")) {
            fullPath += File.separator;
        }
        fullPath += fileId.replace("/", File.separator);

        File destFile = new File(fullPath);
        File parentFile = destFile.getParentFile();
        if (parentFile != null && !parentFile.exists()) {
            boolean result = parentFile.mkdirs();
            if (!result) {
                throw new ServerException(-1, "创建本地目录失败: " + parentFile.getAbsolutePath());
            }
        }

        file.transferTo(destFile);
    }

    /**
     * 删除文件
     */
    public boolean deleteFile(String fileId) {
        try {
            if (StringUtils.isBlank(fileId)) {
                return false;
            }

            String basePath = storageProperties.getLocal().getBasePath();
            if (StringUtils.isBlank(basePath)) {
                throw new ServerException(-1, "本地存储 basePath 未配置");
            }

            String fullPath = basePath;
            if (!basePath.endsWith("/") && !basePath.endsWith("\\")) {
                fullPath += File.separator;
            }
            fullPath += fileId.replace("/", File.separator);

            File file = new File(fullPath);
            if (!file.exists()) {
                log.warn("本地文件不存在, fileId={}, fullPath={}", fileId, fullPath);
                return false;
            }

            boolean result = file.delete();
            log.info("删除本地文件结果={}, fileId={}", result, fileId);
            return result;
        } catch (Exception e) {
            log.error("删除本地文件失败", e);
            throw new ServerException(-1, "删除本地文件失败: " + e.getMessage());
        }
    }

    private String extractFileIdFromUrl(String url) {
        String cleanUrl = removeQuery(url);
        if (StringUtils.isBlank(cleanUrl)) {
            return null;
        }
        cleanUrl = decode(cleanUrl).replace("\\", PATH_SEPARATOR_CHAR);

        String domainUrl = removeEndSlash(storageProperties.getLocal().getDomainUrl());
        if (StringUtils.isNotBlank(domainUrl) && cleanUrl.startsWith(domainUrl + PATH_SEPARATOR_CHAR)) {
            return cleanUrl.substring((domainUrl + PATH_SEPARATOR_CHAR).length());
        }

        int publicIndex = cleanUrl.indexOf(PATH_SEPARATOR_CHAR + "public" + PATH_SEPARATOR_CHAR);
        if (publicIndex >= 0) {
            return cleanUrl.substring(publicIndex + 1);
        }

        if (cleanUrl.startsWith("public" + PATH_SEPARATOR_CHAR)) {
            return cleanUrl;
        }

        return null;
    }

    private String normalizeFileId(String fileId) {
        String value = decode(fileId).replace("\\", PATH_SEPARATOR_CHAR);
        while (value.startsWith(PATH_SEPARATOR_CHAR)) {
            value = value.substring(1);
        }
        if (value.contains("..")) {
            throw new ServerException(-1, "非法文件路径");
        }
        return value;
    }

    private String removeQuery(String url) {
        if (StringUtils.isBlank(url)) {
            return url;
        }
        int queryIndex = url.indexOf('?');
        return queryIndex >= 0 ? url.substring(0, queryIndex) : url;
    }

    private String decode(String value) {
        if (StringUtils.isBlank(value)) {
            return value;
        }
        try {
            return URLDecoder.decode(value, "UTF-8");
        } catch (Exception e) {
            return value;
        }
    }

    private String removeEndSlash(String url) {
        if (StringUtils.isBlank(url)) {
            return url;
        }
        while (url.endsWith(PATH_SEPARATOR_CHAR)) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    /**
     * 自动生成随机文件名
     */
    private String buildRandomFileName(String originalFilename) {
        String suffix = "";
        if (StringUtils.isNotBlank(originalFilename) && originalFilename.contains(".")) {
            suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        return UUID.randomUUID().toString().replace("-", "") + suffix;
    }
}
