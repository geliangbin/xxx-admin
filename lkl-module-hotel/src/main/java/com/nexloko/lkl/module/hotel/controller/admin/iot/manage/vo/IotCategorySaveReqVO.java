package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data; import javax.validation.constraints.NotBlank;
@Data public class IotCategorySaveReqVO {
    private Long id;
    @NotBlank(message="分类名称不能为空")
    private String name;
    private Long parentId;
    private Integer sort;
    private Integer status;
    private String description; }
