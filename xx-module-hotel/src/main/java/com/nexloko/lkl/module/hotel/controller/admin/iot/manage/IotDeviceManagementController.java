package com.nexloko.lkl.module.hotel.controller.admin.iot.manage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceAuthInfoRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceExportExcelVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceImportExcelVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceImportRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupUpdateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceMessagePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceMessageRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceMessageSendReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDevicePropertyRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotGatewayBindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotGatewayBindingHistoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotGatewayBindingHistoryPageReqVO;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceManagementService;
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
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * IoT 设备管理 Controller
 *
 * 提供设备查询、创建、修改、删除、分组管理、
 * 网关绑定、子设备管理、设备属性及消息管理等接口。
 */
@RestController
@RequestMapping("/iot/device")
@Validated
public class IotDeviceManagementController {

    @Resource
    private IotDeviceManagementService service;

    /**
     * 分页查询设备
     */
    @GetMapping("/page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<IotDeviceRespVO>> page(
            @Valid IotDevicePageReqVO reqVO) {
        return success(service.page(reqVO));
    }

    /**
     * 设备管理独立分页，门店筛选与顶部业务门店无关。
     *
     * <p>未传 storeId：平台角色可查看全平台设备（含未归属库存），
     * 门店角色只返回授权门店的设备；传 storeId：服务端校验授权后精确过滤。</p>
     */
    @GetMapping("/management-page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<IotDeviceRespVO>> managementPage(
            @Valid IotDevicePageReqVO reqVO) {
        return success(service.managementPage(reqVO));
    }

    /**
     * 导出设备。
     *
     * <p>前端已经固定调用 /iot/device/export-excel；原兼容 Controller 未实现该路由，
     * 请求会落入 lkl-server 的 /admin-api/iot/** 兜底，因此出现“lkl-module-iot 已禁用”。</p>
     */
    @GetMapping("/export-excel")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:export','iot:device:query','hotel:device:query')")
    public void exportExcel(@Valid IotDevicePageReqVO reqVO, HttpServletResponse response) throws IOException {
        reqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<IotDeviceExportExcelVO> list = service.page(reqVO).getList().stream()
                .map(IotDeviceExportExcelVO::from)
                .collect(Collectors.toList());
        ExcelUtils.write(response, "物联网设备.xls", "设备列表", IotDeviceExportExcelVO.class, list);
    }

    /**
     * 设备管理导出；与 /management-page 使用相同的独立门店筛选和权限规则。
     */
    @GetMapping("/management-export-excel")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:export','iot:device:query','hotel:device:query')")
    public void managementExportExcel(@Valid IotDevicePageReqVO reqVO, HttpServletResponse response) throws IOException {
        reqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<IotDeviceExportExcelVO> list = service.managementPage(reqVO).getList().stream()
                .map(IotDeviceExportExcelVO::from)
                .collect(Collectors.toList());
        ExcelUtils.write(response, "物联网设备.xls", "设备列表", IotDeviceExportExcelVO.class, list);
    }

    /** 下载设备导入模板。 */
    @GetMapping("/get-import-template")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:import','iot:device:query','hotel:device:query')")
    public void importTemplate(HttpServletResponse response) throws IOException {
        List<IotDeviceImportExcelVO> list = Arrays.asList(
                IotDeviceImportExcelVO.builder()
                        .productKey("示例ProductKey")
                        .deviceMac("AABBCCDDEEFF")
                        .deviceName("示例设备")
                        .serialNumber("SN000001")
                        .nickname("示例备注")
                        .build()
        );
        ExcelUtils.write(response, "设备导入模板.xls", "设备列表", IotDeviceImportExcelVO.class, list);
    }

