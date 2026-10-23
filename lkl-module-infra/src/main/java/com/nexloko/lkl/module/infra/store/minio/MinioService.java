package com.nexloko.lkl.module.infra.store.minio;

import com.nexloko.lkl.framework.common.exception.ServerException;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.infra.store.config.MinioProperties;
import com.nexloko.lkl.module.infra.store.config.StorageConstant;
import com.nexloko.lkl.module.infra.store.config.StorageProperties;
import com.nexloko.lkl.module.infra.store.util.FileUploadUtils;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.minio.ErrorCode;
import io.minio.MinioClient;
import io.minio.PutObjectOptions;
import io.minio.errors.ErrorResponseException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.net.URLDecoder;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
public class MinioService {

    private static final String PATH_SEPARATOR_CHAR = "/";

    /**
     * 网关 OTA 固定对象：
     *
     * 每个环境的 bucket 内始终只有两个稳定入口：
     *
     * WiFi 固件：
     * firmware/gateway/wifi/gateway_wifi.bin
     *
     * 蓝牙固件：
     * firmware/gateway/bluetooth/gateway_bluetooth.bin
     */
    public static final String GATEWAY_FIRMWARE_SLOT_WIFI = "wifi";

    public static final String GATEWAY_FIRMWARE_SLOT_BLUETOOTH = "bluetooth";

    private static final String WIFI_GATEWAY_FIRMWARE_OBJECT =
            "firmware/gateway/wifi/gateway_wifi.bin";

    private static final String BLUETOOTH_GATEWAY_FIRMWARE_OBJECT =
            "firmware/gateway/bluetooth/gateway_bluetooth.bin";

    /**
     * MinIO Bucket Policy 中，
     * 专门给两个固定网关固件开放匿名下载权限的 SID。
     */
    private static final String FIRMWARE_POLICY_SID =
            "NexLokoGatewayFirmwarePublicRead";

    /**
     * MinIO 客户端。
     */
    private MinioClient minioClient;

    /**
     * MinIO 配置。
     */
    private MinioProperties minioProperties;

    @Resource
    private StorageProperties storageProperties;

    /**
     * 初始化 MinIO。
     *
     * 主要工作：
     *
     * 1、加载配置；
     * 2、校验配置；
     * 3、初始化 MinioClient；
     * 4、检查 Bucket；
     * 5、Bucket 不存在自动创建；
     * 6、初始化两个固定网关固件的匿名下载 Policy。
     */
    public void init() {

        try {

            minioProperties = storageProperties.getMinio();

            if (minioProperties == null) {
                throw new ServerException(
                        500,
                        "MinIO 配置不能为空"
                );
            }

            if (StringUtils.isBlank(
                    minioProperties.getEndpoint())) {

                throw new ServerException(
                        500,
                        "minio.endpoint 不能为空"
                );
            }

            if (StringUtils.isBlank(
                    minioProperties.getKey())) {

                throw new ServerException(
                        500,
                        "minio.key 不能为空"
                );
            }

            if (StringUtils.isBlank(
                    minioProperties.getSecret())) {

                throw new ServerException(
                        500,
                        "minio.secret 不能为空"
                );
            }

            if (StringUtils.isBlank(
                    minioProperties.getBucketName())) {

                throw new ServerException(
                        500,
                        "minio.bucketName 不能为空"
                );
            }

            /*
             * firmwarePublicEndpoint 专门提供给硬件 OTA 下载。
             *
             * 硬件要求：
             *
             * 测试环境：
             * http://test-backend.nexloko.com/minio
             *
             * 正式环境：
             * http://www.nexloko.com/minio
             *
             * 注意：
             * 固件 OTA 下载地址必须是 HTTP，
             * 不能返回 HTTPS。
             */
            if (StringUtils.isBlank(
                    minioProperties.getFirmwarePublicEndpoint())
                    || !StringUtils.startsWithIgnoreCase(
                    minioProperties.getFirmwarePublicEndpoint(),
                    "http://"
            )
                    || !removeEndSlash(
                    minioProperties.getFirmwarePublicEndpoint()
            ).endsWith("/minio")) {

                throw new ServerException(
                        500,
                        "minio.firmwarePublicEndpoint 必须配置为 http://域名/minio"
                );
            }

            log.info(
                    "初始化 MinIO，endpoint={}, publicEndpoint={}, bucketName={}",
                    minioProperties.getEndpoint(),
                    minioProperties.getPublicEndpoint(),
                    minioProperties.getBucketName()
            );

            /*
             * 当前项目使用的是旧版本 MinIO Java SDK API。
             *
             * 因此这里继续保持原来的 MinioClient 构造方式，
             * 不直接升级到新版 Builder API，
             * 防止其它代码出现大面积兼容问题。
             */
            minioClient = new MinioClient(
                    minioProperties.getEndpoint(),
                    minioProperties.getKey(),
                    minioProperties.getSecret(),
                    minioProperties.getRegion()
            );

            /*
             * 初始化时确保 Bucket 存在，
             * 同时确保网关固件可以匿名下载。
             */
            ensureBucketExists();

        } catch (Exception e) {

            log.error(
                    "初始化 MinioClient 失败",
                    e
            );

            throw new ServerException(
                    500,
                    "初始化 MinioClient 失败!"
            );
        }
    }

