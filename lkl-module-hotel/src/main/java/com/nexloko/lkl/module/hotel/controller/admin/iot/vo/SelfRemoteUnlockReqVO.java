package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;
import lombok.Data;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
@Data
public class SelfRemoteUnlockReqVO {
    @NotNull @Positive private Long storeId;
    @NotNull @Positive private Long roomId;
    @NotNull @Positive private Long lockDeviceId;
}
