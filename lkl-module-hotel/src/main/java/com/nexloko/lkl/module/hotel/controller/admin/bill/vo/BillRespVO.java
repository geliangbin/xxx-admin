package com.nexloko.lkl.module.hotel.controller.admin.bill.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 酒店发票 Response VO")
@Data
@ExcelIgnoreUnannotated
public class BillRespVO {

    @Schema(description = "发票记录 ID")
    @ExcelProperty("发票ID")
    private Long id;

    @Schema(description = "门店 ID")
    private Long storeId;

    @Schema(description = "门店名称")
    @ExcelProperty("门店")
    private String storeName;

    @Schema(description = "门店编码")
    private String storeCode;

    @Schema(description = "处理部门 ID")
    private Long deptId;

    @Schema(description = "工单 ID")
    private Long requestId;

    @Schema(description = "聊天消息 ID")
    private Long chatId;

    @Schema(description = "订单 ID")
    private Long orderId;

    @Schema(description = "订单编号")
    @ExcelProperty("订单编号")
    private String orderCode;

    @Schema(description = "房间 ID")
    private Long roomId;

    @Schema(description = "房间名称")
    private String roomName;

    @Schema(description = "房间内部编号")
    private String roomNum;

    @Schema(description = "房号")
    @ExcelProperty("房号")
    private String roomNickNum;

    @Schema(description = "用户手机号")
    @ExcelProperty("用户手机号")
    private String phone;

    @Schema(description = "发票类型")
    @ExcelProperty("发票类型")
    private String type;

    @Schema(description = "接收邮箱")
    @ExcelProperty("接收邮箱")
    private String mail;

    @Schema(description = "发票格式")
    @ExcelProperty("发票格式")
    private String format;

    @Schema(description = "发票抬头 ID")
    private Long companyId;

    @Schema(description = "发票抬头")
    @ExcelProperty("发票抬头")
    private String companyName;

    @Schema(description = "税号")
    @ExcelProperty("税号")
    private String taxNumber;

    @Schema(description = "单位地址")
    private String companyAddress;

    @Schema(description = "单位电话")
    private String companyPhone;

    @Schema(description = "开户银行")
    private String bankName;

    @Schema(description = "银行账号")
    private String bankCardNumber;

    @Schema(description = "备注")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "状态：0=申请中，1=已开具，2=已拒绝，3=已取消")
    @ExcelProperty("状态")
    private Integer status;

    @Schema(description = "状态名称")
    @ExcelProperty("状态名称")
    private String statusName;

    @Schema(description = "发票文件地址")
    @ExcelProperty("发票文件")
    private String billFile;

    @Schema(description = "邮件状态：0=未发送，1=已发送，2=发送失败")
    private Integer emailStatus;

    @Schema(description = "邮件状态名称")
    @ExcelProperty("邮件状态")
    private String emailStatusName;

    @Schema(description = "拒绝原因")
    @ExcelProperty("拒绝原因")
    private String rejectReason;

    @Schema(description = "处理人")
    @ExcelProperty("处理人")
    private String updateBy;

    @Schema(description = "业务处理时间")
    @ExcelProperty("处理时间")
    private LocalDateTime processedTime;

    @Schema(description = "创建时间")
    @ExcelProperty("申请时间")
    private LocalDateTime createTime;

    @Schema(description = "系统更新时间")
    private LocalDateTime updateTime;
}
