package com.nexloko.lkl.module.openapi.controller.open.card;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.*;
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
import java.util.List;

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
    @ApiLevel("basic")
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

    @PostMapping("/make/all")
    @Operation(summary = "通用制卡")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<MakeCardRespVO> makeCard(@RequestBody @Valid MakeCardReqVO reqVO) {
        return cardService.makeCard(reqVO);
    }

    @PostMapping("/notify")
    @Operation(summary = "制卡结果上报")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> notifyCardResult(@RequestBody @Valid CardNotifyReqVO reqVO) {
        return cardService.notifyCardResult(reqVO);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删卡")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> deleteCard(
            @Parameter(description = "卡号") @RequestParam String cardNumber,
            @Parameter(description = "门店ID") @RequestParam Long storeId) {
        return cardService.deleteCard(cardNumber, storeId);
    }

}