package com.nexloko.lkl.module.hotel.service.iot.remote;
import lombok.Data;
@Data
public class SelfRemoteLockSubmitResp {
    private String commandNo;
    /** 服务端从当前物理绑定解析出的真实门锁设备ID，仅用于返回关联信息。 */
    private Long lockDeviceId;
    private Long protocolCommandId;
    private String state;
    private String message;
}
