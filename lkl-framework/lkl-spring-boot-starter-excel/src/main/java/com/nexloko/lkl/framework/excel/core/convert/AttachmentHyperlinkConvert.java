package com.nexloko.lkl.framework.excel.core.convert;

import cn.hutool.core.collection.CollUtil;
import cn.idev.excel.converters.Converter;
import cn.idev.excel.enums.CellDataTypeEnum;
import cn.idev.excel.metadata.GlobalConfiguration;
import cn.idev.excel.metadata.data.HyperlinkData;
import cn.idev.excel.metadata.data.WriteCellData;
import cn.idev.excel.metadata.property.ExcelContentProperty;
import cn.idev.excel.write.metadata.style.WriteCellStyle;

import java.util.List;

/**
 * 附件超链接转换器
 *
 * 将附件 URL 列表写入单元格：单元格内展示全部链接（换行分隔），并给首个链接挂上超链接。
 * 由于 xlsx 单元格仅支持一个超链接，多个附件时只有第一个可点击，其余以文本形式展示。
 *
 * @author jack
 */
public class AttachmentHyperlinkConvert implements Converter<Object> {

    @Override
    public Class<?> supportJavaTypeKey() {
        throw new UnsupportedOperationException("暂不支持，也不需要");
    }

    @Override
    public CellDataTypeEnum supportExcelTypeKey() {
        throw new UnsupportedOperationException("暂不支持，也不需要");
    }

    @Override
    public WriteCellData<String> convertToExcelData(Object value, ExcelContentProperty contentProperty,
            GlobalConfiguration globalConfiguration) {
        if (value == null) {
            return new WriteCellData<>("");
        }
        List<String> list = (List<String>) value;
        if (CollUtil.isEmpty(list)) {
            return new WriteCellData<>("");
        }
        WriteCellData<String> cellData = new WriteCellData<>(String.join("\n", list));
        WriteCellStyle style = cellData.getOrCreateStyle();
        style.setWrapped(true);
        HyperlinkData hyperlinkData = new HyperlinkData();
        hyperlinkData.setAddress(list.get(0));
        hyperlinkData.setHyperlinkType(HyperlinkData.HyperlinkType.URL);
        cellData.setHyperlinkData(hyperlinkData);
        return cellData;
    }

}