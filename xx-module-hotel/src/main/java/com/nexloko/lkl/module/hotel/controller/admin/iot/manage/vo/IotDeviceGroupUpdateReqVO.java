package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data; import javax.validation.constraints.NotEmpty; import java.util.List;
@Data public class IotDeviceGroupUpdateReqVO {
    @NotEmpty(message="设备不能为空")
    private List<Long> ids;
    private List<Long> groupIds;
}