    /**
     * 普通文件上传。
     *
     * 普通文件仍然按照：
     *
     * public/{env}/{yyyy-MM-dd}/{fileName}
     *
     * 的方式存储。
     *
     * 网关 OTA 固件不能走这个方法，
     * 应使用 uploadFixedGatewayFirmware。
     */
    public UploadRetVo uploadFile(
            MultipartFile file,
            String fileName) {

        if (file == null
                || file.getSize() == 0) {

            throw new ServiceException(
                    400,
                    "文件为空!"
            );
        }

        try {

            if (minioClient == null
                    || minioProperties == null) {

                init();
            }

            String dateStr =
                    new SimpleDateFormat("yyyy-MM-dd")
                            .format(
                                    Calendar
                                            .getInstance()
                                            .getTimeInMillis()
                            );

            String originalFilename =
                    file.getOriginalFilename();

            String suffix =
                    getFileSuffix(
                            originalFilename
                    );

            if (StringUtils.isBlank(fileName)
                    || StringUtils.isBlank(originalFilename)) {

                fileName =
                        UUID.randomUUID()
                                .toString()
                                .replace("-", "")
                                + "."
                                + suffix;
            }

            String envName =
                    storageProperties.getEnvName();

            if (StringUtils.isBlank(envName)) {
                envName = "default";
            }

            String fileId =
                    String.format(
                            "public/%s/%s/%s",
                            envName,
                            dateStr,
                            fileName
                    );

            putObject(
                    file,
                    fileId
            );

            String filePath =
                    buildPublicFileUrl(
                            fileId
                    );

            log.info(
                    "MinIO 文件上传成功，bucket={}, fileId={}, url={}",
                    minioProperties.getBucketName(),
                    fileId,
                    filePath
            );

            return UploadRetVo
                    .builder()
                    .url(filePath)
                    .fileId(fileId)
                    .provider(
                            StorageConstant.PROVIDER_MINIO
                    )
                    .build();

        } catch (Exception e) {

            log.error(
                    "上传文件失败",
                    e
            );

            throw new ServerException(
                    500,
                    "上传文件失败!"
            );
        }
    }

