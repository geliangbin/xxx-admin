package com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.Collection;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 酒店制卡记录分页 Request VO")
@Data
public class CardRecordPageReqVO extends PageParam {

    @Schema(description = "酒店id", example = "10845")
    private Long storeId;

    @Schema(description = "入住单ID", example = "16955")
    private Long orderId;

    @Schema(description = "完整订单号或入住单ID，精确匹配", example = "DD202606110001")
    private String orderKeyword;

    @Schema(hidden = true)
    private Collection<Long> orderIds;

    @Schema(description = "房间ID", example = "23340")
    private Long roomId;

    @Schema(description = "完整房间号，精确匹配 nickNum/num/name", example = "801")
    private String roomNo;

    @Schema(hidden = true)
    private Collection<Long> roomIds;

    @Schema(description = "完整卡号，精确匹配")
    private String cardNumber;

    @Schema(description = "发卡来源（B端NFC制卡/C端小程序制卡/写卡器发卡；历史手机NFC制卡/nfc按备注兼容拆分）", example = "C端小程序制卡")
    private String type;

    /**
     * 新版时间参数全部拆成开始、结束两个普通参数。
     *
     * 原因：GET 请求中的数组参数会被 qs 序列化成 validTime[0]/validTime[1]，
     * 不同网关、Spring 参数绑定器或代理层对该写法的兼容性不完全一致，容易只绑定到一个值。
     * 拆成标量参数后，前后端含义固定，不会出现“页面选了一个范围，后端只收到一个时间点”的问题。
     */
    @Schema(description = "有效时间开始，包含该时间点")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime validTimeStart;

    @Schema(description = "有效时间结束，包含该秒")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime validTimeEnd;

    @Schema(description = "操作时间开始，包含该时间点")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime createTimeStart;

    @Schema(description = "操作时间结束，包含该秒")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime createTimeEnd;

    /**
     * 兼容旧版前端。新版前端不再发送数组参数。
     */
    @Deprecated
    @Schema(description = "旧版有效时间范围参数，仅兼容历史调用", hidden = true)
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] validTime;

    /**
     * 兼容旧版前端。新版前端不再发送数组参数。
     */
    @Deprecated
    @Schema(description = "旧版操作时间范围参数，仅兼容历史调用", hidden = true)
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "基ID", example = "12927")
    private String baseId;

    @Schema(description = "命令")
    private String cmd;

    @Schema(description = "状态（0=已过期，1=生效中，2=已重制，3=已失效，4=制卡失败，5=待写卡确认）", example = "1")
    private Integer status;

    @Schema(description = "更新人，兼容旧查询字段")
    private String updater;

    @Schema(description = "完整操作人账号，精确匹配创建人或更新人")
    private String operator;

    @Schema(description = "卡类型（制作房卡、楼层卡、楼栋卡、通卡/全通卡、离线制客房卡、多卡开门、临时制卡）", example = "制作房卡")
    private String cardType;

    @Schema(description = "卡内容（json格式），仅保留给历史接口兼容，列表页面不展示")
    private String cardContent;

    @Schema(description = "开门权限（普通卡/应急卡）")
    private String permission;

    @Schema(description = "备注，精确匹配")
    private String remark;

    @Schema(description = "楼层数组")
    private String floorArr;

    @Schema(description = "楼栋数组")
    private String buildArr;

    //b端小程序排除房卡获取制卡列表
    @Schema(description = "排除房卡")
    private boolean excludeRoom;

}
