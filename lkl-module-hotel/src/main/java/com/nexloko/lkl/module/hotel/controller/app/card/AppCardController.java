package com.nexloko.lkl.module.hotel.controller.app.card;

import com.alibaba.fastjson.JSON;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.NfcCardRespVO;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.service.app.card.CardService;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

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

    @GetMapping("/record/page")
    @Operation(summary = "获得酒店制卡记录分页")
    public CommonResult<PageResult<CardRecordRespVO>> getCardRecordPage(@Valid CardRecordPageReqVO pageReqVO) {
        PageResult<CardRecordDO> pageResult = cardRecordService.getCardRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CardRecordRespVO.class));
    }


    @Operation(summary = "开卡/续卡", description = "支持制作房卡、通卡、楼层卡、楼栋卡，通过cardType和functionMode区分")
    @RequestMapping(value = "/nfc-card", method = RequestMethod.POST)
    public CommonResult<NfcCardRespVO> buildCard(@RequestBody RoomExtension roomExtension) {
        Map<String, Object> result = cardService.buildCard(roomExtension);

        String cmd = (String) result.get("cmd");
        String commandPrefix = cmd != null && cmd.length() >= 2 ? cmd.substring(0, 2) : null;
        
        Object cardObj = result.get("card");
        Map<String, Object> extendMap = new HashMap<>();
        extendMap.put("sector", result.get("sector"));
        extendMap.put("sectorPassword", result.get("sectorPassword"));

        if (cardObj instanceof CardRecordDO) {
            CardRecordDO card = (CardRecordDO) cardObj;
            extendMap.put("cardNumber", card.getCardNumber());
            extendMap.put("validTime", card.getValidTime());
            extendMap.put("baseId", card.getBaseId());
            extendMap.put("storeId", card.getStoreId());
            extendMap.put("cardType", card.getCardType());
            extendMap.put("permission", card.getPermission());
        } else if (cardObj instanceof Map) {
            Map<?, ?> cardMap = (Map<?, ?>) cardObj;
            extendMap.put("cardNumber", cardMap.get("cardNumber"));
            extendMap.put("validTime", cardMap.get("validTime"));
            extendMap.put("baseId", cardMap.get("baseId"));
            extendMap.put("storeId", cardMap.get("storeId"));
            extendMap.put("cardType", cardMap.get("cardType"));
            extendMap.put("permission", cardMap.get("permission"));
        }

        NfcCardRespVO respVO = NfcCardRespVO.builder()
                .command(commandPrefix)
                .data(cmd)
                .extend(extendMap)
                .build();

        return success(respVO);
    }

    @Operation(summary = "成功回调")
    @RequestMapping(value = "/nfc-back", method = RequestMethod.POST)
    public ResponseEntity<Boolean> cardBack(@RequestBody CardRecordDO cardRecord) {
        return ResponseEntity.ok(cardService.cardCallBack(cardRecord));
    }

}