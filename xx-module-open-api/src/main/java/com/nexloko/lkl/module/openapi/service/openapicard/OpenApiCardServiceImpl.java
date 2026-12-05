package com.nexloko.lkl.module.openapi.service.openapicard;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.writecard.WriteCardService;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.CardInfoReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.CardInfoRespVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.CardNotifyReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.DeleteCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeBuildingCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeCardRespVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeFloorCardReqVO;
import com.nexloko.lkl.module.openapi.controller.open.card.vo.MakeRoomCardReqVO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.enums.PermissionEnum;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.CARD_RECORD_NOT_EXISTS;

@Service
public class OpenApiCardServiceImpl implements OpenApiCardService {

    @Resource
    private WriteCardService writeCardService;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private CardRecordMapper cardRecordMapper;

    @Override
    public CommonResult<MakeCardRespVO> makeRoomCard(MakeRoomCardReqVO reqVO) {
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(reqVO.getStoreId());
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

        MakeCardRespVO respVO = parseWriteCardResult(result);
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

        MakeCardRespVO respVO = parseWriteCardResult(result);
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

        MakeCardRespVO respVO = parseWriteCardResult(result);
        return CommonResult.success(respVO);
    }

    @Override
    public CommonResult<MakeCardRespVO> makeCard(MakeCardReqVO reqVO) {
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(reqVO.getStoreId());
        if (store == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_STORE_NOT_EXISTS);
        }

