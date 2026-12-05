package com.nexloko.lkl.module.infra.store.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 上传结果 VO
 *
 * @author ykl
 * @since 2023/11/9
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UploadRetVo {

    /**
     * 上传完成后的文件访问地址
     */
    private String url;

    /**
     * 文件 ID
     */
    private String fileId;

    /**
     * 云存储提供者，例如：oss、minio
     */
    private String provider;

    /** 固定固件上传后的实际字节数和 MD5，供 OTA 版本记录更新。 */
    private Long size;
    private String md5;

}
