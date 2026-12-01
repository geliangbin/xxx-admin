package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;


/**
 * 卡片分析请求 VO
 */
@Schema(description = "管理后台 - 卡片分析 Request VO")
@Data
public class CardAnalysisReqVO {


    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "请选择门店")
    private Long storeId;

    @Schema(description = "卡号", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotBlank(message = "未读到卡号，请将卡片放稳后重新分析")
    private String cardNumber;

    @Schema(description = "完成读取后再次识别的卡号，用于发现取卡或换卡；旧客户端可省略")
    private String finalCardNumber;

    @Schema(description = "已确认与当前门店密码不一致的扇区，仅支持5、6")
    private java.util.List<Integer> mismatchedSectors;

    @Schema(description = "日志读取诊断原因码，由后端生成提示")
    private String logReadIssue;

    @Schema(description = "门锁刷卡日志 cmd。日志扇区读取失败时可省略")
    private String cmd;

    @Schema(description = "实体卡分析时提供卡片内容 cmd1。仅按卡号查询门店制卡记录时省略 cmd 和 cmd1")
    private String cmd1;

}
