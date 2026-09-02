package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Builder;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class IotDeviceImportRespVO {
    private List<String> createDeviceNames;
    private List<String> updateDeviceNames;
    private Map<String, String> failureDeviceNames;
}
