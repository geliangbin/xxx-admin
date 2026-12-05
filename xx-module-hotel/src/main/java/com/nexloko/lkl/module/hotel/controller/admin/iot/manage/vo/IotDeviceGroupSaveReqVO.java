package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data; import javax.validation.constraints.NotBlank;
@Data public class IotDeviceGroupSaveReqVO {
    private Long id;
    @NotBlank(message="分组名称不能为空")
    private String name;
    private Integer status;
    private String description;
}
