package com.nexloko.lkl.module.infra.store.minio;

import com.nexloko.lkl.framework.common.exception.ServerException;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.infra.store.config.MinioProperties;
import com.nexloko.lkl.module.infra.store.config.StorageConstant;
import com.nexloko.lkl.module.infra.store.config.StorageProperties;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import com.nexloko.lkl.module.infra.store.util.FileUploadUtils;
import io.minio.MinioClient;
import io.minio.PutObjectOptions;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.UUID;

@Slf4j
@Service
public class MinioService {

    private static final String PATH_SEPARATOR_CHAR = "/";

    /** 网关 OTA 固定对象：每个环境的 bucket 内始终只有这两个稳定入口。 */
    public static final String GATEWAY_FIRMWARE_SLOT_WIFI = "wifi";
    public static final String GATEWAY_FIRMWARE_SLOT_BLUETOOTH = "bluetooth";
    private static final String WIFI_GATEWAY_FIRMWARE_OBJECT = "firmware/gateway/wifi/gateway_wifi.bin";
    private static final String BLUETOOTH_GATEWAY_FIRMWARE_OBJECT = "firmware/gateway/bluetooth/gateway_bluetooth.bin";

    private MinioClient minioClient;

    private MinioProperties minioProperties;

    @Resource
    private StorageProperties storageProperties;

    public void init() {
        try {
            minioProperties = storageProperties.getMinio();

            if (minioProperties == null) {
                throw new ServerException(500, "MinIO 配置不能为空");
            }

            if (StringUtils.isBlank(minioProperties.getEndpoint())) {
                throw new ServerException(500, "minio.endpoint 不能为空");
            }

            if (StringUtils.isBlank(minioProperties.getKey())) {
                throw new ServerException(500, "minio.key 不能为空");
            }

            if (StringUtils.isBlank(minioProperties.getSecret())) {
                throw new ServerException(500, "minio.secret 不能为空");
            }

            if (StringUtils.isBlank(minioProperties.getBucketName())) {
                throw new ServerException(500, "minio.bucketName 不能为空");
            }

            log.info("初始化 MinIO，endpoint={}, publicEndpoint={}, bucketName={}",
                    minioProperties.getEndpoint(),
                    minioProperties.getPublicEndpoint(),
                    minioProperties.getBucketName());

            minioClient = new MinioClient(
                    minioProperties.getEndpoint(),
                    minioProperties.getKey(),
                    minioProperties.getSecret(),
                    minioProperties.getRegion()
            );

            if (!minioClient.bucketExists(minioProperties.getBucketName())) {
                minioClient.makeBucket(minioProperties.getBucketName());
                log.info("MinIO bucket 不存在，已自动创建：{}", minioProperties.getBucketName());
            }

        } catch (Exception e) {
            log.error("初始化 MinioClient 失败", e);
            throw new ServerException(500, "初始化 MinioClient 失败!");
        }
    }

