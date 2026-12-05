package com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;

/** B端固定协议指令参数：子指令由HTTP路由确定，禁止客户端任意改写指令类型。 */
@Data
public class AppGatewayCommandReqVO {
    @NotNull(message = "storeId不能为空")
    private Long storeId;
    @NotNull(message = "gatewayDeviceId不能为空")
    private Long gatewayDeviceId;
    /** 仅F3/01使用，要求是当前网关已确认的门锁设备。 */
    private Long targetDeviceId;
    /** 协议内容HEX，不含50帧头、网关MAC、commandId、type、subType、len。 */
    private String contentHex;
    /** 仅F0/01、F0/02、F0/03接受UTF-8明文；与contentHex二选一。 */
    private String contentText;
    /** F0/05可使用slotNo+targetMac，服务端编码成1B槽位+6B MAC。 */
    @Min(1)
    @Max(42)
    private Integer slotNo;
    private String targetMac;
    /** F1/03、F2/10、F2/11必须明确设置true；仍要求登录和门店权限。 */
    private Boolean confirmHighRisk;
    /** 自动生成协议commandId，故意不接受调用方随意指定。 */
    @Min(1)
    @Max(3600)
    private Integer expireSeconds = 120;
}
