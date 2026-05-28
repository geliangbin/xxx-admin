package com.nexloko.lkl.module.infra.controller.admin.file;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.infra.store.StorageService;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import io.swagger.v3.oas.annotations.Operation;
import org.apache.commons.lang3.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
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
    public CommonResult<String> upload(@RequestParam("file") MultipartFile file) {
        String fileName = buildFileName(file.getOriginalFilename());
        UploadRetVo retVo = storageService.uploadFile(file, fileName);
        return success(retVo.getUrl());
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
}