package com.nexloko.lkl.module.hotel.controller.admin.iot.manage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceTypeRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductExportExcelVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductSaveReqVO;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotProductManagementService;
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
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * IoT 产品管理 Controller
 *
 * 提供产品分页查询、详情查询、ProductKey 查询、
 * 简单列表、新增、修改、状态修改及删除等接口。
 */
@Tag(name = "管理后台 - IoT产品兼容层")
@RestController
@RequestMapping("/iot/product")
@Validated
public class IotProductManagementController {

    @Resource
    private IotProductManagementService service;

    /**
     * 分页查询 IoT 产品
     */
    @GetMapping("/page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:query','hotel:device-model:query')")
    public CommonResult<PageResult<IotProductRespVO>> page(
            @Valid IotProductPageReqVO reqVO) {
        return success(service.getPage(reqVO));
    }

    /** 导出产品；补齐前端 ProductApi.exportProduct 对应的兼容路由。 */
    @GetMapping("/export-excel")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:export','iot:product:query','hotel:device-model:query')")
    public void exportExcel(@Valid IotProductPageReqVO reqVO, HttpServletResponse response) throws IOException {
        reqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<IotProductExportExcelVO> list = service.getPage(reqVO).getList().stream()
                .map(IotProductExportExcelVO::from)
                .collect(Collectors.toList());
        ExcelUtils.write(response, "物联网产品.xls", "产品列表", IotProductExportExcelVO.class, list);
    }

    /**
     * 获取 IoT 产品详情
     */
    @GetMapping("/get")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:query','hotel:device-model:query')")
    public CommonResult<IotProductRespVO> get(
            @RequestParam Long id) {
        return success(service.get(id));
    }

    /**
     * 根据 ProductKey 获取产品信息
     */
    @GetMapping("/get-by-key")
    public CommonResult<IotProductRespVO> getByKey(
            @RequestParam String productKey) {
        return success(service.getByKey(productKey));
    }

    /**
     * 获取 IoT 产品简单列表
     *
     * @param deviceType 设备类型，可为空
     */
    @GetMapping("/simple-list")
    public CommonResult<List<IotProductRespVO>> simpleList(
            @RequestParam(required = false) Integer deviceType) {
        return success(service.getSimpleList(deviceType));
    }

    /**
     * 获取启用的设备类型主数据。
     *
     * <p>产品表单使用该接口展示已有类型；如果用户输入的新类型不存在，
     * 会在真正保存产品时由后端事务性写入 h_device_type。</p>
     */
    @GetMapping("/device-type/simple-list")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:query','iot:product:create','iot:product:update','hotel:device-model:query','hotel:device-model:create','hotel:device-model:update')")
    public CommonResult<List<IotDeviceTypeRespVO>> deviceTypeSimpleList() {
        return success(service.getDeviceTypeSimpleList());
    }

    /**
     * 创建 IoT 产品
     */
    @PostMapping("/create")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:create','hotel:device-model:create')")
    public CommonResult<Long> create(
            @Valid @RequestBody IotProductSaveReqVO reqVO) {
        return success(service.create(reqVO));
    }

    /**
     * 更新 IoT 产品
     */
    @PutMapping("/update")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:update','hotel:device-model:update')")
    public CommonResult<Boolean> update(
            @Valid @RequestBody IotProductSaveReqVO reqVO) {
        service.update(reqVO);
        return success(true);
    }

    /**
     * 更新 IoT 产品状态
     */
    @PutMapping("/update-status")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:update','hotel:device-model:update')")
    public CommonResult<Boolean> updateStatus(
            @RequestParam Long id,
            @RequestParam Integer status) {
        service.updateStatus(id, status);
        return success(true);
    }

    /**
     * 删除 IoT 产品
     */
    @DeleteMapping("/delete")
    @PreAuthorize("@ss.hasAnyPermissions('iot:product:delete','hotel:device-model:delete')")
    public CommonResult<Boolean> delete(
            @RequestParam Long id) {
        service.delete(id);
        return success(true);
    }

}
