package com.nexloko.lkl.module.openapi.service.openapicard;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.writecard.WriteCardMapper;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.hotel.service.writecard.WriteCardService;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.*;
import com.nexloko.lkl.module.openapi.enums.CardTypeEnum;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.enums.PermissionEnum;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OpenApiCardServiceImpl implements OpenApiCardService {

    @Resource
    private WriteCardService writeCardService;

    @Resource
    private StoreService storeService;

    @Resource
    private WriteCardMapper writeCardMapper;

    @Override
    public CommonResult<MakeCardRespVO> makeRoomCard(MakeRoomCardReqVO reqVO) {
        StoreDO store = storeService.getStore(reqVO.getStoreId());
        if (store == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_STORE_NOT_EXISTS);
        }

        ProductionCardReqVO cardReqVO = new ProductionCardReqVO();
        cardReqVO.setStoreId(reqVO.getStoreId());
        cardReqVO.setOrderId(reqVO.getOrderId());
        cardReqVO.setRoomId(reqVO.getRoomId());
        cardReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));
        cardReqVO.setCardType(PermissionEnum.fromCode(reqVO.getCardType()).getWriteCardPermission());
        cardReqVO.setBaseId(store.getBaseIdCustomer());
        if (reqVO.getValidTime() != null) {
            cardReqVO.setValidTime(reqVO.getValidTime());
        }

        JSONObject result = writeCardService.productionCard(cardReqVO);

        MakeCardRespVO respVO = parseWriteCardResult(result, reqVO.getCardType(), reqVO.getCardType());
        return CommonResult.success(respVO);
    }

    @Override
    public CommonResult<MakeCardRespVO> makeFloorCard(MakeFloorCardReqVO reqVO) {
        GeneralCardReqVO cardReqVO = new GeneralCardReqVO();
        cardReqVO.setStoreId(reqVO.getStoreId());
        cardReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));
        cardReqVO.setCardType("楼层卡");
        cardReqVO.setPermission(PermissionEnum.fromCode(reqVO.getPermission()).getWriteCardPermission());
        cardReqVO.setFloor(reqVO.getFloor());
        cardReqVO.setValidTimeStr(reqVO.getValidTimeStr());

        JSONObject result = writeCardService.generalCard(cardReqVO);

        MakeCardRespVO respVO = parseWriteCardResult(result, CardTypeEnum.FLOOR.getCode(), reqVO.getPermission());
        return CommonResult.success(respVO);
    }

    @Override
    public CommonResult<MakeCardRespVO> makeBuildingCard(MakeBuildingCardReqVO reqVO) {
        GeneralCardReqVO cardReqVO = new GeneralCardReqVO();
        cardReqVO.setStoreId(reqVO.getStoreId());
        cardReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));
        cardReqVO.setCardType("楼栋卡");
        cardReqVO.setPermission(PermissionEnum.fromCode(reqVO.getPermission()).getWriteCardPermission());
        cardReqVO.setBuild(reqVO.getBuilding());
        cardReqVO.setValidTimeStr(reqVO.getValidTimeStr());

        JSONObject result = writeCardService.generalCard(cardReqVO);

        MakeCardRespVO respVO = parseWriteCardResult(result, CardTypeEnum.BUILDING.getCode(), reqVO.getPermission());
        return CommonResult.success(respVO);
    }

    @Override
    public CommonResult<MakeCardRespVO> makeCard(MakeCardReqVO reqVO) {
        StoreDO store = storeService.getStore(reqVO.getStoreId());
        if (store == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_STORE_NOT_EXISTS);
        }

        if (reqVO.getCardType() == 0) {
            ProductionCardReqVO cardReqVO = new ProductionCardReqVO();
            cardReqVO.setStoreId(reqVO.getStoreId());
            cardReqVO.setOrderId(reqVO.getOrderId());
            cardReqVO.setRoomId(reqVO.getRoomId());
            cardReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));
            cardReqVO.setCardType(PermissionEnum.fromCode(reqVO.getPermission()).getWriteCardPermission());
            cardReqVO.setBaseId(store.getBaseIdCustomer());
            if (StrUtil.isNotBlank(reqVO.getValidTimeStr())) {
                cardReqVO.setValidTime(LocalDateTime.parse(reqVO.getValidTimeStr(), DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            }

            JSONObject result = writeCardService.productionCard(cardReqVO);
            MakeCardRespVO respVO = parseWriteCardResult(result, CardTypeEnum.ROOM.getCode(), reqVO.getPermission());
            return CommonResult.success(respVO);
        } else {
            GeneralCardReqVO cardReqVO = new GeneralCardReqVO();
            cardReqVO.setStoreId(reqVO.getStoreId());
            cardReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));
            cardReqVO.setCardType(CardTypeEnum.getWriteCardType(reqVO.getCardType()));
            cardReqVO.setPermission(PermissionEnum.fromCode(reqVO.getPermission()).getWriteCardPermission());
            cardReqVO.setBuild(reqVO.getBuilding());
            cardReqVO.setFloor(reqVO.getFloor());
            cardReqVO.setValidTimeStr(reqVO.getValidTimeStr());

            JSONObject result = writeCardService.generalCard(cardReqVO);
            MakeCardRespVO respVO = parseWriteCardResult(result, reqVO.getCardType(), reqVO.getPermission());
            return CommonResult.success(respVO);
        }
    }

    @Override
    public CommonResult<Object> notifyCardResult(CardNotifyReqVO reqVO) {
        ProductionCardWriteResultReqVO resultReqVO = new ProductionCardWriteResultReqVO();
        resultReqVO.setCardNumber(reqVO.getCardNumber());
        resultReqVO.setSuccess(reqVO.getSuccess());
        resultReqVO.setFailReason(reqVO.getErrorMsg());

        Boolean result = writeCardService.confirmProductionCardWriteResult(resultReqVO);

        Map<String, Object> data = new HashMap<>();
        data.put("cardRecordId", reqVO.getCardRecordId());
        data.put("success", result);

        return CommonResult.success(data);
    }

    @Override
    public CommonResult<Object> deleteCard(String cardNumber, Long storeId) {
        DeleteProductionCardReqVO reqVO = new DeleteProductionCardReqVO();
        reqVO.setCardNumber(padCardNumber(cardNumber));
        reqVO.setStoreId(storeId);

        DeleteProductionCardRespVO result = writeCardService.deleteProductionCard(reqVO);

        Map<String, Object> data = new HashMap<>();
        data.put("cardNumber", cardNumber);
        data.put("type", result.getType());
        data.put("sectorData", result.getData());

        return CommonResult.success(data);
    }

    private String padCardNumber(String cardNumber) {
        if (StrUtil.isBlank(cardNumber)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_CARD_NUMBER_EMPTY);
        }
        return String.format("%10s", cardNumber).replace(' ', '0');
    }

    private MakeCardRespVO parseWriteCardResult(JSONObject result, Integer cardType, Integer permission) {
        MakeCardRespVO respVO = new MakeCardRespVO();
        respVO.setCardType(cardType);
        respVO.setPermission(permission);

        if (result != null && result.containsKey("data")) {
            JSONArray dataArray = result.getJSONArray("data");
            if (dataArray != null && !dataArray.isEmpty()) {
                List<MakeCardRespVO.SectorDataVO> sectorDataList = new ArrayList<>();
                for (int i = 0; i < dataArray.size(); i++) {
                    JSONObject sectorObj = dataArray.getJSONObject(i);
                    Integer sector = sectorObj.getInt("sector");
                    JSONArray blockDataArray = sectorObj.getJSONArray("data");
                    if (blockDataArray != null) {
                        for (int j = 0; j < blockDataArray.size(); j++) {
                            MakeCardRespVO.SectorDataVO sectorData = new MakeCardRespVO.SectorDataVO();
                            sectorData.setSector(sector);
                            sectorData.setBlock(j);
                            sectorData.setData(blockDataArray.getStr(j));
                            sectorDataList.add(sectorData);
                        }
                    }
                }
                respVO.setSectorData(sectorDataList);
            }
        }

        return respVO;
    }
}