    /**
     * 替换旧文件。
     *
     * 普通文件：
     * 原路径覆盖。
     *
     * 网关固定固件：
     * 自动识别并转到固定固件上传流程。
     *
     * 覆盖旧对象，保证下载地址不变。
     */
    public UploadRetVo replaceFile(
            MultipartFile file,
            String targetFileId,
            String targetUrl) {

        if (file == null
                || file.getSize() == 0) {

            throw new ServiceException(
                    400,
                    "文件为空!"
            );
        }

        try {

            if (minioClient == null
                    || minioProperties == null) {

                init();
            }

            String fileId =
                    StringUtils.defaultIfBlank(
                            targetFileId,
                            extractFileIdFromUrl(
                                    targetUrl
                            )
                    );

            if (StringUtils.isBlank(fileId)) {

                throw new ServerException(
                        500,
                        "无法从旧下载地址解析 MinIO fileId"
                );
            }

            fileId =
                    normalizeFileId(
                            fileId
                    );

            /*
             * WiFi 网关固定固件。
             */
            if (WIFI_GATEWAY_FIRMWARE_OBJECT
                    .equals(fileId)) {

                return uploadFixedGatewayFirmware(
                        file,
                        GATEWAY_FIRMWARE_SLOT_WIFI
                );
            }

            /*
             * 历史蓝牙固定对象不再走“固定网关固件”分支。
             * 若旧调用方仍以 replace 方式覆盖它，也按普通文件处理，不再校验 .bin。
             */

            /*
             * 普通文件直接覆盖。
             */
            putObject(
                    file,
                    fileId
            );

            String stableUrl =
                    StringUtils.defaultIfBlank(
                            removeQuery(targetUrl),
                            buildPublicFileUrl(fileId)
                    );

            log.info(
                    "MinIO 文件替换成功，bucket={}, fileId={}, stableUrl={}",
                    minioProperties.getBucketName(),
                    fileId,
                    stableUrl
            );

            return UploadRetVo
                    .builder()
                    .url(stableUrl)
                    .fileId(fileId)
                    .provider(
                            StorageConstant.PROVIDER_MINIO
                    )
                    .build();

        } catch (ServerException
                 | ServiceException e) {

            throw e;

        } catch (Exception e) {

            log.error(
                    "替换 MinIO 文件失败",
                    e
            );

            throw new ServerException(
                    500,
                    "替换文件失败!"
            );
        }
    }

