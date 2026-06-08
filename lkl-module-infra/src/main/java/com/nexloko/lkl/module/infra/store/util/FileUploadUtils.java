package com.nexloko.lkl.module.infra.store.util;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传公共工具。
 */
public class FileUploadUtils {

    /** 单文件最大 500MB。 */
    public static final long MAX_UPLOAD_SIZE = 500L * 1024L * 1024L;

    /** APK 标准 MIME 类型。 */
    public static final String APK_CONTENT_TYPE = "application/vnd.android.package-archive";

    private FileUploadUtils() {
    }

    public static void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException(400, "上传文件不能为空");
        }
        if (file.getSize() > MAX_UPLOAD_SIZE) {
            throw new ServiceException(400, "上传文件大小不能超过 500MB");
        }
    }

    public static String getFileExtension(String fileName) {
        if (StringUtils.isBlank(fileName) || fileName.lastIndexOf('.') < 0) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
    }

    public static String buildContentType(MultipartFile file, String fileName) {
        String extension = getFileExtension(StringUtils.defaultIfBlank(fileName, file == null ? null : file.getOriginalFilename()));
        if ("apk".equals(extension)) {
            return APK_CONTENT_TYPE;
        }
        String contentType = file == null ? null : file.getContentType();
        return StringUtils.isNotBlank(contentType) ? contentType : "application/octet-stream";
    }
}
