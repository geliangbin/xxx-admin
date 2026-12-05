
package com.nexloko.lkl.module.hotel.controller.admin.iot.manage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupSaveReqVO;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceGroupManagementService;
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
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * IoT 设备分组管理 Controller
 */
@RestController
@RequestMapping("/iot/device-group")
@Validated
public class IotDeviceGroupManagementController {

    @Resource
    private IotDeviceGroupManagementService s;

    /**
     * 获取设备分组分页列表
     */
    @GetMapping("/page")
    public CommonResult<PageResult<IotDeviceGroupRespVO>> page(
            @Valid IotDeviceGroupPageReqVO r) {
        return success(s.page(r));
    }

    /**
     * 获取设备分组详情
     */
    @GetMapping("/get")
    public CommonResult<IotDeviceGroupRespVO> get(
            @RequestParam Long id) {
        return success(s.get(id));
    }

    /**
     * 获取设备分组简单列表
     */
    @GetMapping("/simple-list")
    public CommonResult<List<IotDeviceGroupRespVO>> simple() {
        return success(s.simple());
    }

    /**
     * 创建设备分组
     */
    @PostMapping("/create")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device-group:create','hotel:device:create')")
    public CommonResult<Long> create(
            @Valid @RequestBody IotDeviceGroupSaveReqVO r) {
        return success(s.create(r));
    }

    /**
     * 更新设备分组
     */
    @PutMapping("/update")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device-group:update','hotel:device:update')")
    public CommonResult<Boolean> update(
            @Valid @RequestBody IotDeviceGroupSaveReqVO r) {
        s.update(r);
        return success(true);
    }

    /**
     * 删除设备分组
     */
    @DeleteMapping("/delete")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device-group:delete','hotel:device:delete')")
    public CommonResult<Boolean> delete(
            @RequestParam Long id) {
        s.delete(id);
        return success(true);
    }

}

