package com.nexloko.lkl.module.hotel.controller.admin.iot.ota;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwarePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwareRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo.IotOtaFirmwareSaveReqVO;
import com.nexloko.lkl.module.hotel.service.iot.ota.IotOtaFirmwareCompatService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * OTA 固件兼容 Controller。
 *
 * <p>前端仍沿用 /iot/ota/firmware/*，后端统一读写 version 产品固件仓库，
 * 不再产生第二份 h_self_iot_firmware 业务数据，也不需要启用 lkl-module-iot。</p>
 */
@Tag(name = "管理后台 - 自有IoT OTA固件兼容层")
@RestController
@RequestMapping("/iot/ota/firmware")
@Validated
public class IotOtaFirmwareCompatController {

    @Resource
    private IotOtaFirmwareCompatService service;

    @GetMapping("/page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:ota-firmware:query','hotel:device:query')")
    public CommonResult<PageResult<IotOtaFirmwareRespVO>> page(@Valid IotOtaFirmwarePageReqVO reqVO) {
        return success(service.getPage(reqVO));
    }

    @GetMapping("/get")
    @PreAuthorize("@ss.hasAnyPermissions('iot:ota-firmware:query','hotel:device:query')")
    public CommonResult<IotOtaFirmwareRespVO> get(@RequestParam Long id) {
        return success(service.get(id));
    }

    @PostMapping("/create")
    @PreAuthorize("@ss.hasAnyPermissions('iot:ota-firmware:create','hotel:device:update')")
    public CommonResult<Long> create(@Valid @RequestBody IotOtaFirmwareSaveReqVO reqVO) {
        return success(service.create(reqVO));
    }

    @PutMapping("/update")
    @PreAuthorize("@ss.hasAnyPermissions('iot:ota-firmware:update','hotel:device:update')")
    public CommonResult<Boolean> update(@Valid @RequestBody IotOtaFirmwareSaveReqVO reqVO) {
        service.update(reqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@ss.hasAnyPermissions('iot:ota-firmware:delete','hotel:device:update')")
    public CommonResult<Boolean> delete(@RequestParam Long id) {
        service.delete(id);
        return success(true);
    }
}
