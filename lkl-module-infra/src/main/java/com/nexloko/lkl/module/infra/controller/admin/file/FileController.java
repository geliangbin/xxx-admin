package com.nexloko.lkl.module.infra.controller.admin.file;

import com.nexloko.lkl.framework.common.exception.ServerException;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.infra.store.StorageService;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import io.swagger.v3.oas.annotations.Operation;
import org.apache.commons.lang3.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 文件管理
 */
@RestController
@RequestMapping("/infra/file")
@Validated
public class FileController {

    @Resource
    private StorageService storageService;

    @PostMapping("/upload")
    @Operation(summary = "上传文件")
    public CommonResult<String> upload(@RequestParam("file") MultipartFile file,
                                       @RequestParam(value = "directory", required = false) String directory) {
        // 版本管理中仅 WiFi 网关继续使用固定 MinIO 对象。
        // 蓝牙网关即使传入旧 directory，也按普通文件上传，不再限制固定路径和 .bin。
        if ("gateway-firmware/wifi".equalsIgnoreCase(StringUtils.defaultString(directory))) {
            // 不允许通过普通文件上传接口绕过版本管理权限，当前 Vue3 使用下方专用端点。
            throw new ServerException(400, "WiFi 网关固件请使用专用上传接口 /infra/file/upload-gateway-firmware");
        }
        String fileName = buildFileName(file.getOriginalFilename());
        UploadRetVo retVo = storageService.uploadFile(file, fileName);
        return success(retVo.getUrl());
    }

    @PostMapping("/upload-gateway-firmware")
    @Operation(summary = "上传固定路径的 WiFi 网关固件")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:version:create','hotel:version:update')")
    public CommonResult<UploadRetVo> uploadGatewayFirmware(@RequestParam("file") MultipartFile file,
                                                            @RequestParam("slot") String slot) {
        if (!"wifi".equalsIgnoreCase(StringUtils.defaultString(slot))) {
            throw new ServerException(400, "固定网关固件上传仅保留 WiFi；蓝牙网关请使用普通文件上传");
        }
        return success(storageService.uploadFixedGatewayFirmware(file, "wifi"));
    }

    /**
     * 替换文件：覆盖旧下载地址对应的存储对象，返回的下载地址保持不变。
     *
     * <p>用于版本管理这类“下载地址已经对外提供，后续只允许替换内容、不允许换 URL”的场景。</p>
     */
    @PostMapping("/replace")
    @Operation(summary = "替换文件并保持下载地址不变")
    public CommonResult<UploadRetVo> replace(@RequestParam("file") MultipartFile file,
                                             @RequestParam(value = "url", required = false) String url,
                                             @RequestParam(value = "fileId", required = false) String fileId) {
        UploadRetVo retVo = storageService.replaceFile(file, fileId, url);
        return success(retVo);
    }

    /**
     * 酒店文件上传
     */
    @PostMapping("/uploadEx")
    @Operation(summary = "上传酒店文件")
    public CommonResult<UploadRetVo> uploadEx(@RequestParam("file") MultipartFile file,
                                              @RequestParam("hotelId") Long hotelId) {
        if (hotelId == null || hotelId <= 0) {
            throw new RuntimeException("酒店ID不能为空");
        }

        String fileName = buildFileName(file.getOriginalFilename());
        String bizDir = "store/" + hotelId;

        UploadRetVo retVo = storageService.uploadFile(file, fileName, bizDir);
        return success(retVo);
    }

    /**
     * 删除文件
     */
    @DeleteMapping("/delete")
    @Operation(summary = "删除文件")
    public CommonResult<Boolean> delete(@RequestParam("fileId") String fileId) {
        return success(storageService.deleteFile(fileId));
    }

    /**
     * 构建上传文件名
     */
    private String buildFileName(String originalFilename) {
        String suffix = "";
        if (StringUtils.isNotBlank(originalFilename) && originalFilename.contains(".")) {
            suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
        }

        String time = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        String uuid = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return time + uuid + suffix;
    }

    /**
     * 下载文件（同源代理，规避浏览器跨域导致附件无法保存为下载文件）。
     */
    @GetMapping("/download")
    @Operation(summary = "下载文件（同源代理）")
    public void download(@RequestParam("url") String url,
                         @RequestParam(value = "name", required = false) String name,
                         HttpServletResponse response) throws IOException {
        storageService.assertDownloadAllowed(url);
        String fileName = StringUtils.isNotBlank(name) ? name : extractNameFromUrl(url);
        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8.name()).replace("+", "%20");
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(60000);
        // 不跟随跳转，避免存储域名将后台下载代理重定向到未校验的主机。
        conn.setInstanceFollowRedirects(false);
        int status = conn.getResponseCode();
        if (status != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            response.sendError(status >= 400 && status <= 599 ? status : HttpServletResponse.SC_BAD_GATEWAY,
                    "存储对象下载失败");
            return;
        }
        String contentType = conn.getContentType();
        response.setContentType(StringUtils.isNotBlank(contentType) ? contentType : "application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + encodedName);
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
        try (InputStream in = conn.getInputStream(); OutputStream out = response.getOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        } catch (Exception e) {
            throw new ServerException(500, "文件下载失败");
        } finally {
            conn.disconnect();
        }
    }

    private String extractNameFromUrl(String url) {
        String clean = url;
        int q = clean.indexOf('?');
        if (q >= 0) {
            clean = clean.substring(0, q);
        }
        int s = clean.lastIndexOf('/');
        String name = s >= 0 ? clean.substring(s + 1) : clean;
        return StringUtils.isNotBlank(name) ? name : "download";
    }
}