    public UploadRetVo uploadFile(MultipartFile file, String fileName) {
        if (file == null || file.getSize() == 0) {
            throw new ServiceException(400, "文件为空!");
        }

        try {
            if (minioClient == null || minioProperties == null) {
                init();
            }

            String dateStr = new SimpleDateFormat("yyyy-MM-dd")
                    .format(Calendar.getInstance().getTimeInMillis());

            String originalFilename = file.getOriginalFilename();

            String suffix = getFileSuffix(originalFilename);

            if (StringUtils.isBlank(fileName) || StringUtils.isBlank(originalFilename)) {
                fileName = UUID.randomUUID().toString().replace("-", "") + "." + suffix;
            }

            String envName = storageProperties.getEnvName();
            if (StringUtils.isBlank(envName)) {
                envName = "default";
            }

            String fileId = String.format(
                    "public/%s/%s/%s",
                    envName,
                    dateStr,
                    fileName
            );

            putObject(file, fileId);

            String filePath = buildPublicFileUrl(fileId);

            log.info("MinIO 文件上传成功，bucket={}, fileId={}, url={}",
                    minioProperties.getBucketName(),
                    fileId,
                    filePath);

            return UploadRetVo.builder()
                    .url(filePath)
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_MINIO)
                    .build();

        } catch (Exception e) {
            log.error("上传文件失败", e);
            throw new ServerException(500, "上传文件失败!");
        }
    }

    /**
     * 覆盖旧对象，保证下载地址不变。
     */
    public UploadRetVo replaceFile(MultipartFile file, String targetFileId, String targetUrl) {
        if (file == null || file.getSize() == 0) {
            throw new ServiceException(400, "文件为空!");
        }

        try {
            if (minioClient == null || minioProperties == null) {
                init();
            }

            String fileId = StringUtils.defaultIfBlank(targetFileId, extractFileIdFromUrl(targetUrl));
            if (StringUtils.isBlank(fileId)) {
                throw new ServerException(500, "无法从旧下载地址解析 MinIO fileId");
            }
            fileId = normalizeFileId(fileId);

            putObject(file, fileId);

            String stableUrl = StringUtils.defaultIfBlank(removeQuery(targetUrl), buildPublicFileUrl(fileId));
            log.info("MinIO 文件替换成功，bucket={}, fileId={}, stableUrl={}",
                    minioProperties.getBucketName(), fileId, stableUrl);

            return UploadRetVo.builder()
                    .url(stableUrl)
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_MINIO)
                    .build();
        } catch (ServerException | ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("替换 MinIO 文件失败", e);
            throw new ServerException(500, "替换文件失败!");
        }
    }

    /**
     * 上传/更新网关固定固件。
     *
     * <p>MinIO 的目录本质是对象 key 前缀，无需预建目录。每次上传先删除旧对象再写入相同 key，
     * 因此 WiFi 网关和蓝牙网关分别只有一个固定对象，外部 URL 永久不变。</p>
     */
    public UploadRetVo uploadFixedGatewayFirmware(MultipartFile file, String slot) {
        if (file == null || file.getSize() == 0) {
            throw new ServiceException(400, "文件为空!");
        }
        try {
            if (minioClient == null || minioProperties == null) {
                init();
            }
            String normalizedSlot = normalizeGatewayFirmwareSlot(slot);
            String fileId = gatewayFirmwareObjectId(normalizedSlot);

            // S3/MinIO 删除不存在对象也是幂等的；显式删除满足硬件固件“只保留一个固定文件”的要求。
            minioClient.removeObject(minioProperties.getBucketName(), fileId);
            putObject(file, fileId);

            String url = buildFirmwarePublicFileUrl(fileId);
            log.info("MinIO 固定网关固件上传成功，slot={}, bucket={}, fileId={}, url={}",
                    normalizedSlot, minioProperties.getBucketName(), fileId, url);
            return UploadRetVo.builder()
                    .url(url)
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_MINIO)
                    .build();
        } catch (ServerException | ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("固定网关固件上传失败，slot={}", slot, e);
            throw new ServerException(500, "固定网关固件上传失败!");
        }
    }

    /** 返回固定网关固件 URL，不要求对象已经存在。 */
    public String getFixedGatewayFirmwareUrl(String slot) {
        if (minioClient == null || minioProperties == null) {
            init();
        }
        return buildFirmwarePublicFileUrl(gatewayFirmwareObjectId(normalizeGatewayFirmwareSlot(slot)));
    }

    public String getFixedGatewayFirmwareFileName(String slot) {
        String fileId = gatewayFirmwareObjectId(normalizeGatewayFirmwareSlot(slot));
        int index = fileId.lastIndexOf(PATH_SEPARATOR_CHAR);
        return index >= 0 ? fileId.substring(index + 1) : fileId;
    }

    private String normalizeGatewayFirmwareSlot(String slot) {
        String value = StringUtils.defaultString(slot).trim().toLowerCase();
        if (!GATEWAY_FIRMWARE_SLOT_WIFI.equals(value) && !GATEWAY_FIRMWARE_SLOT_BLUETOOTH.equals(value)) {
            throw new ServerException(400, "未知网关固件类型: " + slot);
        }
        return value;
    }

    private String gatewayFirmwareObjectId(String slot) {
        return GATEWAY_FIRMWARE_SLOT_WIFI.equals(slot)
                ? WIFI_GATEWAY_FIRMWARE_OBJECT
                : BLUETOOTH_GATEWAY_FIRMWARE_OBJECT;
    }

    private String buildFirmwarePublicFileUrl(String fileId) {
        String publicEndpoint = minioProperties.getFirmwarePublicEndpoint();
        if (StringUtils.isBlank(publicEndpoint)) {
            publicEndpoint = minioProperties.getPublicEndpoint();
            // 兼容旧配置：固件地址必须是 HTTP。生产建议显式配置 firmwarePublicEndpoint。
            if (StringUtils.startsWithIgnoreCase(publicEndpoint, "https://")) {
                publicEndpoint = "http://" + publicEndpoint.substring("https://".length());
            }
        }
        if (StringUtils.isBlank(publicEndpoint)) {
            publicEndpoint = minioProperties.getEndpoint();
        }
        return removeEndSlash(publicEndpoint)
                + PATH_SEPARATOR_CHAR + minioProperties.getBucketName()
                + PATH_SEPARATOR_CHAR + fileId;
    }

    private void putObject(MultipartFile file, String fileId) throws Exception {
        String contentTypeFileName = StringUtils.defaultIfBlank(file.getOriginalFilename(), fileId);
        PutObjectOptions putObjectOptions = new PutObjectOptions(file.getSize(), -1);
        putObjectOptions.setContentType(FileUploadUtils.buildContentType(file, contentTypeFileName));

        minioClient.putObject(
                minioProperties.getBucketName(),
                fileId,
                file.getInputStream(),
                putObjectOptions
        );
    }

    private String getFileSuffix(String originalFilename) {
        if (StringUtils.isNotBlank(originalFilename) && originalFilename.lastIndexOf(".") > 0) {
            return originalFilename.substring(originalFilename.lastIndexOf(".") + 1);
        }
        return "temp";
    }

    private String buildPublicFileUrl(String fileId) {
        String publicEndpoint = minioProperties.getPublicEndpoint();

        /**
         * 本地开发如果没配 publicEndpoint，就回退到 endpoint
         */
        if (StringUtils.isBlank(publicEndpoint)) {
            publicEndpoint = minioProperties.getEndpoint();
        }

        publicEndpoint = removeEndSlash(publicEndpoint);

        return publicEndpoint
                + PATH_SEPARATOR_CHAR
                + minioProperties.getBucketName()
                + PATH_SEPARATOR_CHAR
                + fileId;
    }

    private String extractFileIdFromUrl(String url) {
        String cleanUrl = removeQuery(url);
        if (StringUtils.isBlank(cleanUrl)) {
            return null;
        }
        cleanUrl = decode(cleanUrl).replace("\\", PATH_SEPARATOR_CHAR);

        String bucketMarker = PATH_SEPARATOR_CHAR + minioProperties.getBucketName() + PATH_SEPARATOR_CHAR;
        int bucketIndex = cleanUrl.indexOf(bucketMarker);
        if (bucketIndex >= 0) {
            return cleanUrl.substring(bucketIndex + bucketMarker.length());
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
            throw new ServerException(500, "非法文件路径");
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

    public boolean deleteFile(String fileId) {
        try {
            if (minioClient == null || minioProperties == null) {
                init();
            }

            if (StringUtils.isBlank(fileId)) {
                return false;
            }

            minioClient.removeObject(minioProperties.getBucketName(), fileId);

            log.info("MinIO 文件删除成功，bucket={}, fileId={}",
                    minioProperties.getBucketName(), fileId);

            return true;

        } catch (Exception e) {
            log.error("MinIO 文件删除失败，fileId={}", fileId, e);
        }

        return false;
    }
}
