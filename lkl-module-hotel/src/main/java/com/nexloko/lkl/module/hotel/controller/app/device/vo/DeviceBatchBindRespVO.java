package com.nexloko.lkl.module.hotel.controller.app.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "小程序拍照识别MAC批量绑定响应")
public class DeviceBatchBindRespVO {

    @Schema(description = "成功条数")
    private Integer successCount;

    @Schema(description = "失败条数")
    private Integer failCount;

    @Schema(description = "逐条结果（与输入MAC顺序一致）")
    private List<DeviceBatchBindResultVO> results;
}
