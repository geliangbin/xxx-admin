package com.nexloko.lkl.module.hotel.controller.admin.version;

import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionResultResponse;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.service.version.VersionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.constraints.NotBlank;
import java.util.List;

/**
 * 兼容旧项目固件升级接口。
 *
 * <p>旧项目接口：GET api/lockFirmware/list?deviceModel=xxx。</p>
 * <p>当前 lkl-admin 会自动追加 /admin-api 前缀，所以完整访问地址为：
 * GET /admin-api/api/lockFirmware/list?deviceModel=xxx。</p>
 */
@Tag(name = "兼容旧接口 - 固件版本升级")
@RestController
@RequestMapping("/api/lockFirmware")
@Validated
public class LockFirmwareCompatController {

    @Resource
    private VersionService versionService;

    @GetMapping("/list")
    @Operation(summary = "兼容旧接口 - 查询固件版本升级列表")
    @Parameter(name = "deviceModel", description = "硬件型号", required = true)
    @PermitAll
    public VersionResultResponse<List<VersionRespVO>> getVersionList(
            @RequestParam(value = "deviceModel") @NotBlank(message = "硬件型号不能为空") String deviceModel) {
        List<VersionDO> versionList = versionService.getEnabledVersionListByDeviceModel(deviceModel);
        return VersionResultResponse.success(BeanUtils.toBean(versionList, VersionRespVO.class));
    }
}
