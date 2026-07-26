package com.nexloko.lkl.module.hotel.controller.admin.nfcscheme;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateRespVO;
import com.nexloko.lkl.module.hotel.service.nfcscheme.NfcSchemeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - NFC标签调起小程序")
@RestController
@RequestMapping("/hotel/nfc-scheme")
@Validated
public class NfcSchemeController {

    @Resource
    private NfcSchemeService nfcSchemeService;

    @PostMapping("/generate")
    @Operation(summary = "生成可写入NFC标签的微信小程序Scheme")
    @PreAuthorize("@ss.hasPermission('hotel:nfc-scheme:generate')")
    public CommonResult<NfcSchemeGenerateRespVO> generate(@Valid @RequestBody NfcSchemeGenerateReqVO reqVO) {
        return success(nfcSchemeService.generate(reqVO));
    }
}
