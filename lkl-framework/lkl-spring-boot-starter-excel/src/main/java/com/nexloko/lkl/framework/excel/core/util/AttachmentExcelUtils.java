package com.nexloko.lkl.framework.excel.core.util;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.excel.core.attachment.AttachmentColumnsProvider;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 附件列导出工具
 *
 * 把混在一起的附件 URL 按扩展名拆成「附件图片」「附件文件」两个导出列。
 *
 * @author jack
 */
public class AttachmentExcelUtils {

    /**
     * 可直接在 Excel 中打开的图片扩展名
     */
    private static final Set<String> IMAGE_EXTENSIONS = CollUtil.newHashSet("png", "jpg", "jpeg", "gif", "bmp", "webp",
            "svg");

    /**
     * 为导出对象填充附件图片、附件文件两列
     *
     * @param data 导出数据
     * @param <T>  数据类型
     */
    public static <T> void fillColumns(List<T> data) {
        if (CollUtil.isEmpty(data) || !(data.get(0) instanceof AttachmentColumnsProvider)) {
            return;
        }
        for (T item : data) {
            AttachmentColumnsProvider provider = (AttachmentColumnsProvider) item;
            List<String> attachments = provider.getAttachments();
            provider.setAttachmentImages(filterImages(attachments));
            provider.setAttachmentFiles(filterFiles(attachments));
        }
    }

    /**
     * 过滤出图片类型的附件
     */
    public static List<String> filterImages(List<String> attachments) {
        return filterByImage(attachments, true);
    }

    /**
     * 过滤出非图片类型的附件
     */
    public static List<String> filterFiles(List<String> attachments) {
        return filterByImage(attachments, false);
    }

    private static List<String> filterByImage(List<String> attachments, boolean image) {
        if (CollUtil.isEmpty(attachments)) {
            return Collections.emptyList();
        }
        return attachments.stream()
                .filter(StrUtil::isNotBlank)
                .filter(url -> IMAGE_EXTENSIONS.contains(extension(url)) == image)
                .collect(Collectors.toList());
    }

    /**
     * 获取 URL 的文件扩展名（忽略查询参数），统一转小写
     */
    private static String extension(String url) {
        String path = url.split("\\?")[0];
        int index = path.lastIndexOf('.');
        if (index < 0 || index == path.length() - 1) {
            return "";
        }
        return path.substring(index + 1).toLowerCase(Locale.ROOT);
    }

}