package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
 * 房间门锁日志分页查询请求 VO。
 *
 * <p>这个查询专门给入住详情页【门锁日志】Tab 使用，
 * 支持按分类、时间范围、动作模式、数据通道、执行结果、设备 MAC、上传用户、消息 ID、关键词筛选。</p>
 */
@Schema(description = "管理后台 - 房间门锁日志分页查询请求 VO")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class RoomLockLogPageReqVO extends PageParam {

    @Schema(description = "当前门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "47")
    private Long storeId;

    @Schema(description = "分类：SEND 后台下发，CALLBACK 设备回调，TIME_SYNC 对时，OPEN_LOCK 开锁，PHYSICAL 物理动作，CONFIG 配置信息，OTHER 其它")
    private String category;

    @Schema(description = "指令：A0、A4、B0、B1、B2、B3")
    private String cmd;

    @Schema(description = "动作模式：支持外开门、内开门、钥匙开门、关门成功、干接点开锁、蓝牙开锁、RCU普通/应急干接点开锁等")
    private String actionMode;

    @Schema(description = "数据通道：BACKEND_SEND 后台下发，BLUETOOTH_UPLOAD 蓝牙上传，DEVICE_CALLBACK 设备回调，BEANCOMM_SEND RCU下发，BEANCOMM_CALLBACK RCU上报，UNKNOWN 未知")
    private String dataChannel;

    @Schema(description = "平台来源：C_CLIENT C端小程序，BEANCOMM RCU网关，FACTORY_TEST 工厂测试，UNKNOWN 未知")
    private String platformSource;

    @Schema(description = "执行结果：SUCCESS 成功，FAIL 失败，UNKNOWN 未知")
    private String resultStatus;

    @Schema(description = "设备 MAC，支持模糊查询")
    private String deviceMac;

    @Schema(description = "上传用户手机号，支持模糊查询")
    private String phone;

    @Schema(description = "消息 ID，支持模糊查询")
    private String messageId;

    @Schema(description = "关键词，匹配摘要、描述、原始报文、指令")
    private String keyword;

    @Schema(description = "响应时间范围 / 后台接收时间范围")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] responseTime;

    @Schema(description = "门锁发生时间范围")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] lockEventTime;
}
