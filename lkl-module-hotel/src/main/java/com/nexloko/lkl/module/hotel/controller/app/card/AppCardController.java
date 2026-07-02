package com.nexloko.lkl.module.hotel.controller.app.card;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.service.app.card.CardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Map;

@Tag(name = "企业端-卡管理")
@RestController
@RequestMapping("/hotel/card")
@Validated
@Slf4j
public class AppCardController {

    @Resource
    CardService cardService;


    @Operation(summary = "开卡/续卡")
    @RequestMapping(value = "/nfc-card", method = RequestMethod.POST)
    public CommonResult<Map<String,Object>> buildCard(@RequestBody RoomExtension roomExtension) {
        return CommonResult.success(cardService.buildCard(roomExtension));
    }

    @Operation(summary = "成功回调")
    @RequestMapping(value = "/nfc-back", method = RequestMethod.POST)
    public ResponseEntity<Boolean> cardBack(@RequestBody CardRecordDO cardRecord) {
        return ResponseEntity.ok(cardService.cardCallBack(cardRecord));
    }

}
