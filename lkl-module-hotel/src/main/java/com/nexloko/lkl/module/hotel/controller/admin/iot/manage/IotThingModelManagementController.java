package com.nexloko.lkl.module.hotel.controller.admin.iot.manage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotThingModelTslRespVO;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotThingModelManagementService;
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
 * IoT 物模型管理 Controller
 *
 * 提供物模型的分页查询、列表查询、详情查询、
 * TSL 获取、新增、修改和删除等接口。
 */
@RestController
@RequestMapping("/iot/thing-model")
@Validated
public class IotThingModelManagementController {

    @Resource
    private IotThingModelManagementService iotThingModelManagementService;

    /**
     * 分页查询物模型
     */
    @GetMapping("/page")
    public CommonResult<PageResult<IotThingModelRespVO>> page(
            @Valid IotThingModelPageReqVO reqVO) {
        return success(iotThingModelManagementService.page(reqVO));
    }

    /**
     * 查询物模型列表
     *
     * @param productId 产品 ID，可为空
     * @param type      功能类型，可为空
     */
    @GetMapping("/list")
    public CommonResult<List<IotThingModelRespVO>> list(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Integer type) {
        return success(iotThingModelManagementService.list(productId, type));
    }

    /**
     * 获取物模型详情
     */
    @GetMapping("/get")
    public CommonResult<IotThingModelRespVO> get(
            @RequestParam Long id) {
        return success(iotThingModelManagementService.get(id));
    }

    /**
     * 获取产品 TSL 物模型
     */
    @GetMapping("/get-tsl")
    public CommonResult<IotThingModelTslRespVO> tsl(
            @RequestParam Long productId) {
        return success(iotThingModelManagementService.tsl(productId));
    }

    /**
     * 创建物模型
     */
    @PostMapping("/create")
    @PreAuthorize("@ss.hasAnyPermissions('iot:thing-model:create','hotel:device-model:create')")
    public CommonResult<Long> create(
            @Valid @RequestBody IotThingModelSaveReqVO reqVO) {
        return success(iotThingModelManagementService.create(reqVO));
    }

    /**
     * 更新物模型
     */
    @PutMapping("/update")
    @PreAuthorize("@ss.hasAnyPermissions('iot:thing-model:update','hotel:device-model:update')")
    public CommonResult<Boolean> update(
            @Valid @RequestBody IotThingModelSaveReqVO reqVO) {
        iotThingModelManagementService.update(reqVO);
        return success(true);
    }

    /**
     * 删除物模型
     */
    @DeleteMapping("/delete")
    @PreAuthorize("@ss.hasAnyPermissions('iot:thing-model:delete','hotel:device-model:delete')")
    public CommonResult<Boolean> delete(
            @RequestParam Long id) {
        iotThingModelManagementService.delete(id);
        return success(true);
    }

}