    /**
     * 上传 / 更新网关固定固件。
     *
     * MinIO 的所谓目录，本质是 Object Key 前缀，
     * 因此不需要真正创建：
     *
     * firmware/
     * firmware/gateway/
     * firmware/gateway/wifi/
     *
     * 这些目录。
     *
     * 只要上传：
     *
     * firmware/gateway/wifi/gateway_wifi.bin
     *
     * MinIO Console 中就会自然显示这些目录层级。
     *
     * WiFi：
     *
     * firmware/gateway/wifi/gateway_wifi.bin
     *
     * Bluetooth：
     *
     * firmware/gateway/bluetooth/gateway_bluetooth.bin
     *
     * 每次更新：
     *
     * 1、检查 Bucket；
     * 2、计算 MD5；
     * 3、直接以相同 Key 覆盖旧对象（不预先删除）；
     * 4、上传新对象；
     * 5、校验文件大小；
     * 6、返回固定 URL。
     *
     * @param file 固件文件
     * @param slot wifi / bluetooth
     */
    public synchronized UploadRetVo uploadFixedGatewayFirmware(
            MultipartFile file,
            String slot) {

        if (file == null
                || file.getSize() == 0) {

            throw new ServiceException(
                    400,
                    "文件为空!"
            );
        }

        /*
         * 标准化 slot。
         */
        String normalizedSlot =
                normalizeGatewayFirmwareSlot(
                        slot
                );

        /*
         * 2026-10：蓝牙网关恢复普通版本管理。
         * 固定槽位上传只保留 WiFi；保留 bluetooth 常量/旧 URL 解析仅用于历史数据兼容读取。
         */
        if (GATEWAY_FIRMWARE_SLOT_BLUETOOTH.equals(normalizedSlot)) {
            throw new ServiceException(
                    400,
                    "蓝牙网关已取消固定路径上传，请使用普通文件上传接口"
            );
        }

        /*
         * 根据类型生成固定 Object Key。
         */
        String fileId =
                gatewayFirmwareObjectId(
                        normalizedSlot
                );

        String originalName =
                StringUtils.defaultString(
                        file.getOriginalFilename()
                );

        /*
         * 固件只允许上传 BIN。
         */
        if (!originalName
                .toLowerCase(
                        java.util.Locale.ROOT
                )
                .endsWith(".bin")) {

            throw new ServiceException(
                    400,
                    "网关固件必须为 .bin 文件"
            );
        }

        try {

            if (minioClient == null
                    || minioProperties == null) {

                init();
            }

            /*
             * Bucket 可能在系统启动以后被人工删除。
             *
             * 因此不能只在 init 时检查。
             *
             * 固定固件每次上传前，
             * 都重新确保 Bucket 存在。
             */
            ensureBucketExists();

            /*
             * 先计算 MD5。
             *
             * 注意：
             *
             * 必须在删除旧对象之前计算。
             *
             * 防止上传文件本身读取失败，
             * 却提前把线上已有 OTA 固件删掉。
             */
            MessageDigest digest =
                    MessageDigest
                            .getInstance("MD5");

            try (java.io.InputStream in =
                         file.getInputStream()) {

                byte[] buffer =
                        new byte[8192];

                int count;

                while ((count =
                        in.read(buffer)) != -1) {

                    digest.update(
                            buffer,
                            0,
                            count
                    );
                }
            }

            String md5 =
                    HexFormat
                            .of()
                            .formatHex(
                                    digest.digest()
                            );

            /*
             * 固定对象 Key 完全由后台生成。
             *
             * 不采用用户上传时携带的原始文件名。
             */
            // 不要先删除旧固件：MinIO 同 key PUT 本身支持覆盖。
            // 若在 PUT 前先删除，任何网络/权限/磁盘异常都会让现网 OTA URL 变成 404。
            // 注意：固定 URL 覆盖仍存在“上传成功但 DB 保存失败”的一致性风险，
            // 生产发布需要维护窗口/MinIO 对象版本回滚保护（见补丁说明）。

            /*
             * 固件统一使用二进制 Content-Type。
             */
            PutObjectOptions options =
                    new PutObjectOptions(
                            file.getSize(),
                            -1
                    );

            options.setContentType(
                    "application/octet-stream"
            );

            /*
             * 上传新固件到完全相同的 Object Key。
             *
             * 因此 OTA URL 永远保持不变。
             */
            try (java.io.InputStream in =
                         file.getInputStream()) {

                minioClient.putObject(
                        minioProperties.getBucketName(),
                        fileId,
                        in,
                        options
                );
            }

            /*
             * 上传成功以后，
             * 再通过 statObject 检查对象。
             */
            if (minioClient
                    .statObject(
                            minioProperties.getBucketName(),
                            fileId
                    )
                    .length()
                    != file.getSize()) {

                throw new ServerException(
                        500,
                        "固件上传后大小校验失败"
                );
            }

            /*
             * 返回硬件 OTA 专用 HTTP 地址。
             */
            String url =
                    buildFirmwarePublicFileUrl(
                            fileId
                    );

            log.info(
                    "MinIO 固定网关固件上传成功，slot={}, bucket={}, fileId={}, url={}",
                    normalizedSlot,
                    minioProperties.getBucketName(),
                    fileId,
                    url
            );

            return UploadRetVo
                    .builder()
                    .url(url)
                    .fileId(fileId)
                    .provider(
                            StorageConstant.PROVIDER_MINIO
                    )
                    .size(
                            file.getSize()
                    )
                    .md5(md5)
                    .build();

        } catch (ServerException
                 | ServiceException e) {

            throw e;

        } catch (Exception e) {

            log.error(
                    "固定网关固件上传失败，slot={}",
                    slot,
                    e
            );

            throw new ServerException(
                    500,
                    "固定网关固件上传失败!"
            );
        }
    }

    /**
     * 返回固定网关固件 URL。
     *
     * 不要求 MinIO 对象当前已经存在。
     *
     * WiFi 固定返回：
     *
     * http://域名/minio/{bucket}/firmware/gateway/wifi/gateway_wifi.bin
     *
     * 蓝牙固定返回：
     *
     * http://域名/minio/{bucket}/firmware/gateway/bluetooth/gateway_bluetooth.bin
     */
    public String getFixedGatewayFirmwareUrl(
            String slot) {

        if (minioClient == null
                || minioProperties == null) {

            init();
        }

        return buildFirmwarePublicFileUrl(
                gatewayFirmwareObjectId(
                        normalizeGatewayFirmwareSlot(
                                slot
                        )
                )
        );
    }

    /**
     * 获取固定网关固件文件名。
     */
    public String getFixedGatewayFirmwareFileName(
            String slot) {

        String fileId =
                gatewayFirmwareObjectId(
                        normalizeGatewayFirmwareSlot(
                                slot
                        )
                );

        int index =
                fileId.lastIndexOf(
                        PATH_SEPARATOR_CHAR
                );

        return index >= 0
                ? fileId.substring(index + 1)
                : fileId;
    }

