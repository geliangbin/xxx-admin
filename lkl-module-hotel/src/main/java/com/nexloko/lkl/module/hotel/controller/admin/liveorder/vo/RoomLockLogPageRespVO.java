package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;


/**
 * 房间门锁日志分页响应 VO。
 */
@Schema(description = "管理后台 - 房间门锁日志分页响应 VO")
@Data
public class RoomLockLogPageRespVO {

    @Schema(description = "日志 ID，优先 MySQL 迁移 ID，兜底 Mongo _id")
    private Object id;

    @Schema(description = "MongoDB 文档 ID")
    private String mongoId;

    @Schema(description = "门店 ID")
    private Long storeId;

    @Schema(description = "房间展示号，优先 h_room.nick_num 房间别名，未维护时回退 h_room.num")
    private String roomNo;

    @Schema(description = "房间别名，优先来自 h_room.nick_num")
    private String roomAlias;

    @Schema(description = "日志原始 room 字段，用于排查老数据")
    private String logRoom;

    @Schema(description = "设备 ID")
    private Long deviceId;

    @Schema(description = "设备 MAC")
    private String deviceMac;

    @Schema(description = "上传用户")
    private String phone;

    @Schema(description = "指令")
    private String cmd;

    @Schema(description = "指令名称")
    private String cmdName;

    @Schema(description = "下发指令")
    private String sendCmd;

    @Schema(description = "消息 ID")
    private String messageId;

    @Schema(description = "日志类型：1 后台生成，2 设备回调")
    private Integer type;

    @Schema(description = "数据来源")
    private String source;

    @Schema(description = "平台来源编码：C_CLIENT、BEANCOMM、FACTORY_TEST、UNKNOWN")
    private String platformSource;

    @Schema(description = "平台来源名称")
    private String platformSourceName;

    @Schema(description = "分类编码")
    private String category;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "动作模式编码")
    private String actionMode;

    @Schema(description = "动作模式名称（兼容字段，仅代表 B1/B5 物理动作）")
    private String actionModeName;

    @Schema(description = "物理动作模式枚举，仅 B1/B5 有值")
    private String physicalActionMode;

    @Schema(description = "物理动作协议码，仅 B1/B5 有值，例如 01、04、FF")
    private String physicalActionCode;

    @Schema(description = "物理动作名称，仅 B1/B5 有值")
    private String physicalActionModeName;

    @Schema(description = "操作模式枚举；B1/B5 为操作模式，A1/A2/A4 为功能模式")
    private String operationMode;

    @Schema(description = "操作模式/功能模式协议码")
    private String operationModeCode;

    @Schema(description = "操作模式/功能模式名称")
    private String operationModeName;

    @Schema(description = "B0 数据来源码，例如 C0、C9")
    private String dataSourceCode;

    @Schema(description = "B0 数据来源名称")
    private String dataSourceName;

    @Schema(description = "数据通道编码")
    private String dataChannel;

    @Schema(description = "数据通道名称")
    private String dataChannelName;

    @Schema(description = "协议执行结果码，例如 01、E4、F7")
    private String executeResultCode;

    @Schema(description = "协议执行结果精确名称")
    private String executeResultName;

    @Schema(description = "执行结果状态：SUCCESS、FAIL、PENDING、NOT_APPLICABLE、UNKNOWN")
    private String resultStatus;

    @Schema(description = "执行结果名称")
    private String resultStatusName;

    @Schema(description = "Element Plus 标签类型")
    private String resultTagType;

    @Schema(description = "一句话摘要")
    private String summary;

    @Schema(description = "完整描述")
    private String detailText;

    @Schema(description = "原始报文")
    private String rawData;

    @Schema(description = "contentStr")
    private String contentStr;

    @Schema(description = "content")
    private String content;

    @Schema(description = "description")
    private String description;

    @Schema(description = "执行结果原始字段")
    private String executeResult;

    @Schema(description = "店标识，已由后端脱敏")
    private String storeCode;

    @Schema(description = "响应时间 / 后台接收时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime responseTime;

    @Schema(description = "门锁发生时间，由门锁回包 UTC 时间解析得到")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime lockEventTime;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    private LocalDateTime createTime;
}
