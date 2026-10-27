package com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 订单操作日志专用 Excel 行模型。
 * 禁止直接使用分页 VO 作为 Excel head：分页 VO 包含 List 业务时间项等复杂属性。
 */
@Data
@ExcelIgnoreUnannotated
public class OperationLogExportRespVO {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int MAX_CELL_LENGTH = 32767;

    @ExcelProperty(value = "日志ID", index = 0)
    private String id;

    @ExcelProperty(value = "门店ID", index = 1)
    private String storeId;

    @ExcelProperty(value = "关联订单ID", index = 2)
    private String orderId;

    @ExcelProperty(value = "订单编号", index = 3)
    private String orderCode;

    @ExcelProperty(value = "房号", index = 4)
    private String nickNum;

    @ExcelProperty(value = "操作人", index = 5)
    private String operatorName;

    @ExcelProperty(value = "操作类型", index = 6)
    private String operationTypeName;

    @ExcelProperty(value = "操作描述", index = 7)
    private String operationDesc;

    @ExcelProperty(value = "业务时间", index = 8)
    private String businessTimes;

    @ExcelProperty(value = "操作时间", index = 9)
    private String createTime;

    public static OperationLogExportRespVO from(OperationLogPageRespVO source) {
        OperationLogExportRespVO target = new OperationLogExportRespVO();
        target.setId(source.getId() == null ? "" : source.getId().toString());
        target.setStoreId(source.getStoreId() == null ? "" : source.getStoreId().toString());
        target.setOrderId(source.getOrderId() == null ? "" : source.getOrderId().toString());
        target.setOrderCode(safeExcelText(source.getOrderCode()));
        target.setNickNum(safeExcelText(source.getNickNum()));
        target.setOperatorName(safeExcelText(source.getOperatorName()));
        String type = source.getOperationTypeName() == null
                || source.getOperationTypeName().trim().isEmpty()
                ? source.getOperationType() : source.getOperationTypeName();
        target.setOperationTypeName(safeExcelText(type));
        target.setOperationDesc(safeExcelText(source.getOperationDesc()));
        List<String> times = new ArrayList<>();
        if (source.getBusinessTimeItems() != null) {
            for (OperationLogPageRespVO.BusinessTimeItemRespVO item : source.getBusinessTimeItems()) {
                if (item != null && item.getValue() != null && !item.getValue().isEmpty()) {
                    times.add((item.getLabel() == null ? "时间" : item.getLabel()) + "：" + item.getValue());
                }
            }
        }
        target.setBusinessTimes(safeExcelText(String.join("；", times)));
        target.setCreateTime(source.getCreateTime() == null ? "" : source.getCreateTime().format(TIME_FORMAT));
        return target;
    }

    /** 避免公式注入，同时遵守 Excel 单元格 32767 字符限制。 */
    private static String safeExcelText(String value) {
        if (value == null) {
            return "";
        }
        // 使用左侧空白剔除后的第一个字符判断，防止 	/= 等前缀绕过。
        String trimmed = value.stripLeading();
        boolean formula = !trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0;
        String escaped = formula ? "'" + value : value;
        return escaped.length() > MAX_CELL_LENGTH ? escaped.substring(0, MAX_CELL_LENGTH) : escaped;
    }
}