    /**
     * 保存固件版本记录之前，
     * 检查 MinIO 固定对象是否真实存在。
     *
     * 防止出现：
     *
     * 数据库里面 URL 已经保存，
     * 但是 MinIO 对象并不存在，
     * 最终设备 OTA 请求得到 404 / NoSuchKey。
     */
    public void assertFixedGatewayFirmwareExists(
            String slot) {

        String fileId =
                gatewayFirmwareObjectId(
                        normalizeGatewayFirmwareSlot(
                                slot
                        )
                );

        try {

            if (minioClient == null
                    || minioProperties == null) {

                init();
            }

            minioClient.statObject(
                    minioProperties.getBucketName(),
                    fileId
            );

        } catch (Exception e) {

            throw new ServerException(
                    400,
                    "固定网关固件不存在，请先上传 "
                            + getFixedGatewayFirmwareFileName(
                            slot
                    )
            );
        }
    }

    /**
     * 确保 MinIO Bucket 存在。
     *
     * 同时确保两个固定 OTA 固件具有匿名读取权限。
     *
     * 这个方法会：
     *
     * 1、判断 Bucket 是否存在；
     * 2、不存在则自动创建；
     * 3、读取已有 Bucket Policy；
     * 4、保留原来的 Policy；
     * 5、加入两个固定固件 GetObject 权限；
     * 6、写回 MinIO。
     *
     * 注意：
     *
     * 不能直接覆盖整个 Bucket Policy，
     * 因为这个 Bucket 里面可能还有系统其它资源。
     */
    private void ensureBucketExists()
            throws Exception {

        String bucket =
                minioProperties.getBucketName();

        /*
         * =========================================================
         * 1. 确保 Bucket 存在
         * =========================================================
         */
        if (!minioClient.bucketExists(bucket)) {

            try {

                minioClient.makeBucket(
                        bucket
                );

                log.info(
                        "MinIO bucket 不存在，已自动创建：{}",
                        bucket
                );

            } catch (Exception e) {

                /*
                 * 多实例部署时可能出现：
                 *
                 * A 节点：
                 * bucketExists = false
                 *
                 * B 节点：
                 * bucketExists = false
                 *
                 * 然后两个节点同时 makeBucket。
                 *
                 * 一个成功，
                 * 一个收到 BucketAlreadyExists。
                 *
                 * 因此异常后再检查一次。
                 */
                if (!minioClient.bucketExists(
                        bucket
                )) {

                    throw e;
                }
            }
        }

        /*
         * =========================================================
         * 2. 获取当前 Bucket Policy
         * =========================================================
         */
        String currentPolicy;

        try {

            currentPolicy =
                    minioClient.getBucketPolicy(
                            bucket
                    );

        } catch (ErrorResponseException e) {

            /*
             * =====================================================
             * 【重要修复】
             *
             * 当前项目使用的 MinIO Java SDK：
             *
             * ErrorResponse
             *
             * 没有：
             *
             *     code()
             *
             * 正确 API 是：
             *
             *     errorCode()
             *
             * 返回值是：
             *
             *     io.minio.ErrorCode
             *
             * 新创建的 Bucket 默认没有 Policy，
             * MinIO 会返回：
             *
             *     NO_SUCH_BUCKET_POLICY
             *
             * 这个属于正常情况，可以忽略。
             *
             * 其它错误不能吞掉，
             * 必须继续向上抛。
             * =====================================================
             */
            if (e.errorResponse() == null
                    || e.errorResponse().errorCode()
                    != ErrorCode.NO_SUCH_BUCKET_POLICY) {

                throw e;
            }

            currentPolicy = null;
        }

        /*
         * =========================================================
         * 3. 解析现有 Policy
         * =========================================================
         */
        ObjectMapper mapper =
                new ObjectMapper();

        ObjectNode root =
                StringUtils.isBlank(
                        currentPolicy
                )
                        ? mapper.createObjectNode()
                        : (ObjectNode) mapper.readTree(
                        currentPolicy
                );

        ArrayNode statements =
                mapper.createArrayNode();

        JsonNode oldStatements =
                root.get("Statement");

        /*
         * Policy 中 Statement 标准情况下是数组，
         * 但这里兼容单对象形式。
         */
        if (oldStatements != null
                && oldStatements.isArray()) {

            for (JsonNode statement
                    : oldStatements) {

                statements.add(
                        statement
                );
            }

        } else if (oldStatements != null
                && oldStatements.isObject()) {

            statements.add(
                    oldStatements
            );
        }

        /*
         * =========================================================
         * 4. 创建固件匿名读取规则
         * =========================================================
         */
        String resource =
                "arn:aws:s3:::"
                        + bucket
                        + "/";

        ObjectNode grant =
                mapper.createObjectNode();

        grant.put(
                "Sid",
                FIRMWARE_POLICY_SID
        );

        grant.put(
                "Effect",
                "Allow"
        );

        grant.put(
                "Principal",
                "*"
        );

        grant.put(
                "Action",
                "s3:GetObject"
        );

        ArrayNode resources =
                grant.putArray(
                        "Resource"
                );

        /*
         * WiFi OTA 固件。
         */
        resources.add(
                resource
                        + WIFI_GATEWAY_FIRMWARE_OBJECT
        );

        /*
         * 蓝牙 OTA 固件。
         */
        resources.add(
                resource
                        + BLUETOOTH_GATEWAY_FIRMWARE_OBJECT
        );

        /*
         * =========================================================
         * 5. 查找已有的同名 Policy
         * =========================================================
         */
        boolean found = false;

        for (int i = 0;
             i < statements.size();
             i++) {

            JsonNode statement =
                    statements.get(i);

            if (!FIRMWARE_POLICY_SID
                    .equals(
                            statement
                                    .path("Sid")
                                    .asText()
                    )) {

                continue;
            }

            /*
             * 如果当前规则已经完全相同，
             * 不需要再次 setBucketPolicy。
             */
            if (grant.equals(
                    statement
            )) {

                return;
            }

            /*
             * 找到了旧版本规则，
             * 直接替换。
             */
            statements.set(
                    i,
                    grant
            );

            found = true;

            break;
        }

        /*
         * 如果之前完全没有这条规则，
         * 则追加。
         */
        if (!found) {

            statements.add(
                    grant
            );
        }

        /*
         * =========================================================
         * 6. 重新构建 Bucket Policy
         * =========================================================
         */
        root.put(
                "Version",
                "2012-10-17"
        );

        root.set(
                "Statement",
                statements
        );

        /*
         * =========================================================
         * 7. 写回 MinIO
         * =========================================================
         */
        minioClient.setBucketPolicy(
                bucket,
                mapper.writeValueAsString(
                        root
                )
        );

        log.info(
                "MinIO 网关固件匿名下载 Policy 初始化完成，bucket={}",
                bucket
        );
    }

