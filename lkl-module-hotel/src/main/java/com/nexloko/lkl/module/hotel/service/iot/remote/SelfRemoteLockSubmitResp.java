package com.nexloko.lkl.module.hotel.service.iot.remote;
import lombok.Data;
@Data
public class SelfRemoteLockSubmitResp {
    private String commandNo;
    private Long protocolCommandId;
    private String state;
    private String message;
}
