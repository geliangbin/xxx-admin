package com.nexloko.lkl.module.hotel.service.app.card;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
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
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.roomextension.RoomExtensionService;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import com.nexloko.lkl.module.hotel.util.LockUtil5;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import com.nexloko.lkl.module.system.dal.redis.oauth2.OAuth2AccessTokenRedisDAO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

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
    private UserStoreService userStoreService;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private OAuth2AccessTokenRedisDAO oAuth2AccessTokenRedisDAO;

    @Resource
    private AdminUserApi adminUserApi;

    /** 同一张卡同一订单开卡请求，2 秒内只允许处理一次。 */
    private static final long CARD_REPEAT_INTERVAL_MS = 2000L;

    private static final ConcurrentHashMap<String, Long> CARD_REQUEST_LOCK = new ConcurrentHashMap<String, Long>();

    /** B 端小程序/后台入口 NFC 制卡来源。 */
    private static final String CARD_SOURCE_B_NFC = "B端NFC制卡";

    /** 历史手机 NFC 制卡来源值：旧代码曾保存为“手机NFC制卡”。 */
    private static final String CARD_SOURCE_MOBILE_NFC_OLD = "手机NFC制卡";

    /** 历史手机 NFC 制卡来源值：更早版本曾保存为 nfc。 */
    private static final String CARD_SOURCE_MOBILE_NFC_LEGACY = "nfc";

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

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Override
    public DeleteProductionCardRespVO buildCard(RoomExtension roomExtension) {
        requireStorePermission(roomExtension == null ? null : roomExtension.getStoreId());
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

            boolean isRoomCard = cardType == null || "ROOM_CARD".equals(cardType);
            boolean isFloorCard = "FLOOR_CARD".equals(cardType);
            boolean isBuildingCard = "BUILDING_CARD".equals(cardType);
            boolean isMasterCard = "MASTER_CARD".equals(cardType);

            String fullCardNumber = normalizeFullCardNumber(rawCardNumber);
            List<String> cardNumbers = buildCardNumberCandidates(rawCardNumber);

            log.info(
                    "[开卡][{}] 解析入参 id={}, submitPhone={}, orderId={}, roomId={}, storeId={}, rawCardNumber={}, fullCardNumber={}, cardNumbers={}, cardType={}, functionMode={}",
                    traceId, id, submitPhone, requestOrderId, roomId, storeId, rawCardNumber, fullCardNumber,
                    cardNumbers, cardType, functionMode);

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

            String repeatKey = "new_card:" + storeId + ":" + roomId + ":" + String.valueOf(id) + ":"
                    + String.valueOf(requestOrderId) + ":" + fullCardNumber;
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
                    log.warn(
                            "[开卡][{}] 未查询到续住申请，准备按无申请模式制卡/开卡。id={}, storeId={}, roomId={}, orderId={}, submitPhone={}, cardNumbers={}",
                            traceId, id, storeId, roomId, requestOrderId, submitPhone, cardNumbers);
                    roomExtension1 = buildDirectCardContext(traceId, roomExtension, storeId, roomId, requestOrderId,
                            submitPhone);
                    if (roomExtension1 == null) {
                        log.warn(
                                "[开卡][{}] 无申请模式上下文构建失败，orderId={}, roomId={}, storeId={}, extendStayTime={}, cardNumbers={}",
                                traceId, requestOrderId, roomId, storeId, roomExtension.getExtendStayTime(),
                                cardNumbers);
                        throw exception(ROOM_CONTINUE_NOT_EXISTS);
                    }
                }
            } else {
                roomExtension1 = buildUniversalCardContext(traceId, roomExtension, storeId, roomId, requestOrderId);
            }

            boolean directCardWithoutApply = roomExtension1 == null || roomExtension1.getId() == null;
            log.info(
                    "[开卡][{}] 开卡/制卡上下文准备完成 mode={}, extensionId={}, type={}, status={}, orderId={}, roomId={}, storeId={}, submitPhone={}, extendStayTime={}",
                    traceId, directCardWithoutApply ? "NO_EXTENSION_APPLY" : "EXTENSION_APPLY",
                    roomExtension1 != null ? roomExtension1.getId() : null,
                    roomExtension1 != null ? roomExtension1.getType() : null,
                    roomExtension1 != null ? roomExtension1.getStatus() : null,
                    roomExtension1 != null ? roomExtension1.getOrderId() : null,
                    roomExtension1 != null ? roomExtension1.getRoomId() : null,
                    roomExtension1 != null ? roomExtension1.getStoreId() : null,
                    roomExtension1 != null ? roomExtension1.getSubmitPhone() : null,
                    roomExtension1 != null ? roomExtension1.getExtendStayTime() : null);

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
            log.info(
                    "[开卡][{}] 同有效期制卡记录校验 alreadyRenewCount={}, allowRewrite=true, cardWriteMode={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                    traceId, alreadyRenewCount, cardWriteMode, actualOrderId, actualRoomId, cardNumbers, dateTime);
            if (sameValidCardRecordExists) {
                log.warn(
                        "[开卡][{}] 当前卡片已存在该有效期写卡记录，本次仍允许重复生成写卡指令并重新写入实体卡；回调阶段刷新已存在制卡记录的操作时间、cmd、baseId、状态等信息。orderId={}, roomId={}, cardNumbers={}, validTime={}",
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

            String actualBaseId = reqBaseId;
            if (actualBaseId == null) {
                if (isRoomCard) {
                    actualBaseId = normalizeHex(store.getBaseIdCustomer());
                } else if (isFloorCard) {
                    actualBaseId = normalizeHex(store.getBaseIdFloor());
                } else if (isBuildingCard) {
                    actualBaseId = normalizeHex(store.getBaseIdBuild());
                } else {
                    actualBaseId = normalizeHex(store.getBaseIdGeneral());
                }
                if (actualBaseId == null || actualBaseId.length() != 8) {
                    actualBaseId = LockUtil2.getUTCDateTime(formatDateTime(new Date()));
                    log.info("[开卡][{}] 门店基准ID为空或格式错误，重新生成并更新 baseId={}, storeId={}, type={}",
                            traceId, actualBaseId, store.getId(), cardType);
                    if (isRoomCard) {
                        storeMapper.updateStoreBaseIdCustomer(actualBaseId, store.getId());
                    } else {
                        storeMapper.updateBaseIdGeneral(store.getId(), actualBaseId);
                    }
                }
            }
            String buildingHex;
            String floorHex;

            if (isRoomCard) {
                buildingHex = "00";
                floorHex = "0000";
            } else if (isMasterCard) {
                buildingHex = "FF";
                floorHex = "FFFF";
            } else if (isFloorCard) {
                // 楼层卡：floor 参数格式为 buildId-floorId,buildId-floorId 或 buildId-floorId
                // 例如：30-497,30-501,30-495,30-503 或 30-497
                buildingHex = calculateFloorCardBuildingHex(storeId, floor);
                floorHex = calculateFloorCardFloorHex(storeId, floor);
            } else if (isBuildingCard) {
                // 楼栋卡：build 参数格式为 buildId,buildId 或 buildId
                // 例如：30,34 或 30
                buildingHex = calculateBuildingCardBuildingHex(storeId, building);
                floorHex = "0000";
            } else {
                buildingHex = "00";
                floorHex = "FFFF";
            }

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

            // 扇区与扇区密码按门店配置动态读取，与写卡日志（buildCardContent）、删卡指令同源；
            // 门店未配置时由 CardWriteConfigUtil 回退默认值（5 / FFFFFFFFFFFF）。
            int cardSector = CardWriteConfigUtil.resolveCardSector(store);
            String sectorPassword = normalizeMifareKeyHex(CardWriteConfigUtil.resolveCardSectorPwd(store));
            log.info("[开卡][{}] 门店写卡配置 sector={}, sectorPassword={}, storeId={}",
                    traceId, cardSector, sectorPassword, storeId);

            log.info(
                    "[开卡][{}] 指令生成完成 cardType={}, functionMode={}, extensionId={}, orderId={}, roomId={}, storeId={}, roomName={}, messageId={}, timeUTC={}, validTime={}, baseId={}, mac={}, hotelUuid={}, building={}, floor={}, body={}, pwd={}, crc={}, cmd={}, cmdLength={}",
                    traceId, cardType, actualFunctionMode, roomExtension1 != null ? roomExtension1.getId() : null,
                    actualOrderId, actualRoomId, storeId,
                    room != null ? room.getNickNum() : null, messageId, timeUTC, dateTime, actualBaseId, macValue,
                    hotelUuid, buildingHex, floorHex, body, pwd, crcStr, cmd, cmd.length());

            CardRecordDO card = new CardRecordDO();
            card.setId(null);
            card.setStoreId(store.getId());
            card.setExtensionId(roomExtension1 != null ? roomExtension1.getId() : null);
            card.setOrderId(actualOrderId);
            card.setRoomId(actualRoomId);
            card.setCardNumber(fullCardNumber);
            card.setType(CARD_SOURCE_B_NFC);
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
                blockDataList.add(LockUtil2.rightPadHex(sectorPassword, 32));
            }

            WriteCardSectorDataVO sectorDataVO = new WriteCardSectorDataVO();
            sectorDataVO.setSector(cardSector);
            sectorDataVO.setData(blockDataList);
            sectorDataVO.setSectorPwd(sectorPassword);
            // 门店改密前保留的旧密码下发给小程序，加入扇区认证候选，用于覆盖旧密码制作的卡片。
            // 门店未改过密码（preCardSectorPwd 为空）时，回退用当前扇区密码 cardSectorPwd 作为旧密码下发。
            String preSectorPwdRaw = store == null ? null : store.getPreCardSectorPwd();
            String preSectorPwd = StrUtil.isBlank(preSectorPwdRaw)
                    ? sectorPassword
                    : normalizeMifareKeyHex(preSectorPwdRaw);
            sectorDataVO.setPreSectorPwd(preSectorPwd);

            DeleteProductionCardRespVO respVO = new DeleteProductionCardRespVO();
            respVO.setType("writecard");
            respVO.setData(Collections.singletonList(sectorDataVO));

            long cost = System.currentTimeMillis() - startTime;
            log.info(
                    "[开卡][{}] 接口处理成功，耗时={}ms，cardType={}, functionMode={}, mode={}, extensionId={}, orderId={}, roomId={}, cardNumber={}, cardNumbers={}",
                    traceId, cost, cardType, actualFunctionMode, cardWriteMode,
                    roomExtension1 != null ? roomExtension1.getId() : null, actualOrderId, actualRoomId, fullCardNumber,
                    cardNumbers);
            log.info("====================【开卡接口结束：成功 traceId={}】====================", traceId);

            return respVO;
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - startTime;
            log.error("[开卡][{}] 接口异常，耗时={}ms，入参 roomExtension={}", traceId, cost, JSON.toJSONString(roomExtension), e);
            log.info("====================【开卡接口结束：异常 traceId={}】====================", traceId);
            throw exception(CARD_API_ERROR);
        }
    }

    private void validateExtensionForWriteCard(String traceId, RoomExtension roomExtension, Long requestRoomId,
            Long requestStoreId) {
        if (roomExtension.getOrderId() == null) {
            log.warn("[开卡][{}] 申请orderId为空，extensionId={}", traceId, roomExtension.getId());
            throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
        }
        if (roomExtension.getRoomId() == null) {
            log.warn("[开卡][{}] 申请roomId为空，extensionId={}, orderId={}", traceId, roomExtension.getId(),
                    roomExtension.getOrderId());
            throw exception(PRODUCTION_CARD_ROOM_NOT_EXISTS);
        }
        if (roomExtension.getStoreId() == null) {
            log.warn("[开卡][{}] 申请storeId为空，extensionId={}, orderId={}", traceId, roomExtension.getId(),
                    roomExtension.getOrderId());
            throw exception(PRODUCTION_CARD_STORE_NOT_EXISTS);
        }
        // //房间不匹配
        // if (!roomExtension.getRoomId().equals(requestRoomId)) {
        // log.warn("[开卡][{}] 请求roomId和开卡申请roomId不一致，requestRoomId={},
        // extensionRoomId={}, extensionId={}",
        // traceId, requestRoomId, roomExtension.getRoomId(), roomExtension.getId());
        // throw exception(PRODUCTION_CARD_STORE_ROOM_NOT_MATCH);
        //
        // }
        if (!roomExtension.getStoreId().equals(requestStoreId)) {
            log.warn("[开卡][{}] 请求storeId和续住申请storeId不一致，requestStoreId={}, extensionStoreId={}, extensionId={}",
                    traceId, requestStoreId, roomExtension.getStoreId(), roomExtension.getId());
            throw exception(PRODUCTION_CARD_STORE_NOT_MATCH);
        }
        // if (roomExtension.getId() != null && roomExtension.getType() != null &&
        // !Integer.valueOf(1).equals(roomExtension.getType())) {
        // log.warn("[开卡][{}] 申请类型不是续住，extensionId={}, type={}", traceId,
        // roomExtension.getId(), roomExtension.getType());
        // return new ResponseEntity<ResultResponse>(new ResultResponse(400,
        // "当前申请不是续住申请，不能开卡"), HttpStatus.OK);
        // }
        if (roomExtension.getId() != null && roomExtension.getStatus() != null
                && !Integer.valueOf(0).equals(roomExtension.getStatus())) {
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
    private RoomExtension buildDirectCardContext(String traceId, RoomExtension request, Long requestStoreId,
            Long requestRoomId, Long requestOrderId, String submitPhone) {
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
        direct.setBeginTime(liveOrder == null ? request.getBeginTime()
                : Date.from(liveOrder.getLiveInAt().atZone(ZoneId.systemDefault()).toInstant()));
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
    private RoomExtension findRoomExtensionForCard(Long id, Long storeId, Long roomId, Long orderId,
            String submitPhone) {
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
        return prefix + "-" + System.currentTimeMillis() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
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

    private void requireStorePermission(Long storeId) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    private void validateCallbackTarget(CardRecordDO record) {
        requireStorePermission(record == null ? null : record.getStoreId());
        if (record.getOrderId() != null) {
            LiveOrderDO order = liveOrderMapper.selectById(record.getOrderId());
            if (order == null || Boolean.TRUE.equals(order.getDeleted())
                    || !Objects.equals(order.getStoreId(), record.getStoreId())
                    || (record.getRoomId() != null && !Objects.equals(order.getRoomId(), record.getRoomId()))) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
        }
        if (record.getRoomId() != null) {
            RoomDO room = roomMapper.selectById(record.getRoomId());
            if (room == null || Boolean.TRUE.equals(room.getDeleted())
                    || !Objects.equals(room.getStoreId(), record.getStoreId())) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
        }
        if (record.getExtensionId() != null) {
            RoomExtensionDO extension = roomExtensionMapper.selectById(record.getExtensionId());
            if (extension == null || Boolean.TRUE.equals(extension.getDeleted())
                    || !Objects.equals(extension.getStoreId(), record.getStoreId())
                    || !Objects.equals(extension.getOrderId(), record.getOrderId())
                    || !Objects.equals(extension.getRoomId(), record.getRoomId())) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
        }
    }

    @Transactional
    public Boolean cardCallBack(CardRecordDO cardRecord) {
        // These checks precede insert, rewrite/invalidation, and extension state
        // updates.
        validateCallbackTarget(cardRecord);
        long startTime = System.currentTimeMillis();
        String traceId = buildTraceId("NEW-CARD-BACK");
        log.info("====================【开卡成功回调开始 traceId={}】====================", traceId);

        try {
            log.info("[开卡成功回调][{}] 原始入参 cardRecord={}", traceId, JSON.toJSONString(cardRecord));

            if (cardRecord == null) {
                throw exception(PRODUCTION_CARD_REQ_EMPTY);
            }
            if (cardRecord.getValidTime() == null) {
                log.warn("[开卡成功回调][{}] 参数错误：validTime为空，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(WRITE_CARD_VALID_TIME_REQUIRED);
            }

            Long extensionId = cardRecord.getExtensionId();
            Long orderId = cardRecord.getOrderId();
            Long roomId = cardRecord.getRoomId();
            Long hotelId = cardRecord.getStoreId();
            String fullCardNumber = normalizeFullCardNumber(cardRecord.getCardNumber());
            List<String> cardNumbers = buildCardNumberCandidates(cardRecord.getCardNumber());
            Date validTime = Date.from(cardRecord.getValidTime().atZone(ZoneId.systemDefault()).toInstant());

            boolean isUniversalCard = orderId == null && roomId == null;

            log.info(
                    "[开卡成功回调][{}] 解析入参 extensionId={}, hotelId={}, orderId={}, roomId={}, rawCardNumber={}, fullCardNumber={}, cardNumbers={}, validTime={}, cmd={}, baseId={}, status={}, isUniversalCard={}",
                    traceId, extensionId, hotelId, orderId, roomId, cardRecord.getCardNumber(), fullCardNumber,
                    cardNumbers, validTime,
                    cardRecord.getCmd(), cardRecord.getBaseId(), cardRecord.getStatus(), isUniversalCard);

            if (hotelId == null) {
                log.warn("[开卡成功回调][{}] 参数错误：storeId为空，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(STORE_ID_REQUIRED);
            }
            if (fullCardNumber == null || cardNumbers.isEmpty()) {
                log.warn("[开卡成功回调][{}] 参数错误：卡号为空或格式错误，cardRecord={}", traceId, JSON.toJSONString(cardRecord));
                throw exception(PRODUCTION_CARD_CARD_NUMBER_EMPTY_ERROR);
            }
            if (!isUniversalCard && (orderId == null || roomId == null)) {
                log.warn("[开卡成功回调][{}] 参数错误：房卡回调缺少orderId或roomId，orderId={}, roomId={}, cardNumber={}",
                        traceId, orderId, roomId, fullCardNumber);
                throw exception(PRODUCTION_CARD_ORDER_NOT_EXISTS);
            }
            if (trimToNull(cardRecord.getCmd()) == null) {
                log.warn("[开卡成功回调][{}] 参数错误：cmd为空，orderId={}, roomId={}, cardNumber={}", traceId, orderId, roomId,
                        fullCardNumber);
                throw exception(CARD_ANALYSIS_CMD_REQUIRED);
            }

            String dateTime = formatDateTime(validTime);
            Integer count = isUniversalCard
                    ? cardRecordMapper.countByStoreCardNumbersAndValidTime(hotelId, cardNumbers, dateTime)
                    : cardRecordMapper.countByOrderRoomCardNumbersAndValidTime(orderId, roomId, cardNumbers, dateTime);
            log.info(
                    "[开卡成功回调][{}] 幂等查询结果 count={}, isUniversalCard={}, hotelId={}, orderId={}, roomId={}, cardNumbers={}, validTime={}",
                    traceId, count, isUniversalCard, hotelId, orderId, roomId, cardNumbers, dateTime);

            prepareMobileNfcCardRecordForInsert(cardRecord, fullCardNumber);

            boolean writeSuccess = cardRecord.getStatus() == null || Integer.valueOf(1).equals(cardRecord.getStatus());
            cardRecord.setStatus(writeSuccess ? 1 : cardRecord.getStatus());

            cardRecord.setCardContent(appendWriteResultToCardContent(
                    cardRecord.getCardContent(),
                    writeSuccess,
                    writeSuccess ? "写卡成功" : StrUtil.blankToDefault(cardRecord.getRemark(), "手机NFC写卡失败"),
                    null,
                    null));

            cardRecordMapper.insert(cardRecord);

            if (writeSuccess) {
                int rewriteCount = cardRecordMapper.rewriteEffectiveByStoreIdAndCardNumbers(
                        hotelId,
                        cardNumbers,
                        2,
                        cardRecord.getId());
                log.info(
                        "[开卡成功回调][{}] 手机NFC写卡成功，旧生效记录已改为已重制 rewriteCount={}, newRecordId={}, storeId={}, cardNumbers={}",
                        traceId, rewriteCount, cardRecord.getId(), hotelId, cardNumbers);
                markRoomExtensionCardSuccess(cardRecord, "手机NFC写卡成功回调", traceId);
            } else {
                log.info(
                        "[开卡成功回调][{}] 手机NFC回调为非成功状态，仅保存本次记录，不重制旧生效卡 newRecordId={}, status={}, storeId={}, cardNumbers={}",
                        traceId, cardRecord.getId(), cardRecord.getStatus(), hotelId, cardNumbers);
            }

            long cost = System.currentTimeMillis() - startTime;
            log.info(
                    "[开卡成功回调][{}] 接口处理成功，耗时={}ms，extensionId={}, orderId={}, roomId={}, cardNumber={}, newRecordId={}, status={}",
                    traceId, cost, extensionId, orderId, roomId, fullCardNumber, cardRecord.getId(),
                    cardRecord.getStatus());
            log.info("====================【开卡成功回调结束：成功 traceId={}】====================", traceId);
            return true;
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - startTime;
            log.error("[开卡成功回调][{}] 接口异常，耗时={}ms，入参 cardRecord={}", traceId, cost, JSON.toJSONString(cardRecord), e);
            log.info("====================【开卡成功回调结束：异常 traceId={}】====================", traceId);
            throw exception(CARD_API_ERROR);
        }
    }

    private void prepareMobileNfcCardRecordForInsert(CardRecordDO cardRecord, String fullCardNumber) {
        cardRecord.setId(null);
        cardRecord.setCardNumber(fullCardNumber);
        cardRecord.setType(normalizeCardSource(cardRecord.getType()));
        // B 端 NFC 制卡不写备注，避免和 C 端“客人自助续卡”混在一起。
        cardRecord.setRemark(null);

        if (cardRecord.getCreateTime() == null) {
            cardRecord.setCreateTime(LocalDateTime.now());
        }
        if (trimToNull(cardRecord.getUpdater()) == null) {
            cardRecord.setUpdater(SecurityFrameworkUtils.getLoginUsername());
        }
        if (trimToNull(cardRecord.getCreator()) == null) {
            cardRecord.setCreator(SecurityFrameworkUtils.getLoginUsername());
        }

        String normalizedCardType = normalizeCardTypeForRecord(cardRecord.getCardType());
        String normalizedPermission = normalizePermissionForRecord(cardRecord.getPermission(),
                cardRecord.getCardType());
        cardRecord.setCardType(normalizedCardType);
        cardRecord.setPermission(normalizedPermission);

        if (cardRecord.getCardContent() == null) {
            cardRecord.setCardContent(buildCardContent(cardRecord));
        }

        String cmd = trimToNull(cardRecord.getCmd());
        if (cmd != null && cmd.length() >= 32 && trimToNull(cardRecord.getBaseId()) == null) {
            cardRecord.setBaseId(cmd.substring(24, 32));
        }

        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null && trimToNull(user.getUsername()) != null) {
                String name = user.getUsername();
                cardRecord.setCreator(name);
                cardRecord.setUpdater(name);
            }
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
                    .eq(RoomExtensionDO::getStoreId, cardRecord.getStoreId())
                    .eq(RoomExtensionDO::getOrderId, cardRecord.getOrderId())
                    .eq(RoomExtensionDO::getRoomId, cardRecord.getRoomId())
                    .eq(RoomExtensionDO::getStatus, 0));
            log.info(
                    "[开卡成功回调][{}] 按extensionId更新续住申请状态完成 updated={}, extensionId={}, orderId={}, roomId={}, storeId={}, validTime={}",
                    traceId, updated, cardRecord.getExtensionId(), cardRecord.getOrderId(), cardRecord.getRoomId(),
                    cardRecord.getStoreId(), cardRecord.getValidTime());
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
                    traceId, cardRecord.getOrderId(), cardRecord.getRoomId(), cardRecord.getStoreId(),
                    cardRecord.getValidTime());
            return;
        }
        log.info("[开卡成功回调][{}] 按订单房间更新续住申请状态完成 updated={}, orderId={}, roomId={}, storeId={}, validTime={}",
                traceId, updated, cardRecord.getOrderId(), cardRecord.getRoomId(), cardRecord.getStoreId(),
                cardRecord.getValidTime());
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
                .set(CardRecordDO::getType, normalizeCardSource(cardRecord.getType()))
                .set(CardRecordDO::getRemark, null)
                .set(CardRecordDO::getCardType, normalizeCardTypeForRecord(cardRecord.getCardType()))
                .set(CardRecordDO::getPermission,
                        normalizePermissionForRecord(cardRecord.getPermission(), cardRecord.getCardType()))
                .set(CardRecordDO::getStatus, cardRecord.getStatus() == null ? 1 : cardRecord.getStatus())
                .set(CardRecordDO::getUpdater, trimToNull(updateBy) == null ? "小程序NFC重复写卡成功回调" : updateBy)
                .set(CardRecordDO::getCardContent,
                        trimToNull(cardRecord.getCardContent()) == null ? buildCardContent(cardRecord)
                                : trimToNull(cardRecord.getCardContent()));

        String baseId = trimToNull(cardRecord.getBaseId());
        if (baseId != null) {
            updateWrapper.set(CardRecordDO::getBaseId, baseId);
        }

        int updated = cardRecordMapper.update(null, updateWrapper);
        log.info(
                "[开卡成功回调][{}] 刷新已存在制卡记录完成 updated={}, orderId={}, roomId={}, cardNumbers={}, validTime={}, cmd={}, baseId={}",
                traceId, updated, cardRecord.getOrderId(), cardRecord.getRoomId(), cardNumbers, dateTime,
                cardRecord.getCmd(), baseId);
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

            // 写卡日志中的扇区与扇区密码按门店配置动态读取，与发卡接口下发值保持一致；
            // 门店不存在或未配置时回退到 CardWriteConfigUtil 默认值，避免日志与真实写卡不一致。
            int cardSector = CardWriteConfigUtil.DEFAULT_CARD_SECTOR;
            String sectorPwd = normalizeMifareKeyHex(CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD);
            Long storeId = cardRecord.getStoreId();
            if (storeId != null) {
                StoreDO store = storeMapper.selectById(storeId);
                cardSector = CardWriteConfigUtil.resolveCardSector(store);
                sectorPwd = normalizeMifareKeyHex(CardWriteConfigUtil.resolveCardSectorPwd(store));
            }

            JSONArray dataArray = new JSONArray();
            JSONObject sectorObject = new JSONObject();
            sectorObject.put("sector", cardSector);

            JSONArray cmdDataArray = new JSONArray();
            String cmd = cardRecord.getCmd();
            int cmdLen = cmd.length();

            cmdDataArray.add(cmd.substring(0, Math.min(32, cmdLen)));
            cmdDataArray.add(cmd.substring(Math.min(32, cmdLen), Math.min(64, cmdLen)));
            cmdDataArray.add(cmd.substring(Math.min(64, cmdLen), Math.min(96, cmdLen)));

            sectorObject.put("data", cmdDataArray);
            sectorObject.put("sector_pwd", sectorPwd);

            dataArray.add(sectorObject);
            jsonObject.put("data", dataArray);

            return jsonObject.toJSONString();
        } catch (Exception e) {
            log.warn("[开卡成功回调] 构建cardContent异常 cmd={}", cardRecord.getCmd(), e);
            return null;
        }
    }

    private String appendWriteResultToCardContent(String cardContent,
            boolean success,
            String message,
            String localCode,
            String localRaw) {
        JSONObject json;
        try {
            json = StrUtil.isBlank(cardContent) ? new JSONObject() : JSON.parseObject(cardContent);
        } catch (Exception ex) {
            json = new JSONObject();
            json.put("originCardContent", cardContent);
        }

        String safeMessage = StrUtil.blankToDefault(message, success ? "写卡成功" : "写卡失败");
        boolean pending = !success && (safeMessage.contains("等待") || safeMessage.contains("待"));
        json.put("writeSuccess", success);
        json.put("writeStatus", pending ? "PENDING" : (success ? "SUCCESS" : "FAIL"));
        json.put("writeMessage", safeMessage);
        if (StrUtil.isNotBlank(localCode)) {
            json.put("localCode", localCode);
        }
        if (StrUtil.isNotBlank(localRaw)) {
            json.put("localRaw", localRaw);
        }
        json.put("writeResultTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return json.toString();
    }

    private String determineFunctionMode(String cardType, String functionMode) {
        if (trimToNull(functionMode) != null) {
            return functionMode.toUpperCase();
        }

        String type = trimToNull(cardType);
        if (type == null) {
            type = "ROOM_CARD";
        }
        switch (type) {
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
        return normalizeCardTypeForRecord(cardType);
    }

    private String convertCardTypeToChinese(String cardType) {
        return normalizeCardTypeForRecord(cardType);
    }

    private String normalizeCardSource(String source) {
        String value = trimToNull(source);
        if (value == null
                || CARD_SOURCE_MOBILE_NFC_LEGACY.equalsIgnoreCase(value)
                || CARD_SOURCE_MOBILE_NFC_OLD.equals(value)) {
            return CARD_SOURCE_B_NFC;
        }
        return value;
    }

    private String normalizeCardTypeForRecord(String cardType) {
        String value = trimToNull(cardType);
        if (value == null) {
            return "制作房卡";
        }
        switch (value) {
            case "ROOM_CARD":
            case "房卡":
            case "普通房卡":
            case "制作房卡应急卡":
            case "制作房卡普通卡":
            case "制作房卡":
                return "制作房卡";
            case "FLOOR_CARD":
            case "制作楼层卡":
            case "制作楼层卡应急卡":
            case "楼层卡应急卡":
            case "楼层卡普通卡":
            case "楼层卡":
                return "楼层卡";
            case "BUILDING_CARD":
            case "制作楼栋卡":
            case "制作楼栋卡应急卡":
            case "楼栋卡应急卡":
            case "楼栋卡普通卡":
            case "楼栋卡":
                return "楼栋卡";
            case "MASTER_CARD":
            case "制作通卡":
            case "制作通卡应急卡":
            case "全通卡":
            case "通卡应急卡":
            case "通卡普通卡":
            case "通卡":
                return "通卡";
            case "普通卡":
            case "应急卡":
                return "制作房卡";
            case "离线制作房卡":
            case "离线制客房卡":
                return "离线制客房卡";
            default:
                if (value.contains("楼层")) {
                    return "楼层卡";
                }
                if (value.contains("楼栋")) {
                    return "楼栋卡";
                }
                if (value.contains("通卡") || value.contains("全通")) {
                    return "通卡";
                }
                if (value.contains("房卡")) {
                    return "制作房卡";
                }
                return value;
        }
    }

    private String normalizePermissionForRecord(String permission, String cardType) {
        String value = trimToNull(permission);
        if ("普通卡".equals(value) || "应急卡".equals(value)) {
            return value;
        }
        String type = trimToNull(cardType);
        if (type != null && type.contains("应急")) {
            return "应急卡";
        }
        return "普通卡";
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

    private RoomExtension buildUniversalCardContext(String traceId, RoomExtension request, Long storeId, Long roomId,
            Long orderId) {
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

    /**
     * 计算楼层卡的楼栋标识 (bit掩码)
     * floor 参数格式：buildId-floorId,buildId-floorId 或 buildId-floorId
     */
    private String calculateFloorCardBuildingHex(Long storeId, String floorParam) {
        if (StrUtil.isBlank(floorParam)) {
            return "00";
        }
        try {
            List<Integer> allBuildCodeList = buildMapper.selectListByStoreId(storeId)
                    .stream()
                    .map(BuildDO::getCode)
                    .filter(c -> StrUtil.isNotBlank(c))
                    .map(c -> Integer.parseInt(c.trim()))
                    .collect(Collectors.toList());

            Set<Integer> selectedBuildCodes = new LinkedHashSet<>();
            String[] floorArr = floorParam.split(",");
            for (String item : floorArr) {
                if (StrUtil.isBlank(item) || !item.contains("-")) {
                    continue;
                }
                String[] arr = item.split("-");
                if (arr.length != 2) {
                    continue;
                }
                Long buildId = Long.parseLong(arr[0].trim());
                BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
                if (build != null && StrUtil.isNotBlank(build.getCode())) {
                    selectedBuildCodes.add(Integer.parseInt(build.getCode().trim()));
                }
            }

            if (selectedBuildCodes.isEmpty()) {
                return "00";
            }

            List<Integer> selectedList = new ArrayList<>(selectedBuildCodes);
            Collections.sort(selectedList);
            Collections.sort(allBuildCodeList);
            return LockUtil5.buildCalculate(allBuildCodeList, selectedList);
        } catch (Exception e) {
            log.warn("[开卡] 计算楼层卡楼栋标识异常 storeId={}, floor={}", storeId, floorParam, e);
            return "00";
        }
    }

    /**
     * 计算楼层卡的楼层标识 (bit掩码)
     * floor 参数格式：buildId-floorId,buildId-floorId 或 buildId-floorId
     */
    private String calculateFloorCardFloorHex(Long storeId, String floorParam) {
        if (StrUtil.isBlank(floorParam)) {
            return "FFFF";
        }
        try {
            // 解析第一个楼层项，获取楼栋code
            String[] floorArr = floorParam.split(",");
            if (floorArr.length == 0 || StrUtil.isBlank(floorArr[0]) || !floorArr[0].contains("-")) {
                return "FFFF";
            }
            String[] firstArr = floorArr[0].split("-");
            Long buildId = Long.parseLong(firstArr[0].trim());
            BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
            if (build == null || StrUtil.isBlank(build.getCode())) {
                return "FFFF";
            }

            // 查询该楼栋下所有楼层
            List<FloorDO> allFloors = floorMapper.selectListByStoreIdAndBuildId(storeId, build.getId());
            List<Integer> allFloorNumbers = allFloors.stream()
                    .filter(f -> f.getFloorNumber() != null)
                    .map(f -> f.getFloorNumber())
                    .collect(Collectors.toList());

            // 解析选中的楼层
            Set<Integer> selectedFloorNumbers = new LinkedHashSet<>();
            for (String item : floorArr) {
                if (StrUtil.isBlank(item) || !item.contains("-")) {
                    continue;
                }
                String[] arr = item.split("-");
                if (arr.length != 2) {
                    continue;
                }
                Long floorId = Long.parseLong(arr[1].trim());
                FloorDO floor = floorMapper.selectByIdAndStoreId(floorId, storeId);
                if (floor != null && floor.getFloorNumber() != null) {
                    selectedFloorNumbers.add(floor.getFloorNumber());
                }
            }

            if (selectedFloorNumbers.isEmpty()) {
                return "FFFF";
            }

            List<Integer> selectedList = new ArrayList<>(selectedFloorNumbers);
            Collections.sort(selectedList);
            Collections.sort(allFloorNumbers);
            return LockUtil5.floorCalculate(allFloorNumbers, selectedList);
        } catch (Exception e) {
            log.warn("[开卡] 计算楼层卡楼层标识异常 storeId={}, floor={}", storeId, floorParam, e);
            return "FFFF";
        }
    }

    /**
     * 计算楼栋卡的楼栋标识 (bit掩码)
     * build 参数格式：buildId,buildId 或 buildId
     */
    private String calculateBuildingCardBuildingHex(Long storeId, String buildParam) {
        if (StrUtil.isBlank(buildParam)) {
            return "FF";
        }
        try {
            List<Integer> allBuildCodeList = buildMapper.selectListByStoreId(storeId)
                    .stream()
                    .map(BuildDO::getCode)
                    .filter(c -> StrUtil.isNotBlank(c))
                    .map(c -> Integer.parseInt(c.trim()))
                    .collect(Collectors.toList());

            List<Integer> selectedBuildCodes = new ArrayList<>();
            String[] buildArr = buildParam.split(",");
            for (String buildIdStr : buildArr) {
                if (StrUtil.isBlank(buildIdStr)) {
                    continue;
                }
                Long buildId = Long.parseLong(buildIdStr.trim());
                BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
                if (build != null && StrUtil.isNotBlank(build.getCode())) {
                    selectedBuildCodes.add(Integer.parseInt(build.getCode().trim()));
                }
            }

            if (selectedBuildCodes.isEmpty()) {
                return "FF";
            }

            Collections.sort(selectedBuildCodes);
            Collections.sort(allBuildCodeList);
            return LockUtil5.buildCalculate(allBuildCodeList, selectedBuildCodes);
        } catch (Exception e) {
            log.warn("[开卡] 计算楼栋卡楼栋标识异常 storeId={}, build={}", storeId, buildParam, e);
            return "FF";
        }
    }

    @Override
    public String updateBaseId(Long storeId, String cardType) {
        requireStorePermission(storeId);
        if (storeId == null) {
            throw exception(HOTEL_CARD_423);
        }
        if (cardType == null) {
            throw exception(HOTEL_CARD_424);
        }

        StoreDO store = storeMapper.selectById(storeId);
        if (store == null) {
            throw exception(HOTEL_CARD_425);
        }

        String baseId = CardWriteConfigUtil.generateBaseId();

        if ("floor".equals(cardType)) {
            // 楼层卡 - 更新楼层基准ID
            storeMapper.updateBaseIdFloor(storeId, baseId);
            log.info("[更新基准ID] 门店={}, 类型=楼层卡, 新基准ID={}", storeId, baseId);
        } else if ("building".equals(cardType) || "all".equals(cardType)) {
            // 楼栋卡/全通卡 - 同时更新楼栋基准ID和通卡基准ID（两者必须一样）
            storeMapper.updateBaseIdBuildAndGeneral(storeId, baseId);
            log.info("[更新基准ID] 门店={}, 类型={}, 新基准ID={}", storeId, "building".equals(cardType) ? "楼栋卡" : "全通卡", baseId);
        } else {
            throw exception(HOTEL_CARD_426, cardType);
        }

        return baseId;
    }

    /**
     * 将门店配置的扇区密码规范化为 MIFARE 6 字节密钥（12 位 HEX）。
     * 历史配置可能是 16 位（发卡器 KeyA+KeyB 表示），统一取前 12 位，
     * 与前端 nfcKeyConfig.normalizeKeyHex 口径保持一致；非法或空值回退默认密钥。
     */
    private String normalizeMifareKeyHex(String pwd) {
        String hex = CardWriteConfigUtil.cleanHex(pwd);
        return hex.length() >= 12
                ? hex.substring(0, 12)
                : CardWriteConfigUtil.DEFAULT_CARD_SECTOR_PWD.substring(0, 12);
    }
}