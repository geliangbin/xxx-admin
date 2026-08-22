package com.nexloko.lkl.module.openapi.service.openapicard;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.*;

import java.util.List;
import java.util.Map;

public interface OpenApiCardService {

    CommonResult<MakeCardRespVO> makeRoomCard(MakeRoomCardReqVO reqVO);

    CommonResult<MakeCardRespVO> makeFloorCard(MakeFloorCardReqVO reqVO);

    CommonResult<MakeCardRespVO> makeBuildingCard(MakeBuildingCardReqVO reqVO);

    CommonResult<MakeCardRespVO> makeCard(MakeCardReqVO reqVO);

    CommonResult<Map<String, Object>> notifyCardResult(CardNotifyReqVO reqVO);

    CommonResult<MakeCardRespVO> deleteCard(DeleteCardReqVO reqVO);

    CommonResult<CardInfoRespVO> getCardRecord(CardInfoReqVO reqVO);
}