    /**
     * 标准化固定固件类型。
     *
     * 只允许：
     *
     * wifi
     * bluetooth
     */
    private String normalizeGatewayFirmwareSlot(
            String slot) {

        String value =
                StringUtils
                        .defaultString(slot)
                        .trim()
                        .toLowerCase();

        if (!GATEWAY_FIRMWARE_SLOT_WIFI
                .equals(value)
                && !GATEWAY_FIRMWARE_SLOT_BLUETOOTH
                .equals(value)) {

            throw new ServerException(
                    400,
                    "未知网关固件类型: "
                            + slot
            );
        }

        return value;
    }

    /**
     * 根据固件类型获取固定 MinIO Object Key。
     */
    private String gatewayFirmwareObjectId(
            String slot) {

        return GATEWAY_FIRMWARE_SLOT_WIFI
                .equals(slot)
                ? WIFI_GATEWAY_FIRMWARE_OBJECT
                : BLUETOOTH_GATEWAY_FIRMWARE_OBJECT;
    }

    /**
     * 构建硬件 OTA 固件下载地址。
     *
     * 硬件要求必须使用 HTTP。
     *
     * 测试环境：
     *
     * http://test-backend.nexloko.com/minio/{bucket}/firmware/...
     *
     * 生产环境：
     *
     * http://www.nexloko.com/minio/{bucket}/firmware/...
     */
    private String buildFirmwarePublicFileUrl(
            String fileId) {

        String publicEndpoint =
                minioProperties
                        .getFirmwarePublicEndpoint();

        /*
         * 兼容旧配置。
         *
         * 正常情况下生产环境应该明确配置：
         *
         * firmwarePublicEndpoint
         */
        if (StringUtils.isBlank(
                publicEndpoint
        )) {

            publicEndpoint =
                    minioProperties
                            .getPublicEndpoint();

            /*
             * OTA 固件强制 HTTP。
             */
            if (StringUtils
                    .startsWithIgnoreCase(
                            publicEndpoint,
                            "https://"
                    )) {

                publicEndpoint =
                        "http://"
                                + publicEndpoint.substring(
                                "https://".length()
                        );
            }
        }

        /*
         * 如果 publicEndpoint 也没有，
         * 最后才回退到 MinIO endpoint。
         */
        if (StringUtils.isBlank(
                publicEndpoint
        )) {

            publicEndpoint =
                    minioProperties
                            .getEndpoint();
        }

        /*
         * firmwarePublicEndpoint 配置例如：
         *
         * http://test-backend.nexloko.com/minio
         *
         * bucket：
         *
         * test
         *
         * fileId：
         *
         * firmware/gateway/wifi/gateway_wifi.bin
         *
         * 最终得到：
         *
         * http://test-backend.nexloko.com/minio/test/firmware/gateway/wifi/gateway_wifi.bin
         */
        return removeEndSlash(
                publicEndpoint
        )
                + PATH_SEPARATOR_CHAR
                + minioProperties
                .getBucketName()
                + PATH_SEPARATOR_CHAR
                + fileId;
    }