        GeneralCardReqVO cardReqVO = new GeneralCardReqVO();
        cardReqVO.setStoreId(reqVO.getStoreId());
        cardReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));
        cardReqVO.setCardType("全通卡");
        cardReqVO.setPermission(PermissionEnum.fromCode(reqVO.getPermission()).getWriteCardPermission());
        cardReqVO.setBuild(reqVO.getBuilding());
        cardReqVO.setFloor(reqVO.getFloor());
        cardReqVO.setValidTimeStr(reqVO.getValidTimeStr());

        JSONObject result = writeCardService.generalCard(cardReqVO);
        MakeCardRespVO respVO = parseWriteCardResult(result);
        return CommonResult.success(respVO);

    }

    @Override
    public CommonResult<Map<String, Object>> notifyCardResult(CardNotifyReqVO reqVO) {
        ProductionCardWriteResultReqVO resultReqVO = new ProductionCardWriteResultReqVO();
        resultReqVO.setStoreId(reqVO.getStoreId());
        resultReqVO.setOrderId(reqVO.getOrderId());
        resultReqVO.setRoomId(reqVO.getRoomId());
        resultReqVO.setCardNumber(reqVO.getCardNumber());
        resultReqVO.setSuccess(reqVO.getSuccess());
        resultReqVO.setFailReason(reqVO.getErrorMsg());
        resultReqVO.setLocalCode(reqVO.getLocalCode());
        resultReqVO.setLocalRaw(reqVO.getLocalRaw());

        Boolean result = writeCardService.confirmProductionCardWriteResult(resultReqVO);

        Map<String, Object> data = new HashMap<>();
        data.put("success", result);
        return CommonResult.success(data);
    }

    @Override
    public CommonResult<MakeCardRespVO> deleteCard(DeleteCardReqVO reqVO) {
        DeleteProductionCardReqVO deleteReqVO = new DeleteProductionCardReqVO();
        deleteReqVO.setStoreId(reqVO.getStoreId());
        deleteReqVO.setCardNumber(padCardNumber(reqVO.getCardNumber()));

        DeleteProductionCardRespVO result = writeCardService.deleteProductionCard(deleteReqVO);

        MakeCardRespVO respVO = new MakeCardRespVO();
        respVO.setType(result.getType());

        if (result.getData() != null) {
            List<MakeCardRespVO.SectorDataVO> sectorDataList = new ArrayList<>();
            for (com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.WriteCardSectorDataVO sectorVO : result.getData()) {
                MakeCardRespVO.SectorDataVO sectorData = new MakeCardRespVO.SectorDataVO();
                sectorData.setSector(sectorVO.getSector());
                sectorData.setSectorPwd(sectorVO.getSectorPwd());
                sectorData.setData(sectorVO.getData());
                sectorDataList.add(sectorData);
            }
            respVO.setData(sectorDataList);
        }

        return CommonResult.success(respVO);
    }

    @Override
    public CommonResult<CardInfoRespVO> getCardRecord(CardInfoReqVO reqVO) {
        if (reqVO.getStoreId() == null) {
            throw exception(ErrorCodeConstants.OPEN_API_ROOM_STORE_NOT_EXISTS);
        }

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(reqVO.getStoreId());
        if (store == null) {
            throw exception(ErrorCodeConstants.OPEN_API_ROOM_STORE_NOT_EXISTS);
        }

        String cardNumber = padCardNumber(reqVO.getCardNumber());

        CardRecordDO cardRecord = cardRecordMapper.selectLastByStoreIdAndCardNumber(
                reqVO.getStoreId(), cardNumber);

        if (cardRecord == null) {
            throw exception(CARD_RECORD_NOT_EXISTS);
        }

        CardInfoRespVO respVO = new CardInfoRespVO();
        respVO.setOrderId(cardRecord.getOrderId());
        respVO.setRoomId(cardRecord.getRoomId());
        respVO.setCardNumber(cardRecord.getCardNumber());
        respVO.setStatus(parseStatus(cardRecord.getStatus()));
        respVO.setCreateTime(cardRecord.getCreateTime());
        respVO.setValidTime(cardRecord.getValidTime());

        respVO.setCardType(parseCardType(cardRecord.getCardType()));
        respVO.setPermission(parsePermission(cardRecord.getPermission()));

        return CommonResult.success(respVO);
    }

    private String parseCardType(String cardType) {
        if (StrUtil.isBlank(cardType)) {
            return "房卡";
        }
        switch (cardType) {
            case "楼栋卡":
                return "楼栋卡";
            case "楼层卡":
                return "楼层卡";
            case "全通卡":
                return "全通卡";
            default:
                return "房卡";
        }
    }

    private String parsePermission(String permission) {
        if (StrUtil.isBlank(permission)) {
            return "普通权限";
        }
        return "应急卡".equals(permission) ? "应急权限" : "普通权限";
    }

    private String parseStatus(Integer status) {
        if (status == null) {
            return "未知";
        }
        switch (status) {
            case 0:
                return "已过期";
            case 1:
                return "生效中";
            case 2:
                return "已重制";
            case 3:
                return "已失效";
            case 4:
                return "制卡失败";
            case 5:
                return "待写卡确认";
            default:
                return "未知";
        }
    }

    private String padCardNumber(String cardNumber) {
        if (StrUtil.isBlank(cardNumber)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_CARD_NUMBER_EMPTY);
        }
        return String.format("%10s", cardNumber).replace(' ', '0');
    }

    private MakeCardRespVO parseWriteCardResult(JSONObject result) {
        MakeCardRespVO respVO = new MakeCardRespVO();

        if (result != null) {
            respVO.setType(result.getStr("type"));

            if (result.containsKey("data")) {
                JSONArray dataArray = result.getJSONArray("data");
                if (dataArray != null && !dataArray.isEmpty()) {
                    List<MakeCardRespVO.SectorDataVO> sectorDataList = new ArrayList<>();
                    for (int i = 0; i < dataArray.size(); i++) {
                        JSONObject sectorObj = dataArray.getJSONObject(i);
                        MakeCardRespVO.SectorDataVO sectorData = new MakeCardRespVO.SectorDataVO();
                        sectorData.setSector(sectorObj.getInt("sector"));

                        JSONArray dataArrayObj = sectorObj.getJSONArray("data");
                        if (dataArrayObj != null) {
                            sectorData.setData(dataArrayObj.toList(String.class));
                        }

                        sectorData.setSectorPwd(sectorObj.getStr("sector_pwd"));
                        sectorDataList.add(sectorData);
                    }
                    respVO.setData(sectorDataList);
                }
            }
        }

        return respVO;
    }
}