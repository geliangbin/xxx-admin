package com.nexloko.lkl.module.infra.store.oss;

import com.aliyun.oss.OSSClient;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.SetBucketCORSRequest;
import com.nexloko.lkl.framework.common.exception.ServerException;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.infra.store.config.StorageConstant;
import com.nexloko.lkl.module.infra.store.config.StorageProperties;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import com.nexloko.lkl.module.infra.store.util.FileUploadUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.net.URLDecoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.UUID;

/**
 * @author jack
 */
@Service
public class OssService {

    private static final String PATH_SEPARATOR_CHAR = "/";

    @Resource
    private StorageProperties storageProperties;

    private OSSClient ossClient;

    public void init() {
        try {

            ossClient = new OSSClient(storageProperties.getOss().getEndpoint(), storageProperties.getOss().getKey(), storageProperties.getOss().getSecret());
            ossClient.setBucketCORS(getCrossRequest());

        } catch (Exception e) {
            e.printStackTrace();
            ossClient = null;
            throw new ServiceException(500, "初始化OssClient失败");
        }
    }

    public UploadRetVo uploadFile(MultipartFile file, String fileName) {

        try {
            if (ossClient == null) {
                init();
            }
            if (null == file || 0 == file.getSize()) {
                throw new ServiceException(500, "文件为空");
            }

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
            String dateStr = sdf.format(Calendar.getInstance().getTimeInMillis());

            String suffix;
            if (file.getOriginalFilename() != null && file.getOriginalFilename().lastIndexOf(".") > 0) {
                suffix = file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf(".") + 1);
            } else {
                suffix = "temp";
            }
            if (StringUtils.isBlank(fileName) || file.getOriginalFilename() == null) {
                fileName = UUID.randomUUID().toString().replace("-", "") + "." + suffix;
            }
            String fileId = String.format("public/%s/%s/%s", storageProperties.getEnvName(), dateStr, fileName);

            putObject(file, fileId);

            return UploadRetVo.builder()
                    .url(String.format("%s/%s", removeEndSlash(storageProperties.getOss().getDomainUrl()), fileId))
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_OSS)
                    .build();
        } catch (Exception e) {
            e.printStackTrace();
            throw new ServiceException(500, "上传文件失败");
        }
    }

    /**
     * 覆盖旧 OSS 对象，保证下载地址不变。
     */
    public UploadRetVo replaceFile(MultipartFile file, String targetFileId, String targetUrl) {
        try {
            if (ossClient == null) {
                init();
            }
            if (null == file || 0 == file.getSize()) {
                throw new ServiceException(500, "文件为空");
            }

            String fileId = StringUtils.defaultIfBlank(targetFileId, extractFileIdFromUrl(targetUrl));
            if (StringUtils.isBlank(fileId)) {
                throw new ServerException(500, "无法从旧下载地址解析 OSS fileId");
            }
            fileId = normalizeFileId(fileId);

            putObject(file, fileId);

            String stableUrl = StringUtils.defaultIfBlank(removeQuery(targetUrl), String.format("%s/%s", removeEndSlash(storageProperties.getOss().getDomainUrl()), fileId));
            return UploadRetVo.builder()
                    .url(stableUrl)
                    .fileId(fileId)
                    .provider(StorageConstant.PROVIDER_OSS)
                    .build();
        } catch (ServerException | ServiceException e) {
            throw e;
        } catch (Exception e) {
            e.printStackTrace();
            throw new ServiceException(500, "替换文件失败");
        }
    }

    private void putObject(MultipartFile file, String fileId) throws Exception {
        String contentTypeFileName = StringUtils.defaultIfBlank(file.getOriginalFilename(), fileId);
        ObjectMetadata customHeaders = new ObjectMetadata();
        customHeaders.setContentType(FileUploadUtils.buildContentType(file, contentTypeFileName));
        ossClient.putObject(storageProperties.getOss().getBucketName(), fileId, file.getInputStream(), customHeaders);
    }

    public boolean deleteFile(String fileId) {

        try {
            if (ossClient == null) {
                init();
            }
            ossClient.deleteObject(storageProperties.getOss().getBucketName(), fileId);
            return true;
        } catch (Exception e) {
            e.printStackTrace();
        }
        return false;
    }

    private String extractFileIdFromUrl(String url) {
        String cleanUrl = removeQuery(url);
        if (StringUtils.isBlank(cleanUrl)) {
            return null;
        }
        cleanUrl = decode(cleanUrl).replace("\\", PATH_SEPARATOR_CHAR);

        String domainUrl = removeEndSlash(storageProperties.getOss().getDomainUrl());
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

    private SetBucketCORSRequest getCrossRequest() {

        SetBucketCORSRequest request = new SetBucketCORSRequest(storageProperties.getOss().getBucketName());
        // 跨域资源共享规则的容器，每个存储空间最多允许10条规则。
        ArrayList<SetBucketCORSRequest.CORSRule> putCorsRules = new ArrayList<SetBucketCORSRequest.CORSRule>();

        SetBucketCORSRequest.CORSRule corRule = new SetBucketCORSRequest.CORSRule();

        ArrayList<String> allowedOrigin = new ArrayList<String>();
        // 指定允许跨域请求的来源。
        allowedOrigin.add("*");
        ArrayList<String> allowedMethod = new ArrayList<String>();

        // 指定允许的跨域请求方法(GET/PUT/DELETE/POST/HEAD)。
        allowedMethod.add("GET");
        allowedMethod.add("PUT");
        allowedMethod.add("POST");
        allowedMethod.add("HEAD");
        allowedMethod.add("DELETE");

        corRule.setAllowedMethods(allowedMethod);
        corRule.setAllowedOrigins(allowedOrigin);
        // AllowedHeaders和ExposeHeaders不支持通配符。
        //        corRule.setAllowedHeaders(allowedHeader);
        //        corRule.setExposeHeaders(exposedHeader);
        // 指定浏览器对特定资源的预取（OPTIONS）请求返回结果的缓存时间，单位为秒。
        corRule.setMaxAgeSeconds(10);

        // 最多允许10条规则。
        putCorsRules.add(corRule);
        // 已存在的规则将被覆盖。
        request.setCorsRules(putCorsRules);
        return request;
    }
}