    /**
     * 普通 MinIO 文件上传。
     */
    private void putObject(
            MultipartFile file,
            String fileId)
            throws Exception {

        String contentTypeFileName =
                StringUtils.defaultIfBlank(
                        file.getOriginalFilename(),
                        fileId
                );

        PutObjectOptions putObjectOptions =
                new PutObjectOptions(
                        file.getSize(),
                        -1
                );

        putObjectOptions.setContentType(
                FileUploadUtils.buildContentType(
                        file,
                        contentTypeFileName
                )
        );

        minioClient.putObject(
                minioProperties.getBucketName(),
                fileId,
                file.getInputStream(),
                putObjectOptions
        );
    }

    /**
     * 获取文件后缀。
     */
    private String getFileSuffix(
            String originalFilename) {

        if (StringUtils.isNotBlank(
                originalFilename
        )
                && originalFilename
                .lastIndexOf(".") > 0) {

            return originalFilename.substring(
                    originalFilename
                            .lastIndexOf(".")
                            + 1
            );
        }

        return "temp";
    }

    /**
     * 构建普通文件访问 URL。
     *
     * 普通文件仍然允许 HTTPS。
     */
    private String buildPublicFileUrl(
            String fileId) {

        String publicEndpoint =
                minioProperties
                        .getPublicEndpoint();

        /*
         * 本地开发如果没有配置 publicEndpoint，
         * 则回退到 MinIO endpoint。
         */
        if (StringUtils.isBlank(
                publicEndpoint
        )) {

            publicEndpoint =
                    minioProperties
                            .getEndpoint();
        }

        publicEndpoint =
                removeEndSlash(
                        publicEndpoint
                );

        return publicEndpoint
                + PATH_SEPARATOR_CHAR
                + minioProperties
                .getBucketName()
                + PATH_SEPARATOR_CHAR
                + fileId;
    }

