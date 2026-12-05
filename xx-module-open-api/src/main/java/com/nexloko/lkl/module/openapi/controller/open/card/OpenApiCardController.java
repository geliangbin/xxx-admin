package com.nexloko.lkl.module.openapi.controller.open.card;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.CardInfoReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.CardInfoRespVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.CardNotifyReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.DeleteCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeBuildingCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeCardRespVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeFloorCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeRoomCardReqVO;
import com.nexloko.lkl.module.openapi.framework.permission.annotation.ApiLevel;
import com.nexloko.lkl.module.openapi.framework.signature.annotation.OpenApiSignature;
import com.nexloko.lkl.module.openapi.service.openapicard.OpenApiCardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import java.util.Map;

@Tag(name = "第三方API - 制卡功能")
@RestController
@RequestMapping("/open-api/v1/card")
@Validated
@PermitAll
public class OpenApiCardController {

    @Resource
    private OpenApiCardService cardService;

    @PostMapping("/make-room")
    @Operation(summary = "制作房卡")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<MakeCardRespVO> makeRoomCard(@RequestBody @Valid MakeRoomCardReqVO reqVO) {
        return cardService.makeRoomCard(reqVO);
    }

    @PostMapping("/make-floor")
    @Operation(summary = "制作楼层卡")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<MakeCardRespVO> makeFloorCard(@RequestBody @Valid MakeFloorCardReqVO reqVO) {
        return cardService.makeFloorCard(reqVO);
    }

    @PostMapping("/make-building")
    @Operation(summary = "制作楼栋卡")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<MakeCardRespVO> makeBuildingCard(@RequestBody @Valid MakeBuildingCardReqVO reqVO) {
        return cardService.makeBuildingCard(reqVO);
    }

    @PostMapping("/make-all")
    @Operation(summary = "全通用制卡")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<MakeCardRespVO> makeCard(@RequestBody @Valid MakeCardReqVO reqVO) {
        return cardService.makeCard(reqVO);
    }

    @PostMapping("/notify")
    @Operation(summary = "制卡结果上报")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Map<String, Object>> notifyCardResult(@RequestBody @Valid CardNotifyReqVO reqVO) {
        return cardService.notifyCardResult(reqVO);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删卡")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<MakeCardRespVO> deleteCard(@RequestBody @Valid DeleteCardReqVO reqVO) {
        return cardService.deleteCard(reqVO);
    }

    @GetMapping("/info")
    @Operation(summary = "读卡信息")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<CardInfoRespVO> cardInfo(@ModelAttribute @Valid CardInfoReqVO reqVO) {
        return cardService.getCardRecord(reqVO);
    }
}