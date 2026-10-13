package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * 自有门锁开锁参数：业务服务统一校验参数并抛远程开锁专用错误码。
 * 不在此使用 Bean Validation 的通用 400 异常覆盖业务错误码。
 */
@Data
public class SelfRemoteUnlockReqVO {
    private Long storeId;
    private Long roomId;
    private Long lockDeviceId;
}
