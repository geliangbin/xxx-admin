package com.nexloko.lkl.module.openapi.service.openapicard;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.*;

import java.util.List;

public interface OpenApiCardService {

    CommonResult<MakeCardRespVO> makeRoomCard(MakeRoomCardReqVO reqVO);

    CommonResult<MakeCardRespVO> makeFloorCard(MakeFloorCardReqVO reqVO);

    CommonResult<MakeCardRespVO> makeBuildingCard(MakeBuildingCardReqVO reqVO);

    CommonResult<MakeCardRespVO> makeCard(MakeCardReqVO reqVO);

    CommonResult<Object> notifyCardResult(CardNotifyReqVO reqVO);

    CommonResult<Object> deleteCard(String cardNumber, Long storeId);

}