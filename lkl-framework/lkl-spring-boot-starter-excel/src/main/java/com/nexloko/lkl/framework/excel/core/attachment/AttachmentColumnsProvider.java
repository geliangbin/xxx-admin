package com.nexloko.lkl.framework.excel.core.attachment;

import java.util.List;

/**
 * 附件列导出协议
 *
 * 导出对象实现该接口后，{@code ExcelUtils#write} 会自动把附件列表拆成
 * 「附件图片」「附件文件」两列，无需在每个 Controller 中重复处理。
 *
 * 要求实现类的附件字段命名为 attachments、attachmentImages、attachmentFiles，
 * 这样 Lombok 生成的 getter / setter 即可直接满足该接口。
 *
 * @author jack
 */
public interface AttachmentColumnsProvider {

    /**
     * 原始附件列表（图片与文件混合）
     */
    List<String> getAttachments();

    /**
     * 附件图片（导出列）
     */
    void setAttachmentImages(List<String> attachmentImages);

    /**
     * 附件文件（导出列）
     */
    void setAttachmentFiles(List<String> attachmentFiles);

}