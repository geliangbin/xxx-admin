package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import com.nexloko.lkl.framework.common.util.date.DateUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 兼容旧固件版本接口返回结构。
 *
 * <p>旧接口返回字段为：code、message、result、type、extras、time，
 * 这里保留同样的 JSON 字段，避免旧设备端/旧前端调用方改解析逻辑。</p>
 *
 * @param <T> result 数据类型
 */
@Schema(description = "旧接口兼容返回结果")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VersionResultResponse<T> {

    @Schema(description = "状态码", example = "200")
    private Integer code;

    @Schema(description = "提示信息", example = "")
    private String message;

    @Schema(description = "返回数据")
    private T result;

    @Schema(description = "返回类型", example = "success")
    private String type;

    @Schema(description = "扩展信息")
    private Object extras;

    @Schema(description = "响应时间", example = "2026-07-01 16:30:00")
    private String time;

    public static <T> VersionResultResponse<T> success(T result) {
        return new VersionResultResponse<>(200, "", result, "success", null, nowTime());
    }

    private static String nowTime() {
        return DateUtils.parseDateToStr(DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND, DateUtils.getNowDate());
    }
}
