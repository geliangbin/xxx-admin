package com.nexloko.lkl.module.hotel.service.app.card;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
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
    private CardRecordService cardRecordService;


    @Override
    public Map<String, Object> buildCard(RoomExtension roomExtension) {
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
            String fullCardNumber = normalizeFullCardNumber(rawCardNumber);
            List<String> cardNumbers = buildCardNumberCandidates(rawCardNumber);

            log.info("[开卡][{}] 解析入参 id={}, submitPhone={}, orderId={}, roomId={}, storeId={}, rawCardNumber={}, fullCardNumber={}, cardNumbers={}",
                    traceId, id, submitPhone, requestOrderId, roomId, storeId, rawCardNumber, fullCardNumber, cardNumbers);

            if (roomId == null) {
                log.warn("[开卡][{}] 参数错误：roomId为空，id={}, orderId={}, storeId={}, rawCardNumber={}",
                        traceId, id, requestOrderId, storeId, rawCardNumber);
                throw exception(PRODUCTION_CARD_ROOM_ID_REQUIRED);
            }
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
            if (requestOrderId == null) {
                log.warn("[开卡][{}] 参数错误：id和orderId都为空，无法定位开卡/制卡上下文。roomId={}, storeId={}, cardNumber={}",
                        traceId, roomId, storeId, fullCardNumber);
                throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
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

            RoomExtension roomExtension1 = findRoomExtensionForCard(id, storeId, roomId, requestOrderId, submitPhone);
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

            boolean directCardWithoutApply = roomExtension1.getId() == null;
            log.info("[开卡][{}] 开卡/制卡上下文准备完成 mode={}, extensionId={}, type={}, status={}, orderId={}, roomId={}, storeId={}, submitPhone={}, extendStayTime={}",
                    traceId, directCardWithoutApply ? "NO_EXTENSION_APPLY" : "EXTENSION_APPLY", roomExtension1.getId(), roomExtension1.getType(), roomExtension1.getStatus(), roomExtension1.getOrderId(),
                    roomExtension1.getRoomId(), roomExtension1.getStoreId(), roomExtension1.getSubmitPhone(), roomExtension1.getExtendStayTime());

            validateExtensionForWriteCard(traceId, roomExtension1, roomId, storeId);

            Integer issuedCount = cardRecordMapper.countByOrderRoomAndCardNumbers(
                    roomExtension1.getOrderId(), roomExtension1.getRoomId(), cardNumbers);
            boolean existingOrderCard = issuedCount != null && issuedCount > 0;
            String cardWriteMode = existingOrderCard ? "RENEW_CARD" : "NEW_CARD";
            log.info("[开卡][{}] 原卡记录校验结果 issuedCount={}, cardWriteMode={}, orderId={}, roomId={}, cardNumbers={}",
                    traceId, issuedCount, cardWriteMode, roomExtension1.getOrderId(), roomExtension1.getRoomId(), cardNumbers);
            if (!existingOrderCard) {
                log.warn("[开卡][{}] 当前卡号没有该订单/房间的历史制卡记录，本次按新卡制卡处理，不再强制要求先申请续房。orderId={}, roomId={}, cardNumbers={}",
                        traceId, roomExtension1.getOrderId(), roomExtension1.getRoomId(), cardNumbers);
            }

            String dateTime = formatDateTime(roomExtension1.getExtendStayTime());
            Integer alreadyRenewCount = cardRecordMapper.countByOrderRoomCardNumbersAndValidTime(
                    roomExtension1.getOrderId(), roomExtension1.getRoomId(), cardNumbers, dateTime);
            boolean sameValidCardRecordExists = alreadyRenewCount != null && alreadyRenewCount > 0;
            if (sameValidCardRecordExists) {
                cardWriteMode = "REWRITE_CARD";
            }
            log.info("[开卡][{}] 同有效期制卡记录校验 alreadyRenewCount={}, allowRewrite=true, cardWriteMode={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                    traceId, alreadyRenewCount, cardWriteMode, roomExtension1.getOrderId(), roomExtension1.getRoomId(), cardNumbers, dateTime);
            if (sameValidCardRecordExists) {
                log.warn("[开卡][{}] 当前卡片已存在该有效期写卡记录，本次仍允许重复生成写卡指令并重新写入实体卡；回调阶段刷新已存在制卡记录的操作时间、cmd、baseId、状态等信息。orderId={}, roomId={}, cardNumbers={}, validTime={}",
                        traceId, roomExtension1.getOrderId(), roomExtension1.getRoomId(), cardNumbers, dateTime);
            }

            RoomDO room = roomService.getRoom(roomExtension1.getRoomId(), roomExtension1.getStoreId());
            if (room == null) {
                log.warn("[开卡][{}] 房间不存在，roomId={}, storeId={}", traceId, roomExtension1.getRoomId(), roomExtension1.getStoreId());
                throw exception(ROOM_NOT_EXISTS);
            }

            StoreDO store = storeService.getStore(roomExtension1.getStoreId());
            if (store == null) {
                log.warn("[开卡][{}] 门店不存在，storeId={}", traceId, roomExtension1.getStoreId());
                throw exception(STORE_NOT_EXISTS);
            }
            String hotelUuid = normalizeHex(store.getCode());
            if (hotelUuid == null) {
                log.warn("[开卡][{}] 门店code为空或不是HEX，storeId={}, rawCode={}", traceId, store.getId(), store.getCode());
                throw exception(ROOM_CODE_NOT_EXISTS_OR_ERROR);
            }

            RoomDeviceBindDO mainLockBind = getActiveMainLockBindByRoomId(roomExtension1.getRoomId(), roomExtension1.getStoreId());
            if (mainLockBind == null || trimToNull(mainLockBind.getDeviceMac()) == null) {
                log.warn("[开卡][{}] 房间未绑定主门锁，roomId={}, storeId={}", traceId, roomExtension1.getRoomId(), roomExtension1.getStoreId());
                throw exception(PRODUCTION_CARD_ROOM_DEVICE_EMPTY);
            }
            String macValue = normalizeHex(mainLockBind.getDeviceMac());
            if (macValue == null || macValue.length() != 12) {
                log.warn("[开卡][{}] 门锁MAC格式错误，bindId={}, rawMac={}, macValue={}",
                        traceId, mainLockBind.getId(), mainLockBind.getDeviceMac(), macValue);
                throw exception(ROOM_MAC_ERROR);
            }

            String baseId = normalizeHex(store.getBaseIdCustomer());
            if (baseId == null || baseId.length() != 8) {
                baseId = LockUtil2.getUTCDateTime(formatDateTime(new Date()));
                log.info("[开卡][{}] 门店baseIdCustomer为空或格式错误，重新生成并更新 baseId={}, storeId={}, oldBaseId={}",
                        traceId, baseId, store.getId(), store.getBaseIdCustomer());
                storeMapper.updateStoreBaseIdCustomer(baseId, store.getId());
            }

            String header = "A4";
            String buildNum = "00";
            String floorNum = "0000";
            String functionMode = "04";
            String timeUTC = LockUtil2.getUTCDateTime(dateTime);
            String messageId = normalizeHex(roomService.messageCode(roomExtension1.getRoomId()));
            if (messageId == null || messageId.length() != 6) {
                log.warn("[开卡][{}] messageId格式错误，roomId={}, messageId={}", traceId, roomExtension1.getRoomId(), messageId);
                throw exception(ROOM_LOCK_MESSAGE_ID_ERROR);
            }
            if (timeUTC == null || timeUTC.length() != 8) {
                log.warn("[开卡][{}] 续住时间转换UTC失败，dateTime={}, timeUTC={}", traceId, dateTime, timeUTC);
                throw exception(ROOM_CONTINUE_DATE_TIME_ERROR);
            }

            String body = messageId + timeUTC + buildNum + floorNum + baseId + functionMode;
            String pwd = LockUtil2.secret(header + body + macValue + hotelUuid);
            byte crc = LockUtil2.calcCrc1(header, body + pwd);
            String crcStr = String.format("%02X", crc & 0xFF);
            String cmd = header + body + pwd + crcStr;

            log.info("[开卡][{}] 指令生成完成 extensionId={}, orderId={}, roomId={}, storeId={}, roomName={}, messageId={}, timeUTC={}, validTime={}, baseId={}, mac={}, hotelUuid={}, body={}, pwd={}, crc={}, cmd={}, cmdLength={}",
                    traceId, roomExtension1.getId(), roomExtension1.getOrderId(), roomExtension1.getRoomId(), roomExtension1.getStoreId(),
                    room.getNickNum(), messageId, timeUTC, dateTime, baseId, macValue, hotelUuid, body, pwd, crcStr, cmd, cmd.length());

            CardRecordDO card = new CardRecordDO();
            card.setId(null);
            card.setStoreId(store.getId());
            card.setExtensionId(roomExtension1.getId());
            card.setOrderId(roomExtension1.getOrderId());
            card.setRoomId(room.getId());
            card.setCardNumber(fullCardNumber);
            card.setType("nfc");
            card.setValidTime(roomExtension1.getExtendStayTime().toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
            card.setCreateTime(LocalDateTime.now());
            card.setBaseId(baseId);
            card.setCmd(cmd);
            card.setStatus(1);
            card.setUpdater(directCardWithoutApply ? "小程序NFC无续房申请制卡/开卡" : "小程序NFC开卡写卡");

            Map<String, Object> map = new HashMap<String, Object>();
            map.put("cmd", cmd);
            map.put("sector", "5");
            map.put("sectorPassword", "FFFFFFFFFFFF");
            map.put("card", card);
            map.put("extensionId", roomExtension1.getId());
            map.put("hasExtensionApply", !directCardWithoutApply);
            map.put("cardWriteMode", cardWriteMode);
            map.put("sameValidCardRecordExists", sameValidCardRecordExists);
            map.put("allowRewrite", true);
            map.put("cardNumbers", cardNumbers);
            map.put("traceId", traceId);

            long cost = System.currentTimeMillis() - startTime;
            log.info("[开卡][{}] 接口处理成功，耗时={}ms，mode={}, extensionId={}, orderId={}, roomId={}, cardNumber={}, cardNumbers={}",
                    traceId, cost, cardWriteMode, roomExtension1.getId(), roomExtension1.getOrderId(), roomExtension1.getRoomId(), fullCardNumber, cardNumbers);
            log.info("====================【开卡接口结束：成功 traceId={}】====================", traceId);

            return map;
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

            log.info("[开卡成功回调][{}] 解析入参 extensionId={}, hotelId={}, orderId={}, roomId={}, rawCardNumber={}, fullCardNumber={}, cardNumbers={}, validTime={}, cmd={}, baseId={}, status={}",
                    traceId, extensionId, hotelId, orderId, roomId, cardRecord.getCardNumber(), fullCardNumber, cardNumbers, validTime,
                    cardRecord.getCmd(), cardRecord.getBaseId(), cardRecord.getStatus());

            if (orderId == null) {
                log.warn("[开卡成功回调][{}] 参数错误：orderId为空，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
            }
            if (roomId == null) {
                log.warn("[开卡成功回调][{}] 参数错误：roomId为空，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(ROOM_ID_REQUIRED);
            }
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
            Integer count = cardRecordMapper.countByOrderRoomCardNumbersAndValidTime(orderId, roomId, cardNumbers, dateTime);
            log.info("[开卡成功回调][{}] 幂等查询结果 count={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                    traceId, count, orderId, roomId, cardNumbers, dateTime);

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
        if (cardRecord == null || trimToNull(cardRecord.getCmd()) == null) {
            return null;
        }
        try {
            JSONObject jsonObject = new JSONObject();
            jsonObject.put("type", "writecard");

            JSONArray dataArray = new JSONArray();
            JSONObject sectorObject = new JSONObject();
            sectorObject.put("sector", 5);

            JSONArray cmdDataArray = new JSONArray();
            String cmd = cardRecord.getCmd();
            int cmdLen = cmd.length();

            cmdDataArray.add(cmd.substring(0, Math.min(32, cmdLen)));
            cmdDataArray.add(cmd.substring(Math.min(32, cmdLen), Math.min(64, cmdLen)));
            cmdDataArray.add(cmd.substring(Math.min(64, cmdLen), Math.min(96, cmdLen)));

            sectorObject.put("data", cmdDataArray);
            sectorObject.put("sector_pwd", "FFFFFFFFFFFFFFFF");

            dataArray.add(sectorObject);
            jsonObject.put("data", dataArray);

            return jsonObject.toJSONString();
        } catch (Exception e) {
            log.warn("[开卡成功回调] 构建cardContent异常 cmd={}", cardRecord.getCmd(), e);
            return null;
        }
    }
}