    /** 导入设备。 */
    @PostMapping("/import")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:import','iot:device:create','hotel:device:create')")
    public CommonResult<IotDeviceImportRespVO> importExcel(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "updateSupport", required = false, defaultValue = "false") Boolean updateSupport)
            throws Exception {
        List<IotDeviceImportExcelVO> list = ExcelUtils.read(file, IotDeviceImportExcelVO.class);
        return success(service.importDevices(list, Boolean.TRUE.equals(updateSupport)));
    }

    /**
     * 获取设备详情
     */
    @GetMapping("/get")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<IotDeviceRespVO> get(
            @RequestParam Long id) {
        return success(service.get(id));
    }

    /**
     * 创建设备
     */
    @PostMapping("/create")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:create','hotel:device:create')")
    public CommonResult<Long> create(
            @Valid @RequestBody IotDeviceSaveReqVO reqVO) {
        return success(service.create(reqVO));
    }

    /**
     * 更新设备
     */
    @PutMapping("/update")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    public CommonResult<Boolean> update(
            @Valid @RequestBody IotDeviceSaveReqVO reqVO) {
        service.update(reqVO);
        return success(true);
    }

    /**
     * 更新设备所属分组
     */
    @PutMapping("/update-group")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    public CommonResult<Boolean> updateGroups(
            @Valid @RequestBody IotDeviceGroupUpdateReqVO reqVO) {
        service.updateGroups(reqVO);
        return success(true);
    }

    /**
     * 删除单个设备
     */
    @DeleteMapping("/delete")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:delete','hotel:device:delete')")
    public CommonResult<Boolean> delete(
            @RequestParam Long id) {
        service.delete(id);
        return success(true);
    }

    /**
     * 批量删除设备
     */
    @DeleteMapping("/delete-list")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:delete','hotel:device:delete')")
    public CommonResult<Boolean> deleteList(
            @RequestParam List<Long> ids) {
        service.deleteList(ids);
        return success(true);
    }

    /**
     * 统计指定产品下的设备数量
     */
    @GetMapping("/count")
    public CommonResult<Long> count(
            @RequestParam Long productId) {
        return success(service.count(productId));
    }

    /**
     * 获取设备简单列表
     *
     * @param deviceType 设备类型，可为空
     * @param productId  产品 ID，可为空
     */
    @GetMapping("/simple-list")
    public CommonResult<List<IotDeviceRespVO>> simpleList(
            @RequestParam(required = false) Integer deviceType,
            @RequestParam(required = false) Long productId) {
        return success(service.simple(deviceType, productId));
    }

    /**
     * 获取具有位置信息的设备列表
     */
    @GetMapping("/location-list")
    public CommonResult<List<IotDeviceRespVO>> locationList() {
        return success(service.locations());
    }

    /**
     * 获取设备认证信息
     */
    @GetMapping("/get-auth-info")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<IotDeviceAuthInfoRespVO> getAuthInfo(
            @RequestParam Long id) {
        return success(service.authInfo(id));
    }

    /**
     * 绑定设备到网关
     *
     * 用于建立网关与子设备之间的拓扑关系。
     */
    @PutMapping("/bind-gateway")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    public CommonResult<Boolean> bindGateway(
            @Valid @RequestBody IotGatewayBindReqVO reqVO) {
        service.bindGateway(reqVO);
        return success(true);
    }

    /**
     * 解除设备与网关的绑定关系
     */
    @PutMapping("/unbind-gateway")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    public CommonResult<Boolean> unbindGateway(
            @Valid @RequestBody IotGatewayBindReqVO reqVO) {
        service.unbindGateway(reqVO);
        return success(true);
    }

    /**
     * 房间管理 -> 设备统计 -> 网关 -> 门锁绑定入口。
     * 仅按授权门店和房间的当前有效绑定查出主网关，严禁依赖前端 MAC 猜 ID。
     */
    @GetMapping("/room-gateway-for-binding")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<IotDeviceRespVO> roomGatewayForBinding(
            @RequestParam Long storeId, @RequestParam Long roomId) {
        return success(service.getRoomGatewayForBinding(storeId, roomId));
    }

    /**
     * 获取指定网关下的子设备列表
     */
    @GetMapping("/sub-device-list")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<List<IotDeviceRespVO>> subDeviceList(
            @RequestParam Long gatewayId) {
        return success(service.subDevices(gatewayId));
    }

    /**
     * 查询指定网关的绑定/解绑历史。
     */
    @GetMapping("/gateway-binding-history")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<List<IotGatewayBindingHistoryRespVO>> gatewayBindingHistory(
            @RequestParam Long gatewayId) {
        return success(service.gatewayBindingHistory(gatewayId));
    }

    /**
     * 分页查询当前门店全部网关绑定/解绑记录，供“设备接入 -> 绑定记录”独立菜单使用。
     */
    @GetMapping("/gateway-binding-history-page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<IotGatewayBindingHistoryRespVO>> gatewayBindingHistoryPage(
            @Valid IotGatewayBindingHistoryPageReqVO reqVO) {
        return success(service.gatewayBindingHistoryPage(reqVO));
    }

    /**
     * 分页查询尚未绑定网关的子设备
     */
    /** 包含已绑定/待确认/不可绑定门锁的只读状态搜索，前端不再调用未绑定过滤接口。 */
    @GetMapping("/gateway-lock-search-page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<IotDeviceRespVO>> gatewayLockSearchPage(
            @Valid IotDevicePageReqVO reqVO,
            @RequestParam(value = "excludeConfirmedCurrent", defaultValue = "false") boolean excludeConfirmedCurrent) {
        // 绑定弹窗的“待绑定候选”隐藏本网关已确认门锁；其他搜索方仍能查看全部绑定状态。
        return success(service.searchGatewayLocks(reqVO, excludeConfirmedCurrent));
    }

    @GetMapping("/unbound-sub-device-page")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    public CommonResult<PageResult<IotDeviceRespVO>> unboundSubDevicePage(
            @Valid IotDevicePageReqVO reqVO) {
        return success(service.unboundSubDevices(reqVO));
    }

    /**
     * 获取设备属性最新值
     */
    @GetMapping("/property/get-latest")
    public CommonResult<List<IotDevicePropertyRespVO>> latestProperties(
            @RequestParam Long deviceId) {
        return success(service.latestProperties(deviceId));
    }

    /**
     * 获取设备属性历史记录
     *
     * @param deviceId   设备 ID
     * @param identifier 属性标识符
     * @param limit      返回数量限制，可为空
     */
    @GetMapping("/property/history-list")
    public CommonResult<List<IotDevicePropertyRespVO>> propertyHistory(
            @RequestParam Long deviceId,
            @RequestParam String identifier,
            @RequestParam(required = false) Integer limit) {
        return success(service.history(deviceId, identifier, limit));
    }

    /**
     * 分页查询设备消息
     */
    @GetMapping("/message/page")
    public CommonResult<PageResult<IotDeviceMessageRespVO>> messagePage(
            @Valid IotDeviceMessagePageReqVO reqVO) {
        return success(service.messages(reqVO));
    }

    /**
     * 分页查询设备上下行消息对
     */
    @GetMapping("/message/pair-page")
    public CommonResult<PageResult<IotDeviceMessageRespVO>> messagePairPage(
            @Valid IotDeviceMessagePageReqVO reqVO) {
        return success(service.messages(reqVO));
    }

    /**
     * 向设备发送消息
     */
    @PostMapping("/message/send")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    public CommonResult<Object> sendMessage(
            @Valid @RequestBody IotDeviceMessageSendReqVO reqVO) {
        return success(service.sendMessage(reqVO));
    }

}
