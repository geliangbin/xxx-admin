package com.nexloko.lkl.module.hotel.controller.admin.nfcscheme;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateRespVO;
import com.nexloko.lkl.module.hotel.service.nfcscheme.NfcSchemeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - NFC标签调起小程序")
@RestController
@RequestMapping("/hotel/nfc-scheme")
@Validated
public class NfcSchemeController {

    @Resource
    private NfcSchemeService nfcSchemeService;

    @Value("${wx.nfc-miniapp.model-id}")
    private String modelId;

    @PostMapping("/generate")
    @Operation(summary = "生成可写入NFC标签的微信小程序Scheme")
    @PreAuthorize("@ss.hasPermission('hotel:nfc-scheme:generate')")
    public CommonResult<NfcSchemeGenerateRespVO> generate(@Valid @RequestBody NfcSchemeGenerateReqVO reqVO) {
        return success(nfcSchemeService.generate(reqVO));
    }

    /**
     * 批量生成nfc
     * 
     * @param reqVO
     * @return
     */
    @PostMapping("/generateBatch")
    public CommonResult<List<String>> generateBatch(@Valid @RequestBody NfcSchemeGenerateReqVO reqVO) {
        reqVO.setModelId(modelId);
        List<String> snList = reqVO.getSnList();
        if (CollectionUtils.isEmpty(snList)) {
            return success(Collections.emptyList());
        }

        // 过滤空SN
        List<String> validSnList = snList.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .collect(Collectors.toList());

        if (validSnList.isEmpty()) {
            return success(Collections.emptyList());
        }

        // 并行处理
        List<CompletableFuture<String>> futures = validSnList.stream()
                .map(sn -> CompletableFuture.supplyAsync(() -> {
                    NfcSchemeGenerateReqVO singleReq = new NfcSchemeGenerateReqVO();
                    // 复制其他参数
                    singleReq.setModelId(reqVO.getModelId());
                    singleReq.setCodeMode(reqVO.getCodeMode());
                    singleReq.setEnvVersion(reqVO.getEnvVersion());
                    singleReq.setPath(reqVO.getPath());
                    singleReq.setTarget(reqVO.getTarget());
                    singleReq.setSn(sn);

                    NfcSchemeGenerateRespVO generate = nfcSchemeService.generate(singleReq);
                    if (generate != null && StringUtils.isNotBlank(generate.getOpenlink())) {
                        return generate.getOpenlink();
                    }
                    return null;
                }))
                .collect(Collectors.toList());

        // 等待所有任务完成
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        // 收集结果
        List<String> schemeList = futures.stream()
                .map(CompletableFuture::join)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toList());

        return success(schemeList);
    }
}