    /**
     * 从旧的 MinIO URL 中解析 fileId。
     */
    private String extractFileIdFromUrl(
            String url) {

        String cleanUrl =
                removeQuery(
                        url
                );

        if (StringUtils.isBlank(
                cleanUrl
        )) {

            return null;
        }

        cleanUrl =
                decode(cleanUrl)
                        .replace(
                                "\\",
                                PATH_SEPARATOR_CHAR
                        );

        /*
         * 优先按照：
         *
         * /{bucket}/xxx
         *
         * 解析。
         */
        String bucketMarker =
                PATH_SEPARATOR_CHAR
                        + minioProperties
                        .getBucketName()
                        + PATH_SEPARATOR_CHAR;

        int bucketIndex =
                cleanUrl.indexOf(
                        bucketMarker
                );

        if (bucketIndex >= 0) {

            return cleanUrl.substring(
                    bucketIndex
                            + bucketMarker.length()
            );
        }

        /*
         * 兼容旧普通文件：
         *
         * /public/xxx
         */
        int publicIndex =
                cleanUrl.indexOf(
                        PATH_SEPARATOR_CHAR
                                + "public"
                                + PATH_SEPARATOR_CHAR
                );

        if (publicIndex >= 0) {

            return cleanUrl.substring(
                    publicIndex + 1
            );
        }

        if (cleanUrl.startsWith(
                "public"
                        + PATH_SEPARATOR_CHAR
        )) {

            return cleanUrl;
        }

        return null;
    }

    /**
     * 标准化 fileId。
     */
    private String normalizeFileId(
            String fileId) {

        String value =
                decode(fileId)
                        .replace(
                                "\\",
                                PATH_SEPARATOR_CHAR
                        );

        /*
         * 去掉开头的 /。
         */
        while (value.startsWith(
                PATH_SEPARATOR_CHAR
        )) {

            value =
                    value.substring(1);
        }

        /*
         * 防止路径穿越。
         */
        if (value.contains("..")) {

            throw new ServerException(
                    500,
                    "非法文件路径"
            );
        }

        return value;
    }

    /**
     * 去掉 URL QueryString。
     *
     * 例如：
     *
     * xxx.bin?a=1
     *
     * =>
     *
     * xxx.bin
     */
    private String removeQuery(
            String url) {

        if (StringUtils.isBlank(
                url
        )) {

            return url;
        }

        int queryIndex =
                url.indexOf('?');

        return queryIndex >= 0
                ? url.substring(
                0,
                queryIndex
        )
                : url;
    }

    /**
     * URL Decode。
     */
    private String decode(
            String value) {

        if (StringUtils.isBlank(
                value
        )) {

            return value;
        }

        try {

            return URLDecoder.decode(
                    value,
                    "UTF-8"
            );

        } catch (Exception e) {

            return value;
        }
    }

    /**
     * 删除 URL 最后的 /。
     */
    private String removeEndSlash(
            String url) {

        if (StringUtils.isBlank(
                url
        )) {

            return url;
        }

        while (url.endsWith(
                PATH_SEPARATOR_CHAR
        )) {

            url =
                    url.substring(
                            0,
                            url.length() - 1
                    );
        }

        return url;
    }

    /**
     * 删除普通 MinIO 文件。
     *
     * 注意：
     *
     * 两个固定网关固件禁止走这个通用删除接口。
     *
     * 因为：
     *
     * firmware/gateway/wifi/gateway_wifi.bin
     *
     * firmware/gateway/bluetooth/gateway_bluetooth.bin
     *
     * 属于系统 OTA 固定入口。
     *
     * 它们只能通过 uploadFixedGatewayFirmware()
     * 删除旧对象后重新上传。
     */
    public boolean deleteFile(
            String fileId) {

        try {

            if (minioClient == null
                    || minioProperties == null) {

                init();
            }

            if (StringUtils.isBlank(
                    fileId
            )) {

                return false;
            }

            /*
             * 禁止通过通用删除接口删除固定 OTA 固件。
             */
            if (WIFI_GATEWAY_FIRMWARE_OBJECT
                    .equals(fileId)
                    || BLUETOOTH_GATEWAY_FIRMWARE_OBJECT
                    .equals(fileId)) {

                log.warn(
                        "固定网关固件禁止通过通用删除接口删除，fileId={}",
                        fileId
                );

                return false;
            }

            minioClient.removeObject(
                    minioProperties.getBucketName(),
                    fileId
            );

            log.info(
                    "MinIO 文件删除成功，bucket={}, fileId={}",
                    minioProperties.getBucketName(),
                    fileId
            );

            return true;

        } catch (Exception e) {

            log.error(
                    "MinIO 文件删除失败，fileId={}",
                    fileId,
                    e
            );
        }

        return false;
    }
}