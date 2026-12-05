package com.nexloko.lkl.module.hotel.controller.app.card;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.DeleteProductionCardRespVO;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.UpdateBaseIdReqVo;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.service.app.card.CardService;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import com.nexloko.lkl.module.hotel.service.nfcscheme.NfcSchemeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.compress.utils.Lists;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业端-卡管理")
@RestController
@RequestMapping("/hotel/card")
@Validated
@Slf4j
public class AppCardController {

    @Resource
    CardService cardService;

    @Resource
    CardRecordService cardRecordService;

    @Resource
    private NfcSchemeService nfcSchemeService;

    @Value("${wx.nfc-miniapp.model-id}")
    private String modelId;

    @GetMapping("/record/page")
    @Operation(summary = "获得酒店制卡记录分页")
    public CommonResult<PageResult<CardRecordRespVO>> getCardRecordPage(@Valid CardRecordPageReqVO pageReqVO) {
        PageResult<CardRecordDO> pageResult = cardRecordService.getCardRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CardRecordRespVO.class));
    }

    @GetMapping("/record/detail")
    @Operation(summary = "获得酒店制卡记录详情")
    public CommonResult<CardRecordRespVO> getCardRecordByCardNumber(@Parameter String storeId, @Parameter String cardNumber) {
        CardRecordDO cardRecordDO = cardRecordService.getCardRecordByCardNumber(storeId, StrUtil.padPre(cardNumber, 12, "0"));
        return success(BeanUtils.toBean(cardRecordDO, CardRecordRespVO.class));
    }


    @Operation(summary = "开卡/续卡", description = "支持制作房卡、通卡、楼层卡、楼栋卡，通过cardType和functionMode区分")
    @RequestMapping(value = "/nfc-card", method = RequestMethod.POST)
    public CommonResult<DeleteProductionCardRespVO> buildCard(@RequestBody RoomExtension roomExtension) {
        return success(cardService.buildCard(roomExtension));
    }

    @Operation(summary = "成功回调")
    @RequestMapping(value = "/nfc-back", method = RequestMethod.POST)
    public CommonResult<Boolean> cardBack(@RequestBody CardRecordDO cardRecord) {
        return success(cardService.cardCallBack(cardRecord));
    }

    @DeleteMapping("/record/delete")
    @Operation(summary = "删除制卡记录")
    public CommonResult<Boolean> deleteCardRecord(@RequestParam("id") Long id) {
        cardRecordService.deleteCardRecordNew(id);
        return success(true);
    }

    @Operation(summary = "更新基准ID", description = "根据通卡类型更新对应的基准ID（挂失卡）")
    @PostMapping("/updateBaseId")
    public CommonResult<String> updateBaseId(@RequestBody UpdateBaseIdReqVo reqVO) {
        return success(cardService.updateBaseId(reqVO.getStoreId(), reqVO.getCardType()));
    }


    @PostMapping("/nfcScheme/generate")
    public CommonResult<List<String>> generate(@Valid @RequestBody NfcSchemeGenerateReqVO reqVO) {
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