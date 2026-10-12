package com.nexloko.lkl.module.hotel.service.iot.remote;
import lombok.Data;
@Data
public class SelfRemoteLockStatus {
    private String commandNo;
    private String state;
    private String message;
    private String deviceResultCode;
    private Long b0EventId;
}
