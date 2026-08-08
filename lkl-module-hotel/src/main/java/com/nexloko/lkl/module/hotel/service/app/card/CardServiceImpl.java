package com.nexloko.lkl.module.hotel.service.app.card;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.DeleteProductionCardRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.WriteCardSectorDataVO;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.roomextension.RoomExtensionService;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import com.nexloko.lkl.module.hotel.util.ProtocolBitNumberUtils;
import com.nexloko.lkl.module.system.dal.redis.oauth2.OAuth2AccessTokenRedisDAO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;


/**
 * 楼层 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
@Slf4j
public class CardServiceImpl implements CardService {

    @Resource
    private OAuth2AccessTokenRedisDAO oAuth2AccessTokenRedisDAO;

    /** 同一张卡同一订单开卡请求，2 秒内只允许处理一次。 */
    private static final long CARD_REPEAT_INTERVAL_MS = 2000L;

    private static final ConcurrentHashMap<String, Long> CARD_REQUEST_LOCK = new ConcurrentHashMap<String, Long>();


    @Resource
    private CardRecordMapper cardRecordMapper;

    @Resource
    private RoomExtensionService roomExtensionService;

    @Resource
    private LiveOrderService liveOrderService;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private RoomExtensionMapper roomExtensionMapper;

    @Resource
    private RoomService roomService;

    @Resource
    private StoreService storeService;

    @Resource
    private RoomDeviceBindService roomDeviceBindService;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private CardRecordService cardRecordService;


    @Override
    public DeleteProductionCardRespVO buildCard(RoomExtension roomExtension) {
        long startTime = System.currentTimeMillis();
        String traceId = buildTraceId("NEW-CARD");
        log.info("====================【开卡接口开始 traceId={}】====================", traceId);

        try {
            log.info("[开卡][{}] 原始入参 extension={}", traceId, JSON.toJSONString(roomExtension));

            if (roomExtension == null) {
                log.warn("[开卡][{}] 请求参数为空", traceId);
                throw exception(PRODUCTION_CARD_REQ_EMPTY);
            }

            Long id = roomExtension.getId();
            Long requestOrderId = roomExtension.getOrderId();
            String submitPhone = trimToNull(roomExtension.getSubmitPhone());
            Long roomId = roomExtension.getRoomId();
            Long storeId = roomExtension.getStoreId();
            String rawCardNumber = roomExtension.getCardNumber();
            String cardType = trimToNull(roomExtension.getCardType());
            String functionMode = trimToNull(roomExtension.getFunctionMode());
            String building = trimToNull(roomExtension.getBuilding());
            String floor = trimToNull(roomExtension.getFloor());
            String reqBaseId = trimToNull(roomExtension.getBaseId());
            Integer validSeconds = roomExtension.getValidSeconds();
            String reqSector = trimToNull(roomExtension.getSector());

            boolean isRoomCard = cardType == null || "ROOM_CARD".equals(cardType);
            boolean isFloorCard = "FLOOR_CARD".equals(cardType);
            boolean isBuildingCard = "BUILDING_CARD".equals(cardType);
            boolean isMasterCard = "MASTER_CARD".equals(cardType);

            String fullCardNumber = normalizeFullCardNumber(rawCardNumber);
            List<String> cardNumbers = buildCardNumberCandidates(rawCardNumber);

            log.info("[开卡][{}] 解析入参 id={}, submitPhone={}, orderId={}, roomId={}, storeId={}, rawCardNumber={}, fullCardNumber={}, cardNumbers={}, cardType={}, functionMode={}",
                    traceId, id, submitPhone, requestOrderId, roomId, storeId, rawCardNumber, fullCardNumber, cardNumbers, cardType, functionMode);

            if (storeId == null) {
                log.warn("[开卡][{}] 参数错误：storeId为空，id={}, orderId={}, roomId={}, rawCardNumber={}",
                        traceId, id, requestOrderId, roomId, rawCardNumber);
                throw exception(CHAT_SEND_STORE_ID_EMPTY);
            }
            if (fullCardNumber == null || cardNumbers.isEmpty()) {
                log.warn("[开卡][{}] 参数错误：cardNumber为空或格式错误，id={}, orderId={}, roomId={}, storeId={}, rawCardNumber={}",
                        traceId, id, requestOrderId, roomId, storeId, rawCardNumber);
                throw exception(PRODUCTION_CARD_CARD_NUMBER_EMPTY_ERROR);
            }

            if (isRoomCard) {
                if (roomId == null) {
                    log.warn("[开卡][{}] 参数错误：房卡roomId为空，id={}, orderId={}, storeId={}, rawCardNumber={}",
                            traceId, id, requestOrderId, storeId, rawCardNumber);
                    throw exception(PRODUCTION_CARD_ROOM_ID_REQUIRED);
                }
                if (requestOrderId == null) {
                    log.warn("[开卡][{}] 参数错误：房卡id和orderId都为空，无法定位开卡/制卡上下文。roomId={}, storeId={}, cardNumber={}",
                            traceId, roomId, storeId, fullCardNumber);
                    throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
                }
            }

            String repeatKey = "new_card:" + storeId + ":" + roomId + ":" + String.valueOf(id) + ":" + String.valueOf(requestOrderId) + ":" + fullCardNumber;
            long now = System.currentTimeMillis();
            Long lastTime = CARD_REQUEST_LOCK.get(repeatKey);
            if (lastTime != null && now - lastTime < CARD_REPEAT_INTERVAL_MS) {
                log.warn("[开卡][{}] 检测到短时间重复请求，已拦截。repeatKey={}, intervalMs={}", traceId, repeatKey, now - lastTime);
                throw exception(OPER_REPLAY_REQUIRED);
            }
            CARD_REQUEST_LOCK.put(repeatKey, now);
            cleanExtensionCardRequestLock(now);

            RoomExtension roomExtension1 = null;
            if (isRoomCard) {
                roomExtension1 = findRoomExtensionForCard(id, storeId, roomId, requestOrderId, submitPhone);
                if (roomExtension1 == null) {
                    log.warn("[开卡][{}] 未查询到续住申请，准备按无申请模式制卡/开卡。id={}, storeId={}, roomId={}, orderId={}, submitPhone={}, cardNumbers={}",
                            traceId, id, storeId, roomId, requestOrderId, submitPhone, cardNumbers);
                    roomExtension1 = buildDirectCardContext(traceId, roomExtension, storeId, roomId, requestOrderId, submitPhone);
                    if (roomExtension1 == null) {
                        log.warn("[开卡][{}] 无申请模式上下文构建失败，orderId={}, roomId={}, storeId={}, extendStayTime={}, cardNumbers={}",
                                traceId, requestOrderId, roomId, storeId, roomExtension.getExtendStayTime(), cardNumbers);
                        throw exception(ROOM_CONTINUE_NOT_EXISTS);
                    }
                }
            } else {
                roomExtension1 = buildUniversalCardContext(traceId, roomExtension, storeId, roomId, requestOrderId);
            }

            boolean directCardWithoutApply = roomExtension1 == null || roomExtension1.getId() == null;
            log.info("[开卡][{}] 开卡/制卡上下文准备完成 mode={}, extensionId={}, type={}, status={}, orderId={}, roomId={}, storeId={}, submitPhone={}, extendStayTime={}",
                    traceId, directCardWithoutApply ? "NO_EXTENSION_APPLY" : "EXTENSION_APPLY", roomExtension1 != null ? roomExtension1.getId() : null, roomExtension1 != null ? roomExtension1.getType() : null, roomExtension1 != null ? roomExtension1.getStatus() : null, roomExtension1 != null ? roomExtension1.getOrderId() : null,
                    roomExtension1 != null ? roomExtension1.getRoomId() : null, roomExtension1 != null ? roomExtension1.getStoreId() : null, roomExtension1 != null ? roomExtension1.getSubmitPhone() : null, roomExtension1 != null ? roomExtension1.getExtendStayTime() : null);

            if (isRoomCard) {
                validateExtensionForWriteCard(traceId, roomExtension1, roomId, storeId);
            }

            Long actualOrderId = roomExtension1 != null ? roomExtension1.getOrderId() : requestOrderId;
            Long actualRoomId = roomExtension1 != null ? roomExtension1.getRoomId() : roomId;

            Integer issuedCount = isRoomCard ? cardRecordMapper.countByOrderRoomAndCardNumbers(
                    actualOrderId, actualRoomId, cardNumbers) : null;
            boolean existingOrderCard = issuedCount != null && issuedCount > 0;
            String cardWriteMode = existingOrderCard ? "RENEW_CARD" : "NEW_CARD";
            log.info("[开卡][{}] 原卡记录校验结果 issuedCount={}, cardWriteMode={}, orderId={}, roomId={}, cardNumbers={}",
                    traceId, issuedCount, cardWriteMode, actualOrderId, actualRoomId, cardNumbers);
            if (!existingOrderCard && isRoomCard) {
                log.warn("[开卡][{}] 当前卡号没有该订单/房间的历史制卡记录，本次按新卡制卡处理，不再强制要求先申请续房。orderId={}, roomId={}, cardNumbers={}",
                        traceId, actualOrderId, actualRoomId, cardNumbers);
            }

            Date validTime = determineValidTime(roomExtension1, validSeconds);
            String dateTime = formatDateTime(validTime);
            Integer alreadyRenewCount = isRoomCard ? cardRecordMapper.countByOrderRoomCardNumbersAndValidTime(
                    actualOrderId, actualRoomId, cardNumbers, dateTime) : null;
            boolean sameValidCardRecordExists = alreadyRenewCount != null && alreadyRenewCount > 0;
            if (sameValidCardRecordExists) {
                cardWriteMode = "REWRITE_CARD";
            }
            log.info("[开卡][{}] 同有效期制卡记录校验 alreadyRenewCount={}, allowRewrite=true, cardWriteMode={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                    traceId, alreadyRenewCount, cardWriteMode, actualOrderId, actualRoomId, cardNumbers, dateTime);
            if (sameValidCardRecordExists) {
                log.warn("[开卡][{}] 当前卡片已存在该有效期写卡记录，本次仍允许重复生成写卡指令并重新写入实体卡；回调阶段刷新已存在制卡记录的操作时间、cmd、baseId、状态等信息。orderId={}, roomId={}, cardNumbers={}, validTime={}",
                        traceId, actualOrderId, actualRoomId, cardNumbers, dateTime);
            }

            StoreDO store = storeService.getStore(storeId);
            if (store == null) {
                log.warn("[开卡][{}] 门店不存在，storeId={}", traceId, storeId);
                throw exception(STORE_NOT_EXISTS);
            }
            String hotelUuid = normalizeHex(store.getCode());
            if (hotelUuid == null) {
                log.warn("[开卡][{}] 门店code为空或不是HEX，storeId={}, rawCode={}", traceId, store.getId(), store.getCode());
                throw exception(ROOM_CODE_NOT_EXISTS_OR_ERROR);
            }

            String actualFunctionMode = determineFunctionMode(cardType, functionMode);

            if (reqBaseId != null || reqSector != null) {
                log.info("[开卡][{}] 前端传入 baseId/sector 已忽略，统一使用后端门店写卡配置。storeId={}, reqBaseId={}, reqSector={}",
                        traceId, store.getId(), reqBaseId, reqSector);
            }

            String actualBaseId = resolveBaseIdForCard(traceId, store, cardType, isRoomCard, isFloorCard, isBuildingCard, isMasterCard);
            Integer cardSector = CardWriteConfigUtil.resolveCardSector(store);
            String sectorPassword = CardWriteConfigUtil.resolveCardSectorPwd(store);

            BuildingFloorMaskPair buildingFloorMask = resolveBuildingFloorMaskForCard(
                    traceId,
                    storeId,
                    roomId,
                    cardType,
                    building,
                    floor,
                    isRoomCard,
                    isFloorCard,
                    isBuildingCard,
                    isMasterCard
            );
            String buildingHex = buildingFloorMask.getBuildingHex();
            String floorHex = buildingFloorMask.getFloorHex();

            RoomDO room = null;
            RoomDeviceBindDO mainLockBind = null;
            String macValue;
            if (isRoomCard) {
                room = roomService.getRoom(actualRoomId, storeId);
                if (room == null) {
                    log.warn("[开卡][{}] 房间不存在，roomId={}, storeId={}", traceId, actualRoomId, storeId);
                    throw exception(ROOM_NOT_EXISTS);
                }

                mainLockBind = getActiveMainLockBindByRoomId(actualRoomId, storeId);
                if (mainLockBind == null || trimToNull(mainLockBind.getDeviceMac()) == null) {
                    log.warn("[开卡][{}] 房间未绑定主门锁，roomId={}, storeId={}", traceId, actualRoomId, storeId);
                    throw exception(PRODUCTION_CARD_ROOM_DEVICE_EMPTY);
                }
                macValue = normalizeHex(mainLockBind.getDeviceMac());
                if (macValue == null || macValue.length() != 12) {
                    log.warn("[开卡][{}] 门锁MAC格式错误，bindId={}, rawMac={}, macValue={}",
                            traceId, mainLockBind.getId(), mainLockBind.getDeviceMac(), macValue);
                    throw exception(ROOM_MAC_ERROR);
                }
            } else {
                macValue = fullCardNumber;
            }

            String timeUTC = LockUtil2.getUTCDateTime(dateTime);
            String messageId = isRoomCard ? normalizeHex(roomService.messageCode(actualRoomId)) : generateMessageId();
            if (messageId == null || messageId.length() != 6) {
                log.warn("[开卡][{}] messageId格式错误，roomId={}, messageId={}", traceId, actualRoomId, messageId);
                throw exception(ROOM_LOCK_MESSAGE_ID_ERROR);
            }
            if (timeUTC == null || timeUTC.length() != 8) {
                log.warn("[开卡][{}] 续住时间转换UTC失败，dateTime={}, timeUTC={}", traceId, dateTime, timeUTC);
                throw exception(ROOM_CONTINUE_DATE_TIME_ERROR);
            }

            String header = "A4";
            String body = messageId + timeUTC + buildingHex + floorHex + actualBaseId + actualFunctionMode;
            String pwd = LockUtil2.secret(header + body + macValue + hotelUuid);
            byte crc = LockUtil2.calcCrc1(header, body + pwd);
            String crcStr = String.format("%02X", crc & 0xFF);
            String cmd = header + body + pwd + crcStr;

            log.info("[开卡][{}] 指令生成完成 cardType={}, functionMode={}, extensionId={}, orderId={}, roomId={}, storeId={}, roomName={}, messageId={}, timeUTC={}, validTime={}, baseId={}, mac={}, hotelUuid={}, building={}, floor={}, body={}, pwd={}, crc={}, cmd={}, cmdLength={}",
                    traceId, cardType, actualFunctionMode, roomExtension1 != null ? roomExtension1.getId() : null, actualOrderId, actualRoomId, storeId,
                    room != null ? room.getNickNum() : null, messageId, timeUTC, dateTime, actualBaseId, macValue, hotelUuid, buildingHex, floorHex, body, pwd, crcStr, cmd, cmd.length());

            CardRecordDO card = new CardRecordDO();
            card.setId(null);
            card.setStoreId(store.getId());
            card.setExtensionId(roomExtension1 != null ? roomExtension1.getId() : null);
            card.setOrderId(actualOrderId);
            card.setRoomId(actualRoomId);
            card.setCardNumber(fullCardNumber);
            card.setType("nfc");
            card.setValidTime(validTime.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
            card.setCreateTime(LocalDateTime.now());
            card.setBaseId(actualBaseId);
            card.setCmd(cmd);
            card.setStatus(1);
            card.setCardType(getCardTypeDescription(cardType, actualFunctionMode));
            card.setPermission(actualFunctionMode.contains("03") || actualFunctionMode.contains("06") ||
                    actualFunctionMode.contains("08") || actualFunctionMode.contains("09") ? "应急卡" : "普通卡");
            card.setUpdater(directCardWithoutApply ? "小程序NFC无续房申请制卡/开卡" : "小程序NFC开卡写卡");

            List<String> blockDataList = new ArrayList<>();
            if (cmd != null && cmd.length() == 40) {
                blockDataList.add(cmd.substring(0, 32));
                blockDataList.add(cmd.substring(32) + "000000000000000000000002");
                blockDataList.add("30000000000000000000000000000003");
            }

            WriteCardSectorDataVO sectorDataVO = new WriteCardSectorDataVO();
            sectorDataVO.setSector(cardSector);
            sectorDataVO.setData(blockDataList);
            sectorDataVO.setSectorPwd(sectorPassword);
            card.setCardContent(buildCardContent(card, cardSector, sectorPassword));

            DeleteProductionCardRespVO respVO = new DeleteProductionCardRespVO();
            respVO.setType("writecard");
            respVO.setData(Collections.singletonList(sectorDataVO));

            long cost = System.currentTimeMillis() - startTime;
            log.info("[开卡][{}] 接口处理成功，耗时={}ms，cardType={}, functionMode={}, mode={}, extensionId={}, orderId={}, roomId={}, cardNumber={}, cardNumbers={}",
                    traceId, cost, cardType, actualFunctionMode, cardWriteMode, roomExtension1 != null ? roomExtension1.getId() : null, actualOrderId, actualRoomId, fullCardNumber, cardNumbers);
            log.info("====================【开卡接口结束：成功 traceId={}】====================", traceId);

            return respVO;
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - startTime;
            log.error("[开卡][{}] 接口异常，耗时={}ms，入参 roomExtension={}", traceId, cost, JSON.toJSONString(roomExtension), e);
            log.info("====================【开卡接口结束：异常 traceId={}】====================", traceId);
            throw exception(CARD_API_ERROR);
        }
    }


    private void validateExtensionForWriteCard(String traceId, RoomExtension roomExtension, Long requestRoomId, Long requestStoreId) {
        if (roomExtension.getOrderId() == null) {
            log.warn("[开卡][{}] 申请orderId为空，extensionId={}", traceId, roomExtension.getId());
            throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
        }
        if (roomExtension.getRoomId() == null) {
            log.warn("[开卡][{}] 申请roomId为空，extensionId={}, orderId={}", traceId, roomExtension.getId(), roomExtension.getOrderId());
            throw exception(PRODUCTION_CARD_ROOM_NOT_EXISTS);
        }
        if (roomExtension.getStoreId() == null) {
            log.warn("[开卡][{}] 申请storeId为空，extensionId={}, orderId={}", traceId, roomExtension.getId(), roomExtension.getOrderId());
            throw exception(PRODUCTION_CARD_STORE_NOT_EXISTS);
        }
//        //房间不匹配
//        if (!roomExtension.getRoomId().equals(requestRoomId)) {
//            log.warn("[开卡][{}] 请求roomId和开卡申请roomId不一致，requestRoomId={}, extensionRoomId={}, extensionId={}",
//                    traceId, requestRoomId, roomExtension.getRoomId(), roomExtension.getId());
//            throw  exception(PRODUCTION_CARD_STORE_ROOM_NOT_MATCH);
//
//        }
        if (!roomExtension.getStoreId().equals(requestStoreId)) {
            log.warn("[开卡][{}] 请求storeId和续住申请storeId不一致，requestStoreId={}, extensionStoreId={}, extensionId={}",
                    traceId, requestStoreId, roomExtension.getStoreId(), roomExtension.getId());
            throw exception(PRODUCTION_CARD_STORE_NOT_MATCH);
        }
//        if (roomExtension.getId() != null && roomExtension.getType() != null && !Integer.valueOf(1).equals(roomExtension.getType())) {
//            log.warn("[开卡][{}] 申请类型不是续住，extensionId={}, type={}", traceId, roomExtension.getId(), roomExtension.getType());
//            return new ResponseEntity<ResultResponse>(new ResultResponse(400, "当前申请不是续住申请，不能开卡"), HttpStatus.OK);
//        }
        if (roomExtension.getId() != null && roomExtension.getStatus() != null && !Integer.valueOf(0).equals(roomExtension.getStatus())) {
            log.warn("[开卡][{}] 申请不是申请中状态，但本次属于实体卡重复写入场景，允许继续生成写卡指令。extensionId={}, status={}",
                    traceId, roomExtension.getId(), roomExtension.getStatus());
        }
        if (roomExtension.getExtendStayTime() == null) {
            log.warn("[开卡][{}]，extensionId={}, orderId={}", traceId, roomExtension.getId(), roomExtension.getOrderId());
            throw exception(LIVE_ORDER_CONTINUE_STAY_TIME_REQUIRED);
        }
    }

    /**
     * 根据房间查询当前主门锁绑定关系。
     */
    private RoomDeviceBindDO getActiveMainLockBindByRoomId(Long roomId, Long storeId) {
        if (roomId == null) {
            return null;
        }

        List<RoomDeviceBindDO> bindList = roomDeviceBindService.listActiveByRoomId(roomId);
        if (bindList == null || bindList.isEmpty()) {
            return null;
        }

        RoomDeviceBindDO fallbackLock = null;

        for (RoomDeviceBindDO bind : bindList) {
            if (bind == null || bind.getDeleted() == null || bind.getDeleted()) {
                continue;
            }

            if (storeId != null && bind.getStoreId() != null && !storeId.equals(bind.getStoreId())) {
                continue;
            }

            boolean isMasterLock = "MASTER_LOCK".equals(bind.getBindRole())
                    || (bind.getPrimaryFlag() != null && bind.getPrimaryFlag() == 1)
                    || (bind.getDeviceType() != null && bind.getDeviceType() == 1);

            if (!isMasterLock) {
                continue;
            }

            if (fallbackLock == null) {
                fallbackLock = bind;
            }

            if ("MASTER_LOCK".equals(bind.getBindRole())
                    && bind.getPrimaryFlag() != null
                    && bind.getPrimaryFlag() == 1) {
                return bind;
            }
        }

        return fallbackLock;
    }


    /**
     * 构建“无续房申请”的制卡/开卡上下文。
     *
     * 业务要求：没有申请续房时，也允许基于当前订单、房间、门店直接制卡/开卡。
     * 这里不落库创建 h_room_extension，避免把普通制卡误记成真实续房申请；只构建一个内存上下文，
     * 后续回调保存 h_card_record，extensionId 为空时不会强制更新 h_room_extension。
     */
    private RoomExtension buildDirectCardContext(String traceId, RoomExtension request, Long requestStoreId, Long requestRoomId, Long requestOrderId, String submitPhone) {
        if (request == null) {
            return null;
        }

        Long orderId = requestOrderId;
        Long storeId = requestStoreId;
        Long roomId = requestRoomId;

        LiveOrderDO liveOrder = null;
        if (orderId != null) {
            LambdaQueryWrapper<LiveOrderDO> orderWrapper = new LambdaQueryWrapper<LiveOrderDO>()
                    .eq(LiveOrderDO::getId, orderId)
                    .last("limit 1");
            if (storeId != null) {
                orderWrapper.eq(LiveOrderDO::getStoreId, storeId);
            }

            liveOrder = liveOrderMapper.selectOne(orderWrapper);
        }

        if (liveOrder != null) {
            if (storeId == null) {
                storeId = liveOrder.getStoreId();
            }
            if (roomId == null) {
                roomId = liveOrder.getRoomId();
            }
            if (liveOrder.getStoreId() != null && storeId != null && !storeId.equals(liveOrder.getStoreId())) {
                log.warn("[制卡/开卡][{}] 无申请模式订单门店不匹配，requestStoreId={}, orderStoreId={}, orderId={}",
                        traceId, storeId, liveOrder.getStoreId(), orderId);
                return null;
            }
            if (liveOrder.getRoomId() != null && roomId != null && !roomId.equals(liveOrder.getRoomId())) {
                log.warn("[制卡/开卡][{}] 无申请模式订单房间不匹配，requestRoomId={}, orderRoomId={}, orderId={}",
                        traceId, roomId, liveOrder.getRoomId(), orderId);
                return null;
            }
        }

        Date validTime = request.getExtendStayTime();
        if (validTime == null) {
            validTime = request.getEndTime();
        }
        if (validTime == null && liveOrder != null) {
            validTime = Date.from(liveOrder.getLiveOutAt().atZone(ZoneId.systemDefault()).toInstant());
        }

        if (orderId == null || storeId == null || roomId == null || validTime == null) {
            log.warn("[制卡/开卡][{}] 无申请模式必要数据不足，orderId={}, storeId={}, roomId={}, validTime={}, liveOrderExists={}",
                    traceId, orderId, storeId, roomId, validTime, liveOrder != null);
            return null;
        }

        RoomExtension direct = new RoomExtension();
        direct.setId(null);
        direct.setType(1);
        direct.setStatus(0);
        direct.setDeleted(0);
        direct.setOrderId(orderId);
        direct.setStoreId(storeId);
        direct.setRoomId(roomId);
        direct.setSubmitPhone(submitPhone);
        direct.setBeginTime(liveOrder == null ? request.getBeginTime() : Date.from(liveOrder.getLiveInAt().atZone(ZoneId.systemDefault()).toInstant()));
        direct.setEndTime(validTime);
        direct.setExtendStayTime(validTime);
        direct.setRemark("DIRECT_CARD_NO_EXTENSION_APPLY");

        log.info("[制卡/开卡][{}] 已构建无申请模式上下文 orderId={}, roomId={}, storeId={}, validTime={}, submitPhone={}",
                traceId, orderId, roomId, storeId, formatDateTime(validTime), submitPhone);
        return direct;
    }

    private String formatDateTime(Date date) {
        if (date == null) {
            return null;
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    private Date parseDateTimeString(String dateStr) throws Exception {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        String trimmed = dateStr.trim();
        if (trimmed.length() == 10) {
            trimmed = trimmed + " 00:00:00";
        }
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(trimmed);
    }

    /**
     * 优先按续住申请ID查；如果前端底部按钮没有传ID，则用 storeId + roomId + orderId + type=1 回退查最新申请中记录。
     *
     * 注意：这里仍然只负责“查真实续房申请”。如果查不到，调用方会走 buildDirectCardContext，
     * 支持没有申请续房记录时直接制卡/开卡。
     */
    private RoomExtension findRoomExtensionForCard(Long id, Long storeId, Long roomId, Long orderId, String submitPhone) {
        if (id != null) {
            RoomExtensionDO extensionDO = roomExtensionService.getRoomExtension(id);
            if (extensionDO != null) {
                RoomExtension extension = new RoomExtension();
                BeanUtils.copyProperties(extensionDO, extension);
                return extension;
            }
        }

        LambdaQueryWrapper<RoomExtensionDO> wrapper = new LambdaQueryWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getType, 1)
                .eq(RoomExtensionDO::getStatus, 0)
                .orderByDesc(RoomExtensionDO::getCreateTime)
                .last("limit 1");
        if (storeId != null) {
            wrapper.eq(RoomExtensionDO::getStoreId, storeId);
        }
        if (roomId != null) {
            wrapper.eq(RoomExtensionDO::getRoomId, roomId);
        }
        if (orderId != null) {
            wrapper.eq(RoomExtensionDO::getOrderId, orderId);
        }
        if (trimToNull(submitPhone) != null) {
            wrapper.eq(RoomExtensionDO::getSubmitPhone, submitPhone.trim());
        }
        RoomExtensionDO resultDO = roomExtensionMapper.selectOne(wrapper);
        if (resultDO == null) {
            return null;
        }
        RoomExtension result = new RoomExtension();
        BeanUtils.copyProperties(resultDO, result);
        return result;
    }

    private void cleanExtensionCardRequestLock(long now) {
        if (CARD_REQUEST_LOCK.size() <= 1000) {
            return;
        }
        final long expireTime = now - 10 * 60 * 1000L;
        CARD_REQUEST_LOCK.entrySet().removeIf(entry -> entry.getValue() == null || entry.getValue() < expireTime);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        value = value.trim();
        return value.length() == 0 ? null : value;
    }


    private String buildTraceId(String prefix) {
        return prefix + "-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String normalizeFullCardNumber(String cardNumber) {
        String value = normalizeHex(cardNumber);
        if (value == null) {
            return null;
        }
        if (value.startsWith("0000")) {
            return value;
        }
        return "0000" + value;
    }

    private String normalizeHex(String value) {
        value = trimToNull(value);
        if (value == null) {
            return null;
        }
        value = value.replace(" ", "").replace(":", "").replace("-", "").toUpperCase();
        if (value.length() == 0 || !value.matches("^[0-9A-F]+$")) {
            return null;
        }
        return value;
    }

    /**
     * 规范化卡UUID用于密码计算
     * 去除前导"0000"，取后8位
     */
    private String normalizeCardUuidForPassword(String cardNumber) {
        String hex = normalizeHex(cardNumber);
        if (hex == null) {
            return null;
        }
        // 如果有前导"0000"，去除它
        if (hex.startsWith("0000") && hex.length() > 4) {
            hex = hex.substring(4);
        }
        return hex;
    }

    private List<String> buildCardNumberCandidates(String cardNumber) {
        String value = normalizeHex(cardNumber);
        if (value == null) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        if (value.startsWith("0000")) {
            set.add(value);
            if (value.length() > 4) {
                set.add(value.substring(4));
            }
        } else {
            set.add("0000" + value);
            set.add(value);
        }
        return new ArrayList<String>(set);
    }

    @Transactional
    public Boolean cardCallBack(CardRecordDO cardRecord) {
        long startTime = System.currentTimeMillis();
        String traceId = buildTraceId("NEW-CARD-BACK");
        log.info("====================【开卡成功回调开始 traceId={}】====================", traceId);

        try {
            log.info("[开卡成功回调][{}] 原始入参 cardRecord={}", traceId, JSON.toJSONString(cardRecord));

            if (cardRecord == null) {
                log.warn("[开卡成功回调][{}] 请求参数为空", traceId);
                throw exception(PRODUCTION_CARD_REQ_EMPTY);
            }

            Long extensionId = cardRecord.getExtensionId();
            Long orderId = cardRecord.getOrderId();
            Long roomId = cardRecord.getRoomId();
            Long hotelId = cardRecord.getStoreId();
            String fullCardNumber = normalizeFullCardNumber(cardRecord.getCardNumber());
            List<String> cardNumbers = buildCardNumberCandidates(cardRecord.getCardNumber());
            Date validTime = Date.from(cardRecord.getValidTime().atZone(ZoneId.systemDefault()).toInstant());

            boolean isUniversalCard = orderId == null && roomId == null;

            log.info("[开卡成功回调][{}] 解析入参 extensionId={}, hotelId={}, orderId={}, roomId={}, rawCardNumber={}, fullCardNumber={}, cardNumbers={}, validTime={}, cmd={}, baseId={}, status={}, isUniversalCard={}",
                    traceId, extensionId, hotelId, orderId, roomId, cardRecord.getCardNumber(), fullCardNumber, cardNumbers, validTime,
                    cardRecord.getCmd(), cardRecord.getBaseId(), cardRecord.getStatus(), isUniversalCard);

            if (fullCardNumber == null || cardNumbers.isEmpty()) {
                log.warn("[开卡成功回调][{}] 参数错误：卡号为空或格式错误，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(PRODUCTION_CARD_CARD_NUMBER_EMPTY_ERROR);
            }
            if (validTime == null) {
                log.warn("[开卡成功回调][{}] 参数错误：validTime为空，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(WRITE_CARD_VALID_TIME_REQUIRED);
            }
            if (trimToNull(cardRecord.getCmd()) == null) {
                log.warn("[开卡成功回调][{}] 参数错误：cmd为空，orderId={}, roomId={}, cardNumber={}", traceId, orderId, roomId, fullCardNumber);
                throw exception(CARD_ANALYSIS_CMD_REQUIRED);
            }

            String dateTime = formatDateTime(validTime);
            Integer count = isUniversalCard
                    ? cardRecordMapper.countByStoreCardNumbersAndValidTime(hotelId, cardNumbers, dateTime)
                    : cardRecordMapper.countByOrderRoomCardNumbersAndValidTime(orderId, roomId, cardNumbers, dateTime);
            log.info("[开卡成功回调][{}] 幂等查询结果 count={}, isUniversalCard={}, hotelId={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                    traceId, count, isUniversalCard, hotelId, orderId, roomId, cardNumbers, dateTime);

            if (count == null || count == 0) {
                cardRecord.setId(null);
                cardRecord.setCardNumber(fullCardNumber);
                if (cardRecord.getType() == null) {
                    cardRecord.setType("nfc");
                }
                if (cardRecord.getStatus() == null) {
                    cardRecord.setStatus(1);
                }
                if (cardRecord.getCreateTime() == null) {
                    cardRecord.setCreateTime(LocalDateTime.now());
                }
                if (trimToNull(cardRecord.getUpdater()) == null) {
                    cardRecord.setUpdater(SecurityFrameworkUtils.getLoginUsername());
                }
                if (trimToNull(cardRecord.getCardType()) == null) {
                    cardRecord.setCardType("制作房卡");
                } else {
                    cardRecord.setCardType(convertCardTypeToChinese(cardRecord.getCardType()));
                }
                if (trimToNull(cardRecord.getPermission()) == null) {
                    cardRecord.setPermission(cardRecord.getCardType().contains("应急卡") ? "应急卡" : "普通卡");
                }
                if (trimToNull(cardRecord.getCreator()) == null) {
                    cardRecord.setCreator(SecurityFrameworkUtils.getLoginUsername());
                }
                if (cardRecord.getCardContent() == null) {
                    cardRecord.setCardContent(buildCardContent(cardRecord));
                }
                if (trimToNull(cardRecord.getCmd()) != null && cardRecord.getCmd().length() > 20) {
                    cardRecord.setCmd(cardRecord.getCmd().substring(0, 20));
                }

                try {
                    cardRecordMapper.insert(cardRecord);
                    log.info("[开卡成功回调][{}] 制卡记录保存成功 extensionId={}, orderId={}, roomId={}, cardNumber={}, validTime={}, cmd={}",
                            traceId, extensionId, orderId, roomId, fullCardNumber, dateTime, cardRecord.getCmd());
                } catch (DuplicateKeyException e) {
                    int updated = refreshExistingCardRecordAfterWrite(traceId, cardRecord, cardNumbers, dateTime,
                            SecurityFrameworkUtils.getLoginUsername());
                    log.warn("[开卡成功回调][{}] 制卡记录重复，已刷新已存在制卡记录并按幂等成功处理 updated={}, extensionId={}, orderId={}, roomId={}, cardNumber={}, validTime={}",
                            traceId, updated, extensionId, orderId, roomId, fullCardNumber, dateTime, e);
                }
            } else {
                int updated = refreshExistingCardRecordAfterWrite(traceId, cardRecord, cardNumbers, dateTime,
                        SecurityFrameworkUtils.getLoginUsername());
                log.info("[开卡成功回调][{}] 制卡记录已存在，已更新制卡记录时间，不重复新增记录 updated={}, extensionId={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                        traceId, updated, extensionId, orderId, roomId, cardNumbers, dateTime);
            }

            markRoomExtensionCardSuccess(cardRecord, "开卡写卡成功回调", traceId);

            long cost = System.currentTimeMillis() - startTime;
            log.info("[开卡成功回调][{}] 接口处理成功，耗时={}ms，extensionId={}, orderId={}, roomId={}, cardNumber={}",
                    traceId, cost, extensionId, orderId, roomId, fullCardNumber);
            log.info("====================【开卡成功回调结束：成功 traceId={}】====================", traceId);
            return true;
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - startTime;
            log.error("[开卡成功回调][{}] 接口异常，耗时={}ms，入参 cardRecord={}", traceId, cost, JSON.toJSONString(cardRecord), e);
            log.info("====================【开卡成功回调结束：异常 traceId={}】====================", traceId);
            throw exception(CARD_API_ERROR);
        }
    }

    private void markRoomExtensionCardSuccess(CardRecordDO cardRecord, String updateBy, String traceId) {
        if (cardRecord == null) {
            return;
        }
        RoomExtensionDO extension = new RoomExtensionDO();
        extension.setStatus(1);
        extension.setUpdateBy(updateBy);
        extension.setUpdateTime(LocalDateTime.now());

        Integer updated;
        if (cardRecord.getExtensionId() != null) {
            updated = roomExtensionMapper.update(extension, new LambdaUpdateWrapper<RoomExtensionDO>()
                    .eq(RoomExtensionDO::getId, cardRecord.getExtensionId())
                    .eq(RoomExtensionDO::getStatus, 0));
            log.info("[开卡成功回调][{}] 按extensionId更新续住申请状态完成 updated={}, extensionId={}, orderId={}, roomId={}, storeId={}, validTime={}",
                    traceId, updated, cardRecord.getExtensionId(), cardRecord.getOrderId(), cardRecord.getRoomId(), cardRecord.getStoreId(), cardRecord.getValidTime());
            return;
        }

        LambdaUpdateWrapper<RoomExtensionDO> updateWrapper = new LambdaUpdateWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getType, 1)
                .eq(RoomExtensionDO::getStatus, 0)
                .eq(RoomExtensionDO::getOrderId, cardRecord.getOrderId())
                .eq(RoomExtensionDO::getRoomId, cardRecord.getRoomId())
                .eq(RoomExtensionDO::getExtendStayTime, cardRecord.getValidTime());
        if (cardRecord.getStoreId() != null) {
            updateWrapper.eq(RoomExtensionDO::getStoreId, cardRecord.getStoreId());
        }
        updated = roomExtensionMapper.update(extension, updateWrapper);
        if (updated == null || updated == 0) {
            log.info("[开卡成功回调][{}] 未找到需要更新的续房申请，按无申请制卡/开卡回调成功处理。orderId={}, roomId={}, storeId={}, validTime={}",
                    traceId, cardRecord.getOrderId(), cardRecord.getRoomId(), cardRecord.getStoreId(), cardRecord.getValidTime());
            return;
        }
        log.info("[开卡成功回调][{}] 按订单房间更新续住申请状态完成 updated={}, orderId={}, roomId={}, storeId={}, validTime={}",
                traceId, updated, cardRecord.getOrderId(), cardRecord.getRoomId(), cardRecord.getStoreId(), cardRecord.getValidTime());
    }

    /**
     * 重复写入实体 NFC 卡时，不再新增 h_card_record，改为刷新已存在记录的操作时间和本次写卡信息。
     *
     * 说明：
     * 1. 查询维度仍然是 orderId + roomId + cardNumber候选集 + validTime；
     * 2. create_time 作为“最近一次写卡成功时间”刷新；
     * 3. cmd/baseId/status/type/updateBy 同步刷新为本次成功写入的值；
     * 4. 不修改 cardNumber，避免历史 8 位卡号与 12 位补零卡号被批量改成同一个值导致唯一索引冲突。
     */
    private int refreshExistingCardRecordAfterWrite(String traceId,
                                                    CardRecordDO cardRecord,
                                                    List<String> cardNumbers,
                                                    String dateTime,
                                                    String updateBy) {
        if (cardRecord == null || cardRecord.getOrderId() == null || cardRecord.getRoomId() == null
                || cardNumbers == null || cardNumbers.isEmpty() || isEmpty(dateTime)) {
            log.warn("[开卡成功回调][{}] 刷新已存在制卡记录失败：关键参数为空 cardRecord={}, cardNumbers={}, validTime={}",
                    traceId, JSON.toJSONString(cardRecord), cardNumbers, dateTime);
            return 0;
        }

        LambdaUpdateWrapper<CardRecordDO> updateWrapper = new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, cardRecord.getOrderId())
                .eq(CardRecordDO::getRoomId, cardRecord.getRoomId())
                .in(CardRecordDO::getCardNumber, cardNumbers)
                .apply("date_format(validTime,'%Y-%m-%d %H:%i:%s')={0}", dateTime)
                .set(CardRecordDO::getCreateTime, new Date())
                .set(CardRecordDO::getValidTime, cardRecord.getValidTime())
                .set(CardRecordDO::getCmd, trimToNull(cardRecord.getCmd()))
                .set(CardRecordDO::getType, trimToNull(cardRecord.getType()) == null ? "nfc" : trimToNull(cardRecord.getType()))
                .set(CardRecordDO::getCardType, trimToNull(cardRecord.getCardType()))
                .set(CardRecordDO::getPermission, trimToNull(cardRecord.getCardType()) != null && cardRecord.getCardType().contains("应急卡") ? "应急卡" : "普通卡")
                .set(CardRecordDO::getStatus, cardRecord.getStatus() == null ? 1 : cardRecord.getStatus())
                .set(CardRecordDO::getUpdater, trimToNull(updateBy) == null ? "小程序NFC重复写卡成功回调" : updateBy)
                .set(CardRecordDO::getCardContent, trimToNull(cardRecord.getCardContent()) == null ? buildCardContent(cardRecord) : trimToNull(cardRecord.getCardContent()));

        String baseId = trimToNull(cardRecord.getBaseId());
        if (baseId != null) {
            updateWrapper.set(CardRecordDO::getBaseId, baseId);
        }

        int updated = cardRecordMapper.update(null, updateWrapper);
        log.info("[开卡成功回调][{}] 刷新已存在制卡记录完成 updated={}, orderId={}, roomId={}, cardNumbers={}, validTime={}, cmd={}, baseId={}",
                traceId, updated, cardRecord.getOrderId(), cardRecord.getRoomId(), cardNumbers, dateTime, cardRecord.getCmd(), baseId);
        return updated;
    }

    private boolean isEmpty(String value) {
        return value == null || value.trim().length() == 0;
    }

    private String buildCardContent(CardRecordDO cardRecord) {
        StoreDO store = null;
        if (cardRecord != null && cardRecord.getStoreId() != null) {
            store = storeMapper.selectByIdAndDeletedFalse(cardRecord.getStoreId());
        }
        return buildCardContent(cardRecord, CardWriteConfigUtil.resolveCardSector(store), CardWriteConfigUtil.resolveCardSectorPwd(store));
    }

    private String buildCardContent(CardRecordDO cardRecord, Integer cardSector, String sectorPassword) {
        if (cardRecord == null || trimToNull(cardRecord.getCmd()) == null) {
            return null;
        }
        try {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("type", "writecard");

            JSONArray dataArray = new JSONArray();
            JSONObject sectorObject = new JSONObject();
            sectorObject.put("sector", cardSector == null ? CardWriteConfigUtil.DEFAULT_CARD_SECTOR : cardSector);

            JSONArray cmdDataArray = new JSONArray();
            String cmd = cardRecord.getCmd();
            int cmdLen = cmd.length();

            cmdDataArray.add(cmd.substring(0, Math.min(32, cmdLen)));
            cmdDataArray.add(cmd.substring(Math.min(32, cmdLen), Math.min(64, cmdLen)));
            cmdDataArray.add(cmd.substring(Math.min(64, cmdLen), Math.min(96, cmdLen)));

            sectorObject.put("data", cmdDataArray);
            sectorObject.put("sector_pwd", CardWriteConfigUtil.normalizeSectorPwd(sectorPassword));

            dataArray.add(sectorObject);
            jsonObject.put("data", dataArray);

            return jsonObject.toJSONString();
        } catch (Exception e) {
            log.warn("[开卡成功回调] 构建cardContent异常 cmd={}", cardRecord.getCmd(), e);
            return null;
        }
    }



    /**
     * 统一解析 A4 指令中的楼栋 1B bit mask 和楼层 2B bit mask。
     *
     * <p>小程序原逻辑直接使用前端传入 building/floor，导致楼层卡经常写成 003F 或真实楼层号。
     * 这里改成：优先根据 buildId / floorId 查询 h_build.bit_number、h_floor.bit_number，再转 A4 bit mask。</p>
     */
    private BuildingFloorMaskPair resolveBuildingFloorMaskForCard(String traceId,
                                                                  Long storeId,
                                                                  Long roomId,
                                                                  String cardType,
                                                                  String building,
                                                                  String floor,
                                                                  boolean isRoomCard,
                                                                  boolean isFloorCard,
                                                                  boolean isBuildingCard,
                                                                  boolean isMasterCard) {
        if (isRoomCard) {
            return new BuildingFloorMaskPair("00", "0000");
        }
        if (isMasterCard) {
            return new BuildingFloorMaskPair("FF", "FFFF");
        }
        if (isBuildingCard) {
            Set<Long> selectedBuildIds = parseIdSet(building);
            if (selectedBuildIds.isEmpty()) {
                log.warn("[开卡][{}] 楼栋卡缺少 buildId 列表，cardType={}, building={}", traceId, cardType, building);
                throw exception(CARD_RECORD_BUILD_REQUIRED);
            }
            String buildMask = buildBuildBitMaskForApp(traceId, storeId, selectedBuildIds);
            return new BuildingFloorMaskPair(buildMask, "0000");
        }
        if (isFloorCard) {
            Map<Long, Set<Long>> buildFloorMap = parseBuildFloorIdMap(floor);

            // 兼容：如果前端没有传 buildId-floorId，但传了 roomId，则按房间绑定的楼栋/楼层制单楼层卡。
            if (buildFloorMap.isEmpty() && roomId != null) {
                RoomDO room = roomService.getRoom(roomId, storeId);
                if (room != null && room.getBuildId() != null && room.getFloorId() != null) {
                    buildFloorMap.computeIfAbsent(room.getBuildId(), key -> new LinkedHashSet<>()).add(room.getFloorId());
                }
            }

            // 兼容老调用：已经传入 HEX 掩码时仍可使用，但会打印告警。最终建议全部改为 buildId-floorId。
            if (buildFloorMap.isEmpty() && isHexMask(building, 2) && isHexMask(floor, 4)) {
                log.warn("[开卡][{}] 楼层卡仍在使用前端 HEX 掩码兼容路径，建议改为传 floor=buildId-floorId。storeId={}, building={}, floor={}",
                        traceId, storeId, building, floor);
                return new BuildingFloorMaskPair(building.toUpperCase(Locale.ROOT), floor.toUpperCase(Locale.ROOT));
            }

            if (buildFloorMap.isEmpty()) {
                log.warn("[开卡][{}] 楼层卡缺少楼层ID参数，floor={}, roomId={}", traceId, floor, roomId);
                throw exception(CARD_RECORD_FLOOR_REQUIRED);
            }
            if (buildFloorMap.size() != 1) {
                log.warn("[开卡][{}] 楼层卡只能选择单栋楼，buildFloorMap={}", traceId, buildFloorMap);
                throw exception(CARD_RECORD_FLOOR_ONLY_ONE_BUILD);
            }

            Long selectedBuildId = buildFloorMap.keySet().iterator().next();
            Set<Long> selectedFloorIds = buildFloorMap.get(selectedBuildId);
            String buildMask = buildBuildBitMaskForApp(traceId, storeId, Collections.singleton(selectedBuildId));
            String floorMask = buildFloorBitMaskForApp(traceId, storeId, selectedBuildId, selectedFloorIds);
            return new BuildingFloorMaskPair(buildMask, floorMask);
        }
        return new BuildingFloorMaskPair("00", "0000");
    }

    private String buildBuildBitMaskForApp(String traceId, Long storeId, Set<Long> selectedBuildIds) {
        List<BuildDO> allBuildList = buildMapper.selectListByStoreId(storeId);
        if (allBuildList == null || allBuildList.isEmpty()) {
            throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
        }

        Map<Long, Integer> buildBitMap = new LinkedHashMap<>();
        Set<Integer> usedBits = new LinkedHashSet<>();
        for (int i = 0; i < allBuildList.size(); i++) {
            BuildDO build = allBuildList.get(i);
            if (build == null || build.getId() == null) {
                continue;
            }
            Integer bitNumber = parseProtocolBitNumberForApp("楼栋", traceId, build.getBitNumber(), ProtocolBitNumberUtils.MAX_BUILD_BIT_NUMBER);
            if (bitNumber == null) {
                bitNumber = i + 1;
                log.warn("[开卡][{}] 楼栋 bitNumber 为空，按列表顺序兼容计算。storeId={}, buildId={}, fallbackBit={}",
                        traceId, storeId, build.getId(), bitNumber);
            }
            if (bitNumber < 1 || bitNumber > ProtocolBitNumberUtils.MAX_BUILD_BIT_NUMBER || !usedBits.add(bitNumber)) {
                log.warn("[开卡][{}] 楼栋 bitNumber 非法或重复，storeId={}, buildId={}, bitNumber={}", traceId, storeId, build.getId(), build.getBitNumber());
                throw exception(CARD_RECORD_BUILD_CODE_FORMAT_ERROR);
            }
            buildBitMap.put(build.getId(), bitNumber);
        }

        List<Integer> selectedBits = new ArrayList<>();
        for (Long buildId : selectedBuildIds) {
            Integer bitNumber = buildBitMap.get(buildId);
            if (bitNumber == null) {
                log.warn("[开卡][{}] 选中楼栋不存在或不属于门店，storeId={}, buildId={}", traceId, storeId, buildId);
                throw exception(CARD_RECORD_BUILD_NOT_EXISTS);
            }
            selectedBits.add(bitNumber);
        }
        return ProtocolBitNumberUtils.toBuildMaskHex(selectedBits);
    }

    private String buildFloorBitMaskForApp(String traceId, Long storeId, Long buildId, Set<Long> selectedFloorIds) {
        List<FloorDO> allFloorList = floorMapper.selectListByStoreIdAndBuildId(storeId, buildId);
        if (allFloorList == null || allFloorList.isEmpty() || selectedFloorIds == null || selectedFloorIds.isEmpty()) {
            throw exception(CARD_RECORD_FLOOR_NOT_EXISTS);
        }

        Map<Long, Integer> floorBitMap = new LinkedHashMap<>();
        Set<Integer> usedBits = new LinkedHashSet<>();
        for (int i = 0; i < allFloorList.size(); i++) {
            FloorDO item = allFloorList.get(i);
            if (item == null || item.getId() == null) {
                continue;
            }
            Integer bitNumber = parseProtocolBitNumberForApp("楼层", traceId, item.getBitNumber(), ProtocolBitNumberUtils.MAX_FLOOR_BIT_NUMBER);
            if (bitNumber == null) {
                bitNumber = i + 1;
                log.warn("[开卡][{}] 楼层 bitNumber 为空，按当前楼栋楼层顺序兼容计算。storeId={}, buildId={}, floorId={}, fallbackBit={}",
                        traceId, storeId, buildId, item.getId(), bitNumber);
            }
            if (bitNumber < 1 || bitNumber > ProtocolBitNumberUtils.MAX_FLOOR_BIT_NUMBER || !usedBits.add(bitNumber)) {
                log.warn("[开卡][{}] 楼层 bitNumber 非法或重复，storeId={}, buildId={}, floorId={}, bitNumber={}",
                        traceId, storeId, buildId, item.getId(), item.getBitNumber());
                throw exception(CARD_RECORD_FLOOR_NUMBER_FORMAT_ERROR);
            }
            floorBitMap.put(item.getId(), bitNumber);
        }

        List<Integer> selectedBits = new ArrayList<>();
        for (Long floorId : selectedFloorIds) {
            Integer bitNumber = floorBitMap.get(floorId);
            if (bitNumber == null) {
                log.warn("[开卡][{}] 选中楼层不存在或不属于楼栋，storeId={}, buildId={}, floorId={}", traceId, storeId, buildId, floorId);
                throw exception(CARD_RECORD_FLOOR_NOT_EXISTS);
            }
            selectedBits.add(bitNumber);
        }
        return ProtocolBitNumberUtils.toFloorMaskHex(selectedBits);
    }

    private Integer parseProtocolBitNumberForApp(String type, String traceId, String rawBitNumber, int max) {
        try {
            return ProtocolBitNumberUtils.parseOrdinal(rawBitNumber, max);
        } catch (IllegalArgumentException ex) {
            log.warn("[开卡][{}] {} bitNumber 非法 rawBitNumber={}, max={}", traceId, type, rawBitNumber, max);
            return null;
        }
    }

    private Set<Long> parseIdSet(String text) {
        Set<Long> result = new LinkedHashSet<>();
        if (trimToNull(text) == null) {
            return result;
        }
        String[] arr = text.split(",");
        for (String item : arr) {
            if (trimToNull(item) == null) {
                continue;
            }
            try {
                result.add(Long.parseLong(item.trim()));
            } catch (NumberFormatException ex) {
                throw exception(CARD_RECORD_BUILD_REQUIRED);
            }
        }
        return result;
    }

    private Map<Long, Set<Long>> parseBuildFloorIdMap(String text) {
        Map<Long, Set<Long>> result = new LinkedHashMap<>();
        if (trimToNull(text) == null) {
            return result;
        }
        String[] arr = text.split(",");
        for (String item : arr) {
            if (trimToNull(item) == null) {
                continue;
            }
            String[] pair = item.trim().split("-");
            if (pair.length != 2) {
                return Collections.emptyMap();
            }
            try {
                Long buildId = Long.parseLong(pair[0].trim());
                Long floorId = Long.parseLong(pair[1].trim());
                result.computeIfAbsent(buildId, key -> new LinkedHashSet<>()).add(floorId);
            } catch (NumberFormatException ex) {
                throw exception(CARD_RECORD_FLOOR_FORMAT_ERROR);
            }
        }
        return result;
    }

    private boolean isHexMask(String text, int len) {
        return text != null && text.matches("(?i)^[0-9a-f]{" + len + "}$");
    }

    private static class BuildingFloorMaskPair {
        private final String buildingHex;
        private final String floorHex;

        private BuildingFloorMaskPair(String buildingHex, String floorHex) {
            this.buildingHex = buildingHex;
            this.floorHex = floorHex;
        }

        private String getBuildingHex() {
            return buildingHex;
        }

        private String getFloorHex() {
            return floorHex;
        }
    }

    /**
     * 统一从门店写卡配置解析制卡基准 ID。
     *
     * 前端不再传 baseId，也不再决定生成逻辑：
     * - 房卡使用 baseIdCustomer；
     * - 通卡/总卡使用 baseIdGeneral；
     * - 楼层卡使用 baseIdFloor；
     * - 楼栋卡使用 baseIdBuild；
     * - 若为空或历史脏数据非法，则后端自动生成并回写 h_store。
     */
    private String resolveBaseIdForCard(String traceId,
                                        StoreDO store,
                                        String cardType,
                                        boolean isRoomCard,
                                        boolean isFloorCard,
                                        boolean isBuildingCard,
                                        boolean isMasterCard) {
        if (store == null || store.getId() == null) {
            throw exception(PRODUCTION_CARD_STORE_NOT_EXISTS);
        }

        String baseId;
        String baseIdName;
        java.util.function.Function<StoreDO, String> getter;
        java.util.function.BiFunction<Long, String, Integer> updater;

        if (isFloorCard) {
            baseIdName = "baseIdFloor";
            getter = StoreDO::getBaseIdFloor;
            updater = storeMapper::updateBaseIdFloor;
        } else if (isBuildingCard) {
            baseIdName = "baseIdBuild";
            getter = StoreDO::getBaseIdBuild;
            updater = storeMapper::updateBaseIdBuild;
        } else if (isMasterCard) {
            baseIdName = "baseIdGeneral";
            getter = StoreDO::getBaseIdGeneral;
            updater = storeMapper::updateBaseIdGeneral;
        } else {
            // 默认房卡/续卡走客户基准 ID，保持原来房卡逻辑。
            baseIdName = "baseIdCustomer";
            getter = StoreDO::getBaseIdCustomer;
            updater = storeMapper::updateBaseIdCustomer;
        }

        baseId = normalizeBaseIdForUse(getter.apply(store));
        if (baseId != null) {
            return baseId;
        }

        baseId = CardWriteConfigUtil.generateBaseId();
        Integer rows = updater.apply(store.getId(), baseId);
        if (rows == null || rows <= 0) {
            log.error("[开卡/续卡][{}] 自动生成并回写门店基准ID失败 storeId={}, cardType={}, field={}, baseId={}",
                    traceId, store.getId(), cardType, baseIdName, baseId);
            throw exception(CARD_RECORD_BASE_ID_UPDATE_FAILED);
        }
        log.info("[开卡/续卡][{}] 自动生成并回写门店基准ID成功 storeId={}, cardType={}, field={}, baseId={}",
                traceId, store.getId(), cardType, baseIdName, baseId);
        return baseId;
    }

    /**
     * 历史库里可能存在空值、带 0x、非 8 位十六进制等脏数据；制卡时按“无可用配置”处理并重新生成。
     */
    private String normalizeBaseIdForUse(String value) {
        try {
            return CardWriteConfigUtil.normalizeBaseId(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String determineFunctionMode(String cardType, String functionMode) {
        if (trimToNull(functionMode) != null) {
            return functionMode.toUpperCase();
        }

        switch (cardType) {
            case "ROOM_CARD":
                return "04";
            case "FLOOR_CARD":
                return "05";
            case "BUILDING_CARD":
                return "07";
            case "MASTER_CARD":
                return "0A";
            default:
                return "04";
        }
    }

    private String getCardTypeDescription(String cardType, String functionMode) {
        boolean isEmergency = functionMode.contains("03") || functionMode.contains("06") ||
                functionMode.contains("08") || functionMode.contains("09");

        switch (cardType) {
            case "ROOM_CARD":
                return isEmergency ? "制作房卡应急卡" : "制作房卡";
            case "FLOOR_CARD":
                return isEmergency ? "制作楼层卡应急卡" : "制作楼层卡";
            case "BUILDING_CARD":
                return isEmergency ? "制作楼栋卡应急卡" : "制作楼栋卡";
            case "MASTER_CARD":
                return isEmergency ? "制作通卡应急卡" : "制作通卡";
            default:
                return "制作房卡";
        }
    }

    private String convertCardTypeToChinese(String cardType) {
        if (cardType == null) {
            return "制作房卡";
        }
        switch (cardType) {
            case "ROOM_CARD":
                return "房卡";
            case "FLOOR_CARD":
                return "楼层卡";
            case "BUILDING_CARD":
                return "楼栋卡";
            case "MASTER_CARD":
                return "通卡";
            default:
                return cardType;
        }
    }

    private void cleanCardRequestLock(long now) {
        Iterator<Map.Entry<String, Long>> iterator = CARD_REQUEST_LOCK.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (now - entry.getValue() > CARD_REPEAT_INTERVAL_MS * 10) {
                iterator.remove();
            }
        }
    }

    private String generateMessageId() {
        long id = System.currentTimeMillis() % 1000000;
        return String.format("%06d", id);
    }

    private RoomExtension buildUniversalCardContext(String traceId, RoomExtension request, Long storeId, Long roomId, Long orderId) {
        RoomExtension context = new RoomExtension();
        context.setStoreId(storeId);
        context.setRoomId(roomId);
        context.setOrderId(orderId);
        context.setSubmitPhone(request.getSubmitPhone());

        Date validTime = request.getExtendStayTime();
        if (validTime == null) {
            validTime = request.getEndTime();
        }
        if (validTime == null && request.getValidSeconds() != null && request.getValidSeconds() > 0) {
            validTime = new Date(System.currentTimeMillis() + request.getValidSeconds() * 1000L);
        }
        if (validTime == null && trimToNull(request.getValidTimeStr()) != null) {
            try {
                validTime = parseDateTimeString(request.getValidTimeStr());
            } catch (Exception e) {
                log.warn("[开卡][{}] validTimeStr解析失败，使用默认有效期，validTimeStr={}", traceId, request.getValidTimeStr());
            }
        }
        if (validTime == null) {
            validTime = new Date(System.currentTimeMillis() + 86400 * 1000L);
        }
        context.setExtendStayTime(validTime);

        log.info("[开卡][{}] 通卡/楼层卡/楼栋卡上下文构建完成 storeId={}, roomId={}, orderId={}, validTime={}, validTimeStr={}",
                traceId, storeId, roomId, orderId, validTime, request.getValidTimeStr());
        return context;
    }

    private Date determineValidTime(RoomExtension roomExtension, Integer validSeconds) {
        if (validSeconds != null && validSeconds > 0) {
            return new Date(System.currentTimeMillis() + validSeconds * 1000L);
        }
        if (roomExtension != null && roomExtension.getExtendStayTime() != null) {
            return roomExtension.getExtendStayTime();
        }
        return new Date(System.currentTimeMillis() + 86400 * 1000L);
    }
}