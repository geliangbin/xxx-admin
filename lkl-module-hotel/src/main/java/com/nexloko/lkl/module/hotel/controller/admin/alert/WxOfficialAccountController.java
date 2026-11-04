package com.nexloko.lkl.module.hotel.controller.admin.alert;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindQrCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindQrRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindUserRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxManualBindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxMockScanReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxUserBindPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxUserBindRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import me.chanjar.weixin.common.error.WxErrorException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 微信服务号关注绑定")
@RestController
@RequestMapping("/hotel/wx-official-account")
@Validated
public class WxOfficialAccountController {

    @Resource
    private WxOfficialAccountService wxOfficialAccountService;

    @Resource
    private UserAdministrationScope administrationScope;
    @Resource
    private com.nexloko.lkl.module.hotel.service.alert.FlyRoomAccessGuard flyRoomAccessGuard;

    @PostMapping("/bind-qrcode/create")
    @Operation(summary = "生成微信服务号关注/绑定二维码")
    @PreAuthorize("@ss.hasPermission('hotel:wx-bind:create')")
    public CommonResult<WxBindQrRespVO> createBindQrCode(@Valid @RequestBody WxBindQrCreateReqVO reqVO) throws WxErrorException {
        WxBindQrCodeDO qrCode = wxOfficialAccountService.createBindQrCode(reqVO);
        return success(BeanUtils.toBean(qrCode, WxBindQrRespVO.class));
    }


    @GetMapping("/bind-user/list")
    @Operation(summary = "获得当前门店可绑定微信服务号的后台用户")
    @PreAuthorize("@ss.hasPermission('hotel:wx-bind:query') || @ss.hasPermission('hotel:wx-bind:create')")
    public CommonResult<List<WxBindUserRespVO>> getBindableUsers(@RequestParam("storeId") Long storeId,
                                                                  @RequestParam(value = "keyword", required = false) String keyword) {
        return success(wxOfficialAccountService.getBindableUsers(storeId, keyword));
    }

    @GetMapping("/user-bind/page")
    @Operation(summary = "获得微信服务号绑定用户分页")
    @PreAuthorize("@ss.hasPermission('hotel:wx-bind:query')")
    public CommonResult<PageResult<WxUserBindRespVO>> getUserBindPage(@Valid WxUserBindPageReqVO reqVO) {
        PageResult<WxUserBindDO> pageResult = wxOfficialAccountService.getUserBindPage(reqVO);
        return success(BeanUtils.toBean(pageResult, WxUserBindRespVO.class));
    }


    @PostMapping("/mock-scan")
    @Operation(summary = "Postman测试：模拟微信服务号扫码/关注回调")
    @PreAuthorize("@ss.hasPermission('hotel:wx-bind:create')")
    public CommonResult<WxUserBindRespVO> mockScan(@Valid @RequestBody WxMockScanReqVO reqVO) {
        WxUserBindDO bind = wxOfficialAccountService.simulateScan(reqVO);
        return success(BeanUtils.toBean(bind, WxUserBindRespVO.class));
    }

    @PostMapping("/manual-bind")
    @Operation(summary = "手工绑定 openid 与门店/手机号")
    @PreAuthorize("@ss.hasPermission('hotel:wx-bind:create')")
    public CommonResult<Long> manualBind(@Valid @RequestBody WxManualBindReqVO reqVO) {
        return success(wxOfficialAccountService.manualBind(reqVO));
    }

    @PostMapping("/sync-user-stores")
    @Operation(summary = "按后台用户最新授权同步微信服务号多店绑定")
    @PreAuthorize("@ss.hasPermission('hotel:wx-bind:create')")
    public CommonResult<Integer> syncUserStores(@RequestParam("userId") Long userId) {
        flyRoomAccessGuard.assertBindingAdministrator();
        if (java.util.Objects.equals(com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId(), userId)) {
            administrationScope.assertReadable(userId);
        } else {
            administrationScope.assertManageable(userId);
        }
        return success(wxOfficialAccountService.syncUserStoreBindings(userId));
    }

}
