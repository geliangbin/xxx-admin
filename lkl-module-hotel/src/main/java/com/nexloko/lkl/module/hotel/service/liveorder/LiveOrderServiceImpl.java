package com.nexloko.lkl.module.hotel.service.liveorder;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import cn.hutool.http.HttpUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.date.DateUtils;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.bo.LiveOrderCheckoutBO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.dto.GuestCheckoutContextRespDTO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.coupon.CouponMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.message.MessageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.service.chatrecord.ChatRecordService;
import com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.hotel.enums.OperationType;
import com.nexloko.lkl.module.hotel.service.liveorder.convert.LockLogViewConverter;
import com.nexloko.lkl.module.hotel.service.operationlog.OperationLogService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 入住单 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
@Slf4j
public class LiveOrderServiceImpl implements LiveOrderService {

    private static final Integer LIVE_ORDER_STATUS_STAYING = 1;
    private static final Integer LIVE_ORDER_STATUS_CHECKED_OUT = 2;

    private static final Integer CHAT_TYPE_FRONT_DESK = 0;
    private static final Integer CHAT_STATUS_UNREAD = 0;
    private static final Integer CHAT_STATUS_READ = 1;
    private static final Integer CHAT_MESSAGE_TYPE_TEXT = 0;
    private static final Integer CHAT_MESSAGE_TYPE_WORK_ORDER = 1;

    private static final Integer ROOM_EXTENSION_STATUS_PENDING = 0;
    private static final Integer ROOM_EXTENSION_STATUS_APPROVED = 1;
    private static final Integer ROOM_EXTENSION_STATUS_REJECTED = 2;
    private static final Integer ROOM_EXTENSION_STATUS_CANCELLED = 3;

    /**
     * 客人状态：0未到 1已入住 2已离店
     */
    private static final Integer GUEST_STATUS_CHECKED_OUT = 2;

    /**
     * 入住单状态：0未知 1入住中 2已退房
     */
    private static final Integer ORDER_STATUS_CHECKED_OUT = 2;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 公共区域房间关键词兜底：优先使用 h_room.type = 1 判断，这里用于兼容历史数据未正确维护 type 的情况。
     */
    private static final List<String> PUBLIC_ROOM_KEYWORDS = Arrays.asList(
            "公共", "公区", "公共区域", "公共房", "健身", "键身", "洗衣", "门禁", "电梯", "大厅", "前台", "走廊");

    /**
     * 历史中文房态：clean_state 曾经只维护中文“干净房/脏房”，没有严格维护 live_status。
     * 换房时需要 live_status + clean_state 一起判断，避免 live_status 为 0/null 的历史空房被误拦截。
     */
    private static final List<String> CLEAN_ROOM_STATES = Arrays.asList(
            "干净房", "净房", "空净房", "空干净房");

    private static final List<String> DIRTY_ROOM_STATES = Arrays.asList(
            "脏房", "空脏房");

    private static final List<String> ABNORMAL_CLEAN_STATES = Arrays.asList(
            "维修", "维修房", "停用", "停用房");

    private static final List<String> OCCUPIED_CLEAN_STATE_KEYWORDS = Arrays.asList(
            "入住中", "在住", "住客", "已入住", "占用");

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private RoomExtensionMapper roomExtensionMapper;

    @Resource
    private ChatRecordMapper chatRecordMapper;

    @Resource
    private MessageMapper messageMapper;

    @Resource
    private ChatRecordService chatRecordService;

    @Resource
    private OperationLogService operationLogService;

    @Resource
    private GuestsMapper guestsMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private CardRecordMapper hCardRecordMapper;

    @Resource
    private CouponMapper couponMapper;

    @Resource
    private LogMongoRepository logMongoRepository;

    /**
     * 入住中
     */
    private static final Integer ORDER_STATUS_LIVING = 1;

    @Value("${wx.miniapp.appid}")
    private String wxMiniAppAppId;

    @Value("${wx.miniapp.secret}")
    private String wxMiniAppSecret;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createLiveOrder(LiveOrderSaveReqVO createReqVO) {
        if (createReqVO == null) {
            throw exception(LIVE_ORDER_REQ_REQUIRED);
        }
        requireStorePermission(createReqVO.getStoreId());
        validateLiveTimeForCreate(createReqVO.getLiveInAt(), createReqVO.getLiveOutAt());
        validateRoomBelongsToStore(createReqVO.getRoomId(), createReqVO.getStoreId());

        LiveOrderDO liveOrder = BeanUtils.toBean(createReqVO, LiveOrderDO.class);
        // 如果没有设置 creator，则尝试从当前登录用户获取
        if (StrUtil.isBlank(liveOrder.getCreator())) {
            liveOrder.setCreator(SecurityFrameworkUtils.getLoginUsername());
        }
        liveOrderMapper.insert(liveOrder);

        if (liveOrder.getId() == null) {
            throw exception(LIVE_ORDER_CREATE_FAILED);
        }

        LocalDateTime now = LocalDateTime.now();
        operationLogService.createOperationLog(
                liveOrder.getStoreId(),
                liveOrder.getId(),
                OperationType.CREATE_ORDER,
                "创建订单，创建时间：" + formatDateTime(now)
                        + "，房间ID：" + liveOrder.getRoomId()
                        + "，入住时间：" + formatDateTime(liveOrder.getLiveInAt())
                        + "，预计离店时间：" + formatDateTime(liveOrder.getLiveOutAt()));
        return liveOrder.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateLiveOrder(LiveOrderSaveReqVO updateReqVO) {
        // 1. 请求参数不能为空
        if (updateReqVO == null) {
            throw exception(LIVE_ORDER_REQ_REQUIRED);
        }

        // 2. 入住单 ID 不能为空
        Long id = updateReqVO.getId();
        if (id == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }

        // 3. 门店 ID 不能为空
        Long storeId = updateReqVO.getStoreId();
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        // 4. 校验入住单存在，并且属于当前门店，同时保留修改前快照用于生成准确日志
        LiveOrderDO beforeUpdate = validateLiveOrderExists(id, storeId);

        // 5. 如果传了房间 ID，校验房间必须属于当前门店
        if (updateReqVO.getRoomId() != null) {
            validateRoomBelongsToStore(updateReqVO.getRoomId(), storeId);
        }

        // 6. 校验入住时间和退房时间
        validateLiveTimeForUpdate(updateReqVO.getLiveInAt(), updateReqVO.getLiveOutAt());

        // 7. 构建更新对象
        LiveOrderDO updateObj = BeanUtils.toBean(updateReqVO, LiveOrderDO.class);

        // 8. 防止通过 set 字段修改主键和门店归属
        updateObj.setId(null);
        updateObj.setStoreId(null);
        updateObj.setCreator(null);
        updateObj.setCreateTime(null);

        // 9. 必须使用 id + storeId + deleted 条件更新
        int rows = liveOrderMapper.updateByIdAndStoreId(updateObj, id, storeId);

        // 10. 判断更新结果
        if (rows <= 0) {
            throw exception(LIVE_ORDER_UPDATE_FAILED);
        }

        List<String> changes = buildOrderUpdateChanges(beforeUpdate, updateReqVO);
        if (!changes.isEmpty()) {
            boolean onlyStayTimeChanged = changes.stream()
                    .allMatch(item -> item.startsWith("入住时间：") || item.startsWith("离店时间："));
            OperationType operationType = onlyStayTimeChanged
                    ? OperationType.UPDATE_STAY_TIME
                    : OperationType.UPDATE_ORDER;

            operationLogService.createOperationLog(
                    storeId,
                    id,
                    operationType,
                    String.join("；", changes));
        }
    }

    /**
     * 新增“换房处理完成”回复消息。
     *
     * <p>
     * 不能覆盖住客原始申请消息，否则会丢失住客提交的换房原因。
     * </p>
     */
    private void createChangeRoomFinishChatRecord(Long storeId,
            Long workOrderId,
            Long newOrderId,
            Long newRoomId,
            String phone,
            String roomChangeReason,
            String replyText) {
        LocalDateTime now = LocalDateTime.now();
        String operator = getOperator();
        String normalizedReason = StrUtil.trimToNull(roomChangeReason);

        JSONObject arguments = new JSONObject();
        arguments.put("workOrderId", workOrderId);
        arguments.put("newOrderId", newOrderId);
        arguments.put("newRoomId", newRoomId);
        arguments.put("roomChangeReason", normalizedReason);
        arguments.put("processedTime", now.format(DATE_TIME_FORMATTER));

        ChatRecordDO record = new ChatRecordDO();
        record.setStoreId(storeId);
        record.setOrderId(newOrderId);
        record.setRequestId(workOrderId);
        record.setPhone(phone);
        record.setType(CHAT_TYPE_FRONT_DESK);
        record.setText(replyText);
        record.setStatus(CHAT_STATUS_UNREAD);
        // 换房处理结果属于工单消息，不再混入“送物”聊天未读角标。
        record.setMessageType(CHAT_MESSAGE_TYPE_WORK_ORDER);
        record.setArguments(arguments.toJSONString());
        record.setCreator(operator);
        record.setUpdater(operator);
        record.setCreateTime(now);
        record.setUpdateTime(now);
        record.setDeleted(false);

        if (chatRecordMapper.insert(record) <= 0) {
            throw exception(CHAT_RECORD_CREATE_FAILED);
        }

        MessageDO message = MessageDO.builder()
                .requestId(workOrderId)
                .storeId(storeId)
                .orderId(newOrderId)
                .phone(phone)
                .type(3)
                .status(CHAT_STATUS_UNREAD)
                .targetRole("guest")
                .title("换房通知")
                .content(replyText)
                .build();
        if (messageMapper.insert(message) <= 0) {
            throw exception(CHAT_RECORD_CREATE_FAILED);
        }
    }

    /**
     * 解析住客提交的换房原因。
     *
     * <p>
     * 优先读取 h_room_extension.reason；如果历史数据没写 reason，
     * 再兜底读取 remark，避免小程序已处理页和通知消息展示为空。
     * </p>
     */
    private String resolveRoomChangeReason(RoomExtensionDO workOrder) {
        if (workOrder == null) {
            return null;
        }
        String reason = StrUtil.trimToNull(workOrder.getReason());
        if (reason != null) {
            return reason;
        }
        return StrUtil.trimToNull(workOrder.getRemark());
    }

    /**
     * 换房事务组装提示文案前，先按工单 ID 查询一次申请原因。
     */
    private String resolveRoomChangeReason(Long workOrderId, Long storeId) {
        if (workOrderId == null || storeId == null) {
            return null;
        }
        RoomExtensionDO workOrder = roomExtensionMapper.selectOne(new LambdaQueryWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getId, workOrderId)
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getType, 3)
                .eq(RoomExtensionDO::getDeleted, false)
                .last("LIMIT 1"));
        return resolveRoomChangeReason(workOrder);
    }

    /**
     * 校验续住聊天记录上下文
     */
    private LiveOrderContinueStayContextRespVO validateChatContext(LiveOrderContinueStayReqVO reqVO) {
        Long storeId = reqVO.getStoreId();
        Long chatId = reqVO.getChatId();
        Long orderId = reqVO.getOrderId();
        Long roomId = reqVO.getRoomId();

        LiveOrderContinueStayContextRespVO context = chatRecordMapper.selectContinueStayChatContext(
                storeId,
                chatId,
                orderId,
                roomId);

        if (context == null) {
            log.warn("[validateChatContext] 聊天记录不存在或不属于当前门店，storeId={}, chatId={}, orderId={}, roomId={}",
                    storeId, chatId, orderId, roomId);
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }

        return context;
    }

    /**
     * 换房成功后同步完结换房工单和原聊天消息。
     *
     * <p>
     * 关键约束：
     * </p>
     * <ol>
     * <li>只有实际换房事务成功后，才允许把工单改为已通过；</li>
     * <li>聊天记录 requestId 必须始终保存工单 ID，不能写成新房间 ID；</li>
     * <li>不能覆盖住客原始申请文本，处理结果应新增一条前台回复消息；</li>
     * <li>必须通过 ChatRecordService 补发 WebSocket 状态事件，让所有 PC 端移除弹框。</li>
     * </ol>
     */
    private void updateWorkOrder(Long storeId,
            Long workOrderId,
            Long chatId,
            Long oldOrderId,
            Long newOrderId,
            Long newRoomId,
            Long oldRoomId,
            LocalDateTime liveOutAt,
            String replyText) {
        LocalDateTime now = LocalDateTime.now();
        String operator = getOperator();
        RoomExtensionDO workOrder = null;
        boolean hasWorkOrder = workOrderId != null && workOrderId > 0;
        boolean hasChat = chatId != null && chatId > 0;

        // 工单和原聊天消息必须成对传入。普通手工换房则二者都不传。
        if (hasWorkOrder != hasChat) {
            throw exception(CHAT_RECORD_RELATION_INVALID);
        }

        // 1. 更新换房工单：必须是当前门店、换房类型、待处理状态。
        if (hasWorkOrder) {
            workOrder = roomExtensionMapper.selectOne(new LambdaQueryWrapper<RoomExtensionDO>()
                    .eq(RoomExtensionDO::getId, workOrderId)
                    .eq(RoomExtensionDO::getStoreId, storeId)
                    .eq(RoomExtensionDO::getType, 3)
                    .eq(RoomExtensionDO::getDeleted, false)
                    .last("LIMIT 1"));
            if (workOrder == null) {
                throw exception(CHANGE_ROOM_WORK_ORDER_NOT_EXISTS);
            }
            if (!Objects.equals(workOrder.getOrderId(), oldOrderId)
                    || !Objects.equals(workOrder.getRoomId(), oldRoomId)) {
                throw exception(CHANGE_ROOM_WORK_ORDER_RELATION_INVALID);
            }

            Integer workOrderStatus = workOrder.getStatus();
            if (Objects.equals(workOrderStatus, ROOM_EXTENSION_STATUS_REJECTED)
                    || Objects.equals(workOrderStatus, ROOM_EXTENSION_STATUS_CANCELLED)) {
                throw exception(CHANGE_ROOM_WORK_ORDER_STATUS_INVALID);
            }
            // 兼容历史错误数据：旧版通用“同意/完成”可能只把换房工单 status 改成 1，
            // 但并没有真正创建新入住单、改房态、复制入住人。只要工单仍绑定原订单和原房间，
            // 就允许从 0/1 状态进入真正换房链路，避免最后一步因 WHERE status = 0 更新不到而整体回滚。
            if (!Objects.equals(workOrderStatus, ROOM_EXTENSION_STATUS_PENDING)
                    && !Objects.equals(workOrderStatus, ROOM_EXTENSION_STATUS_APPROVED)) {
                throw exception(CHANGE_ROOM_WORK_ORDER_STATUS_INVALID);
            }

            JSONObject arguments = new JSONObject();
            arguments.put("oldOrderId", workOrder.getOrderId());
            arguments.put("newOrderId", newOrderId);
            arguments.put("oldRoomId", oldRoomId);
            arguments.put("newRoomId", newRoomId);
            arguments.put("liveOutAt", liveOutAt == null ? null : liveOutAt.format(DATE_TIME_FORMATTER));
            arguments.put("processedTime", now.format(DATE_TIME_FORMATTER));
            arguments.put("operator", operator);
            arguments.put("roomChangeReason", resolveRoomChangeReason(workOrder));

            int workOrderRows = roomExtensionMapper.update(null,
                    new LambdaUpdateWrapper<RoomExtensionDO>()
                            .set(RoomExtensionDO::getOrderId, newOrderId)
                            .set(RoomExtensionDO::getRoomId, newRoomId)
                            .set(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_APPROVED)
                            // 不能清空 reason：该字段保存住客提交的换房原因，已处理列表仍要展示。
                            .set(RoomExtensionDO::getArguments, arguments.toJSONString())
                            .set(RoomExtensionDO::getUpdateBy, operator)
                            .set(RoomExtensionDO::getUpdater, operator)
                            .set(RoomExtensionDO::getUpdateTime, now)
                            .eq(RoomExtensionDO::getId, workOrderId)
                            .eq(RoomExtensionDO::getStoreId, storeId)
                            .eq(RoomExtensionDO::getType, 3)
                            .in(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_PENDING,
                                    ROOM_EXTENSION_STATUS_APPROVED)
                            .eq(RoomExtensionDO::getDeleted, false));
            if (workOrderRows < 1) {
                RoomExtensionDO latest = roomExtensionMapper.selectOne(new LambdaQueryWrapper<RoomExtensionDO>()
                        .eq(RoomExtensionDO::getId, workOrderId)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getType, 3)
                        .eq(RoomExtensionDO::getDeleted, false)
                        .last("LIMIT 1"));
                log.warn(
                        "[updateWorkOrder][换房工单更新失败，storeId={}, workOrderId={}, oldOrderId={}, newOrderId={}, oldRoomId={}, newRoomId={}, beforeStatus={}, latestStatus={}]",
                        storeId, workOrderId, oldOrderId, newOrderId, oldRoomId, newRoomId,
                        workOrderStatus, latest == null ? null : latest.getStatus());
                throw exception(CHANGE_ROOM_WORK_ORDER_UPDATE_FAILED);
            }
        }

        // 2. 原聊天记录只更新业务归属和审计字段，不改 requestId，也不覆盖住客原文。
        if (hasChat) {
            int chatRows = chatRecordMapper.update(null,
                    new LambdaUpdateWrapper<ChatRecordDO>()
                            .set(ChatRecordDO::getOrderId, newOrderId)
                            .set(ChatRecordDO::getUpdater, operator)
                            .set(ChatRecordDO::getUpdateTime, now)
                            .eq(ChatRecordDO::getId, chatId)
                            .eq(ChatRecordDO::getStoreId, storeId)
                            .eq(ChatRecordDO::getOrderId, oldOrderId)
                            .eq(ChatRecordDO::getRequestId, workOrderId)
                            .eq(ChatRecordDO::getDeleted, false));
            if (chatRows != 1) {
                throw exception(CHAT_RECORD_UPDATE_FAILED);
            }

            // 统一标记已处理，并在事务提交后推送 MESSAGE_STATUS_CHANGED。
            chatRecordService.markMessageAsRead(chatId, storeId);
        }

        // 3. 新增处理结果消息，住客仍可看到原申请内容和换房结果。
        if (workOrder != null) {
            createChangeRoomFinishChatRecord(
                    storeId,
                    workOrderId,
                    newOrderId,
                    newRoomId,
                    workOrder.getSubmitPhone(),
                    resolveRoomChangeReason(workOrder),
                    replyText);
        }
    }

    /**
     * 创建入住单时校验入住时间
     */
    private void validateLiveTimeForCreate(LocalDateTime liveInAt, LocalDateTime liveOutAt) {
        if (liveInAt == null) {
            throw exception(LIVE_ORDER_LIVE_IN_TIME_REQUIRED);
        }
        if (liveOutAt == null) {
            throw exception(LIVE_ORDER_LIVE_OUT_TIME_REQUIRED);
        }
        if (liveOutAt.isBefore(liveInAt)) {
            throw exception(LIVE_ORDER_LIVE_OUT_TIME_INVALID);
        }
    }

    /**
     * 更新入住单时校验入住时间
     */
    private void validateLiveTimeForUpdate(LocalDateTime liveInAt, LocalDateTime liveOutAt) {
        if (liveInAt != null && liveOutAt != null && liveOutAt.isBefore(liveInAt)) {
            throw exception(LIVE_ORDER_LIVE_OUT_TIME_INVALID);
        }
    }

    /**
     * 对比修改前后的订单快照，生成真实发生变化的字段列表。
     */
    private List<String> buildOrderUpdateChanges(LiveOrderDO before, LiveOrderSaveReqVO after) {
        List<String> changes = new ArrayList<String>();
        if (before == null || after == null) {
            return changes;
        }

        addChange(changes, "订单编号", before.getCode(), after.getCode());
        addChange(changes, "房间ID", before.getRoomId(), after.getRoomId());
        if (!Objects.equals(before.getStatus(), after.getStatus())) {
            changes.add("订单状态：" + formatOrderStatus(before.getStatus())
                    + " → " + formatOrderStatus(after.getStatus()));
        }
        if (!Objects.equals(before.getLiveInAt(), after.getLiveInAt())) {
            changes.add("原入住时间：" + formatDateTime(before.getLiveInAt())
                    + "，新入住时间：" + formatDateTime(after.getLiveInAt()));
        }
        if (!Objects.equals(before.getLiveOutAt(), after.getLiveOutAt())) {
            changes.add("原离店时间：" + formatDateTime(before.getLiveOutAt())
                    + "，新离店时间：" + formatDateTime(after.getLiveOutAt()));
        }
        addChange(changes, "原订单ID", before.getOriginalOrderId(), after.getOriginalOrderId());
        addChange(changes, "换房替代标识", before.getIsReplaced(), after.getIsReplaced());
        addChange(changes, "备注", before.getRemark(), after.getRemark());
        return changes;
    }

    private void addChange(List<String> changes, String fieldName, Object oldValue, Object newValue) {
        if (!Objects.equals(oldValue, newValue)) {
            changes.add(fieldName + "：" + displayValue(oldValue) + " → " + displayValue(newValue));
        }
    }

    private String displayValue(Object value) {
        return value == null || StrUtil.isBlank(String.valueOf(value)) ? "--" : String.valueOf(value);
    }

    private String formatOrderStatus(Integer status) {
        if (Objects.equals(status, 1)) {
            return "入住中";
        }
        if (Objects.equals(status, 2)) {
            return "已退房";
        }
        if (Objects.equals(status, 0)) {
            return "未知";
        }
        return status == null ? "--" : String.valueOf(status);
    }

    private void requireStorePermission(Long storeId) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    private LiveOrderDO validateLiveOrderExists(Long id, Long storeId) {
        if (id == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        LiveOrderDO liveOrder = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, id)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));

        if (liveOrder == null) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }

        requireStorePermission(liveOrder.getStoreId());
        return liveOrder;
    }

    private void validateRoomBelongsToStore(Long roomId, Long storeId) {
        if (roomId == null) {
            return;
        }
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        RoomDO room = roomMapper.selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));

        if (room == null) {
            throw exception(LIVE_ORDER_ROOM_NOT_BELONG_STORE);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteLiveOrder(Long id) {
        LiveOrderDO liveOrder = validateLiveOrderExists(id);
        LocalDateTime now = LocalDateTime.now();
        operationLogService.createOperationLog(
                liveOrder.getStoreId(),
                liveOrder.getId(),
                OperationType.DELETE_ORDER,
                "删除订单，删除时间：" + formatDateTime(now)
                        + "，订单编号：" + StrUtil.blankToDefault(liveOrder.getCode(), String.valueOf(liveOrder.getId())));
        liveOrderMapper.delete(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, id)
                .eq(LiveOrderDO::getStoreId, liveOrder.getStoreId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteLiveOrderListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        // Authorize the entire batch before any audit or mutation is written.
        List<LiveOrderDO> orders = ids.stream().map(this::validateLiveOrderExists).collect(Collectors.toList());
        for (LiveOrderDO liveOrder : orders) {
            LocalDateTime now = LocalDateTime.now();
            operationLogService.createOperationLog(
                    liveOrder.getStoreId(),
                    liveOrder.getId(),
                    OperationType.DELETE_ORDER,
                    "批量删除订单，删除时间：" + formatDateTime(now)
                            + "，订单编号："
                            + StrUtil.blankToDefault(liveOrder.getCode(), String.valueOf(liveOrder.getId())));
        }
        liveOrderMapper.delete(new LambdaQueryWrapper<LiveOrderDO>()
                .in(LiveOrderDO::getId, ids)
                .in(LiveOrderDO::getStoreId, orders.stream().map(LiveOrderDO::getStoreId)
                        .collect(Collectors.toSet())));
    }

    /**
     * 校验入住单是否存在
     */
    private LiveOrderDO validateLiveOrderExists(Long id) {
        LiveOrderDO liveOrder = liveOrderMapper.selectById(id);
        if (liveOrder == null) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }
        requireStorePermission(liveOrder.getStoreId());
        return liveOrder;
    }

    @Override
    public LiveOrderDO getLiveOrder(Long id) {
        return validateLiveOrderExists(id);
    }

    @Override
    public PageResult<LiveOrderDO> getLiveOrderPage(LiveOrderPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() != null) {
            requireStorePermission(pageReqVO.getStoreId());
            return liveOrderMapper.selectPage(pageReqVO);
        }
        if (userStoreService.hasGlobalStoreAccess()) {
            return liveOrderMapper.selectPage(pageReqVO);
        }
        List<Long> storeIds = userStoreService.getLoginAuthorizedStoreIds();
        if (CollUtil.isEmpty(storeIds)) {
            return PageResult.empty();
        }
        return liveOrderMapper.selectPageInStores(pageReqVO, storeIds);
    }

    /**
     * 获取入住单详情
     *
     * 查询策略：
     * 1. 主表 h_live_order + h_room 使用 MPJ 联表查询
     * 2. h_guests 根据 orderId + storeId 查询
     * 3. h_card_record 根据 orderId + storeId 查询
     *
     * 注意：
     * 1. 必须携带 storeId，避免跨门店查询入住单详情
     * 2. 不允许使用 RuntimeException
     * 3. 必须统一使用 ErrorCodeConstants + ServiceExceptionUtil.exception
     */
    @Override
    @Transactional(readOnly = true)
    public LiveOrderDetailVO getDetailInfo(Long id, Long storeId) {
        requireStorePermission(storeId);
        // ================================
        // 一、基础参数校验
        // ================================
        if (id == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        // ================================
        // 二、查询主单 + 房间信息
        // ================================
        LiveOrderDetailBaseVO baseVO = liveOrderMapper.selectDetailBaseByIdAndStoreId(id, storeId);

        if (baseVO == null) {
            // 这里不要提示得太细，例如“不属于当前门店”
            // 防止暴露其他门店订单是否存在
            throw exception(LIVE_ORDER_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }

        // ================================
        // 三、查询入住人列表
        // 必须携带 orderId + storeId，避免跨门店数据被查出
        // ================================
        List<GuestsDO> guestsList = guestsMapper.selectByOrderIdAndStoreId(id, storeId);

        // ================================
        // 四、查询制卡记录列表
        // 必须携带 orderId + storeId，避免跨门店数据被查出
        // ================================
        List<CardRecordDO> cardRecordList = hCardRecordMapper.selectByOrderIdAndStoreId(id, storeId);

        // ================================
        // 五、组装入住单详情返回对象
        // ================================
        LiveOrderDetailVO detailVO = new LiveOrderDetailVO();

        detailVO.setId(baseVO.getId());
        detailVO.setCode(baseVO.getCode());
        detailVO.setStoreId(baseVO.getStoreId());
        detailVO.setRoomId(baseVO.getRoomId());
        detailVO.setStatus(baseVO.getStatus());
        detailVO.setLiveInAt(baseVO.getLiveInAt());
        detailVO.setLiveOutAt(baseVO.getLiveOutAt());
        detailVO.setOriginalOrderId(baseVO.getOriginalOrderId());
        detailVO.setIsReplaced(baseVO.getIsReplaced());
        detailVO.setRemark(baseVO.getRemark());

        // ================================
        // 六、创建人 / 更新人 / 创建时间 / 更新时间
        // ================================
        detailVO.setCreator(baseVO.getCreator());
        detailVO.setCreateTime(baseVO.getCreateTime());
        detailVO.setUpdater(baseVO.getUpdater());
        detailVO.setUpdateTime(baseVO.getUpdateTime());

        // ================================
        // 七、组装房间信息
        // ================================
        RoomVO roomVO = new RoomVO();

        roomVO.setId(baseVO.getRoomId());
        roomVO.setName(baseVO.getRoomName());
        roomVO.setBuildId(baseVO.getBuildId());
        roomVO.setFloorId(baseVO.getFloorId());
        roomVO.setTypeId(baseVO.getTypeId());
        roomVO.setNum(baseVO.getNum());
        roomVO.setNickNum(baseVO.getNickNum());
        roomVO.setStatus(baseVO.getRoomStatus());
        // h_room.device_id 已删除，详情里的门锁信息从当前绑定表查询。
        roomVO.setDeviceId(queryMasterLockMac(baseVO.getStoreId(), baseVO.getRoomId()));
        roomVO.setCleanState(baseVO.getCleanState());

        detailVO.setRoomVO(roomVO);

        // ================================
        // 八、组装入住人 + 制卡记录
        // ================================
        detailVO.setLivePersonCOList(guestsList);
        detailVO.setCardRecordList(cardRecordList);

        return detailVO;
    }

    @Override
    @Transactional()
    public RoomDetailRespVO getRoomDetailByLiveOrderId(Long liveOrderId, Long storeId) {
        requireStorePermission(storeId);
        if (liveOrderId == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        // 1. 查询入住单 + 房间基础信息
        // 核心：必须通过 liveOrderId + storeId 查询，避免跨门店查入住单详情
        RoomDetailBaseVO baseDetail = liveOrderMapper.selectRoomDetailByOrderIdAndStoreId(
                liveOrderId,
                storeId);

        if (baseDetail == null) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }

        // 2. 转成最终返回 VO
        // 注意：这里不要再直接 BeanUtils.toBean，因为 RoomDetailBaseVO 与 RoomDetailRespVO 字段名不完全一致，
        // 例如 orderCode -> code、orderStatus -> status、roomNum -> num、roomNickNum ->
        // nickNum。
        // 直接拷贝会导致前端拿不到真实房号，进而展示成别名/测试名。
        RoomDetailRespVO detail = buildRoomDetailRespVO(baseDetail, storeId);

        // h_room.device_id 已删除，入住详情里的门锁信息从当前绑定表查询。
        detail.setDeviceId(queryMasterLockMac(storeId, detail.getRoomId()));

        // 3. 查询入住人
        // 核心：入住人也必须通过 orderId + storeId 查询
        List<GuestsDO> guestsList = guestsMapper.selectByOrderIdAndStoreId(
                detail.getOrderId(),
                storeId);

        if (CollUtil.isNotEmpty(guestsList)) {
            guestsList.forEach(item -> item.setPhone(maskPhone(item.getPhone())));
        }

        detail.setGuestsList(guestsList);

        // 4. 查询制卡记录
        // 这里只查询，不修正状态，避免删卡后的状态又被恢复
        List<CardRecordDO> cardRecordList = hCardRecordMapper.selectByOrderIdAndRoomIdAndStoreId(
                detail.getOrderId(),
                detail.getRoomId(),
                storeId);

        detail.setCardRecordList(cardRecordList);

        // 5. 门锁日志不再在详情接口一次性返回。
        // 原因：日志量增长后会拖慢详情页，而且无法按分类/时间/动作模式分页查询。
        // 新页面统一走 /room/lock-log/page/{id} 分页接口。
        detail.setLockLogList(Collections.emptyList());

        return detail;
    }

    private RoomDetailRespVO buildRoomDetailRespVO(RoomDetailBaseVO baseDetail, Long storeId) {
        RoomDetailRespVO detail = new RoomDetailRespVO();
        detail.setOrderId(baseDetail.getOrderId());
        detail.setCode(baseDetail.getOrderCode());
        detail.setStoreId(storeId != null ? storeId : baseDetail.getStoreId());
        detail.setRoomId(baseDetail.getRoomId());
        detail.setStatus(baseDetail.getOrderStatus());
        detail.setLiveInAt(baseDetail.getLiveInAt());
        detail.setLiveOutAt(baseDetail.getLiveOutAt());
        detail.setBuildId(baseDetail.getBuildId());
        detail.setFloorId(baseDetail.getFloorId());
        detail.setTypeId(baseDetail.getTypeId());

        // 关键：num 是 h_room.num，作为真实房号；nickNum 只是别名。
        detail.setNum(baseDetail.getRoomNum());
        detail.setNickNum(baseDetail.getRoomNickNum());
        detail.setRoomName(StrUtil.blankToDefault(baseDetail.getRoomNum(), baseDetail.getRoomNickNum()));
        return detail;
    }

    /**
     * 查询房间当前主门锁 MAC。
     * h_room.device_id 已删除，所有门锁校验和展示都从 h_room_device_bind 获取。
     */
    private String queryMasterLockMac(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return null;
        }
        try {
            List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(storeId, roomId);
            String mac = pickBestRoomLockMac(binds);
            if (isValidLockMac(mac)) {
                return mac;
            }
        } catch (Exception ex) {
            log.warn("[queryMasterLockMac][查询房间全部绑定失败 storeId={}, roomId={}, reason={}]", storeId, roomId,
                    ex.getMessage());
        }
        RoomDeviceBindDO masterLock = roomDeviceBindMapper.selectMasterLockByRoomId(storeId, roomId);
        if (masterLock != null && isValidLockMac(masterLock.getDeviceMac())) {
            return masterLock.getDeviceMac();
        }
        RoomDeviceBindDO typeLock = roomDeviceBindMapper.selectActiveByRoomDeviceType(storeId, roomId, 1);
        return typeLock == null ? null : typeLock.getDeviceMac();
    }

    private String pickBestRoomLockMac(List<RoomDeviceBindDO> binds) {
        if (CollUtil.isEmpty(binds)) {
            return null;
        }
        for (RoomDeviceBindDO bind : binds) {
            if (isMasterLockBind(bind) && isValidLockMac(bind.getDeviceMac())) {
                return bind.getDeviceMac();
            }
        }
        for (RoomDeviceBindDO bind : binds) {
            if (bind != null && Objects.equals(bind.getDeviceType(), 1) && isValidLockMac(bind.getDeviceMac())) {
                return bind.getDeviceMac();
            }
        }
        for (RoomDeviceBindDO bind : binds) {
            if (isProductLockBind(bind) && isValidLockMac(bind.getDeviceMac())) {
                return bind.getDeviceMac();
            }
        }
        return null;
    }

    private boolean isMasterLockBind(RoomDeviceBindDO bind) {
        if (bind == null) {
            return false;
        }
        String role = StrUtil.blankToDefault(bind.getBindRole(), "").toUpperCase();
        return role.contains("MASTER_LOCK");
    }

    private boolean isProductLockBind(RoomDeviceBindDO bind) {
        if (bind == null) {
            return false;
        }
        String productName = StrUtil.blankToDefault(bind.getProductName(), "");
        return StrUtil.containsIgnoreCase(productName, "门锁") || StrUtil.containsIgnoreCase(productName, "lock");
    }

    private boolean isValidLockMac(String mac) {
        String value = normalizeLockMac(mac);
        return StrUtil.isNotBlank(value) && value.matches("(?i)^[0-9a-f]{12}$") && !isB1PseudoMac(value);
    }

    private String normalizeLockMac(String mac) {
        if (StrUtil.isBlank(mac)) {
            return null;
        }
        String value = mac.replace("0x", "").replace("0X", "").replaceAll("[^0-9A-Fa-f]", "").toUpperCase();
        if (value.length() > 12) {
            value = value.substring(value.length() - 12);
        }
        return value;
    }

    private boolean isB1PseudoMac(String mac) {
        String value = normalizeLockMac(mac);
        if (StrUtil.isBlank(value) || !value.matches("(?i)^[0-9a-f]{12}$")) {
            return false;
        }
        if (!value.startsWith("000")) {
            return false;
        }
        String physical = value.substring(6, 8);
        if ("FF".equalsIgnoreCase(physical)) {
            return true;
        }
        try {
            int physicalCode = Integer.parseInt(physical, 16);
            return (physicalCode >= 0x01 && physicalCode <= 0x1F)
                    || (physicalCode >= 0xE0 && physicalCode <= 0xF0);
        } catch (Exception ignore) {
            return false;
        }
    }

    /**
     * 根据房间详情查询门锁日志
     *
     * 核心逻辑：
     * 1. storeId 必须携带
     * 2. h_room.device_id 如果是 EF96482708A4 这种字符串，优先查 lock_log.deviceMac
     * 3. h_room.device_id 如果是纯数字，再兼容查 lock_log.deviceId
     * 4. 兜底查 lock_log.room = 房间编号 num / 房号 nickNum
     * 5. 不再使用 roomId 去查 lock_log.deviceId
     */
    private List<LogDO> queryLockLogsByRoomDetail(RoomDetailRespVO detail, Long storeId) {
        if (detail == null || storeId == null) {
            return Collections.emptyList();
        }

        LocalDateTime beginTime = detail.getLiveInAt();
        LocalDateTime endTime = detail.getLiveOutAt() != null
                ? detail.getLiveOutAt()
                : LocalDateTime.now();

        // 房间表 h_room.device_id
        // 当前可能是 EF96482708A4 这种设备 MAC / SN
        String roomDeviceId = StrUtil.trimToNull(detail.getDeviceId());

        // 房间编号，对应 RoomDetailRespVO.num
        String roomNum = StrUtil.trimToNull(detail.getNum());

        // 房号，对应 RoomDetailRespVO.nickNum
        String roomNickNum = StrUtil.trimToNull(detail.getNickNum());

        Long numericDeviceId = null;
        if (StrUtil.isNotBlank(roomDeviceId) && NumberUtil.isLong(roomDeviceId)) {
            numericDeviceId = Long.valueOf(roomDeviceId);
        }

        List<LogDO> lockLogList = logMongoRepository.selectByRoomLockContextAndStoreIdAndTimeRange(
                storeId,
                roomDeviceId,
                numericDeviceId,
                roomNum,
                roomNickNum,
                beginTime,
                endTime);

        if (CollUtil.isNotEmpty(lockLogList)) {
            lockLogList.forEach(log -> {
                decorateLog(log);
                repairBClientPhysicalLogDeviceMacForDisplay(log, roomDeviceId);
            });
        }

        return lockLogList;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<RoomLockLogPageRespVO> getRoomLockLogPage(RoomLockLogPageReqVO reqVO) {
        requireStorePermission(reqVO == null ? null : reqVO.getStoreId());
        if (reqVO == null || reqVO.getStoreId() == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        String deviceMac = StrUtil.trimToNull(reqVO.getDeviceMac());
        if (deviceMac == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_DEVICE_MAC_REQUIRED);
        }

        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceMac(reqVO.getStoreId(), deviceMac);
        if (bind == null || bind.getRoomId() == null) {
            return PageResult.empty();
        }

        RoomDetailRespVO detail = new RoomDetailRespVO();
        detail.setRoomId(bind.getRoomId());
        detail.setStoreId(reqVO.getStoreId());
        detail.setDeviceId(deviceMac);

        LocalDateTime[] responseTime = reqVO.getResponseTime();
        LocalDateTime beginTime = responseTime != null && responseTime.length > 0 && responseTime[0] != null
                ? responseTime[0]
                : LocalDateTime.now().minusDays(7);
        LocalDateTime endTime = responseTime != null && responseTime.length > 1 && responseTime[1] != null
                ? responseTime[1]
                : LocalDateTime.now();

        String roomDeviceId = StrUtil.trimToNull(detail.getDeviceId());
        String roomNum = StrUtil.trimToNull(detail.getNum());
        String roomNickNum = StrUtil.trimToNull(detail.getNickNum());

        Long numericDeviceId = null;
        if (StrUtil.isNotBlank(roomDeviceId) && NumberUtil.isLong(roomDeviceId)) {
            numericDeviceId = Long.valueOf(roomDeviceId);
        }

        List<LogDO> rawList = logMongoRepository.selectRoomLockLogsForQuery(
                reqVO.getStoreId(),
                roomDeviceId,
                numericDeviceId,
                roomNum,
                roomNickNum,
                beginTime,
                endTime,
                reqVO);

        if (CollUtil.isEmpty(rawList)) {
            return PageResult.empty();
        }

        rawList.forEach(log -> {
            decorateLog(log);
            repairBClientPhysicalLogDeviceMacForDisplay(log, roomDeviceId);
        });

        List<RoomLockLogPageRespVO> filteredList = rawList.stream()
                .map(log -> LockLogViewConverter.convert(log, roomNum, roomNickNum))
                .filter(row -> LockLogViewConverter.match(
                        row,
                        reqVO.getCategory(),
                        reqVO.getCmd(),
                        reqVO.getActionMode(),
                        reqVO.getOperationMode(),
                        reqVO.getDataChannel(),
                        reqVO.getPlatformSource(),
                        reqVO.getResultStatus(),
                        reqVO.getDeviceMac(),
                        reqVO.getPhone(),
                        reqVO.getMessageId(),
                        reqVO.getKeyword()))
                .collect(Collectors.toList());

        long total = filteredList.size();
        if (total <= 0) {
            return PageResult.empty();
        }

        int pageNo = reqVO.getPageNo() == null || reqVO.getPageNo() < 1 ? 1 : reqVO.getPageNo();
        int pageSize = reqVO.getPageSize() == null || reqVO.getPageSize() < 1 ? 10 : reqVO.getPageSize();
        int fromIndex = Math.min((pageNo - 1) * pageSize, filteredList.size());
        int toIndex = Math.min(fromIndex + pageSize, filteredList.size());

        return new PageResult<>(filteredList.subList(fromIndex, toIndex), total);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<RoomLockLogPageRespVO> getRoomLockLogPage(Long liveOrderId, RoomLockLogPageReqVO reqVO) {
        requireStorePermission(reqVO == null ? null : reqVO.getStoreId());
        if (liveOrderId == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (reqVO == null || reqVO.getStoreId() == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        RoomDetailBaseVO baseDetail = liveOrderMapper.selectRoomDetailByOrderIdAndStoreId(
                liveOrderId,
                reqVO.getStoreId());
        if (baseDetail == null) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }

        RoomDetailRespVO detail = buildRoomDetailRespVO(baseDetail, reqVO.getStoreId());
        detail.setDeviceId(queryMasterLockMac(reqVO.getStoreId(), detail.getRoomId()));

        LocalDateTime[] responseTime = reqVO.getResponseTime();
        LocalDateTime beginTime = responseTime != null && responseTime.length > 0 && responseTime[0] != null
                ? responseTime[0]
                : detail.getLiveInAt();
        LocalDateTime endTime = responseTime != null && responseTime.length > 1 && responseTime[1] != null
                ? responseTime[1]
                : (detail.getLiveOutAt() != null ? detail.getLiveOutAt() : LocalDateTime.now());

        String roomDeviceId = StrUtil.trimToNull(detail.getDeviceId());
        String roomNum = StrUtil.trimToNull(detail.getNum());
        String roomNickNum = StrUtil.trimToNull(detail.getNickNum());

        Long numericDeviceId = null;
        if (StrUtil.isNotBlank(roomDeviceId) && NumberUtil.isLong(roomDeviceId)) {
            numericDeviceId = Long.valueOf(roomDeviceId);
        }

        List<LogDO> rawList = logMongoRepository.selectRoomLockLogsForQuery(
                reqVO.getStoreId(),
                roomDeviceId,
                numericDeviceId,
                roomNum,
                roomNickNum,
                beginTime,
                endTime,
                reqVO);

        if (CollUtil.isEmpty(rawList)) {
            return PageResult.empty();
        }

        rawList.forEach(log -> {
            decorateLog(log);
            repairBClientPhysicalLogDeviceMacForDisplay(log, roomDeviceId);
        });

        List<RoomLockLogPageRespVO> filteredList = rawList.stream()
                .map(log -> LockLogViewConverter.convert(log, roomNum, roomNickNum))
                .filter(row -> LockLogViewConverter.match(
                        row,
                        reqVO.getCategory(),
                        reqVO.getCmd(),
                        reqVO.getActionMode(),
                        reqVO.getOperationMode(),
                        reqVO.getDataChannel(),
                        reqVO.getPlatformSource(),
                        reqVO.getResultStatus(),
                        reqVO.getDeviceMac(),
                        reqVO.getPhone(),
                        reqVO.getMessageId(),
                        reqVO.getKeyword()))
                .collect(Collectors.toList());

        long total = filteredList.size();
        if (total <= 0) {
            return PageResult.empty();
        }

        int pageNo = reqVO.getPageNo() == null || reqVO.getPageNo() < 1 ? 1 : reqVO.getPageNo();
        int pageSize = reqVO.getPageSize() == null || reqVO.getPageSize() < 1 ? 10 : reqVO.getPageSize();
        int fromIndex = Math.min((pageNo - 1) * pageSize, filteredList.size());
        int toIndex = Math.min(fromIndex + pageSize, filteredList.size());

        return new PageResult<>(filteredList.subList(fromIndex, toIndex), total);
    }

    /**
     * 卡记录状态：已过期
     */
    private static final Integer CARD_RECORD_STATUS_EXPIRED = 0;

    /**
     * 卡记录状态：生效中
     */
    private static final Integer CARD_RECORD_STATUS_ACTIVE = 1;

    /**
     * 卡记录状态：已重制
     */
    private static final Integer CARD_RECORD_STATUS_REMAKE = 2;

    /**
     * 卡记录状态：待生效
     */
    private static final Integer CARD_RECORD_STATUS_PENDING = 3;

    /**
     * 卡记录状态：已清卡 / 已删卡
     */
    private static final Integer CARD_RECORD_STATUS_CLEARED = 4;

    /**
     * 修正卡片状态
     *
     * 注意：
     * 1. 这个方法会更新数据库；
     * 2. 不建议在查询详情接口中调用；
     * 3. 如果必须调用，必须传入 storeId；
     * 4. status = 3 表示待生效，不能当成已删卡；
     * 5. status = 4 表示已清卡 / 已删卡，不能被恢复成生效中；
     * 6. 如果同一卡号最新一条是已清卡，则整组不再恢复历史卡；
     * 7. 更新卡记录必须带 id + storeId，不能只按 id 更新。
     *
     * @param cardRecordList 卡记录列表
     * @param storeId        当前门店 ID
     */
    private void normalizeCardStatus(List<CardRecordDO> cardRecordList, Long storeId) {
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        if (CollUtil.isEmpty(cardRecordList)) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        /*
         * 1. 处理有卡号的数据。
         */
        Map<String, List<CardRecordDO>> groupByCardNo = cardRecordList.stream()
                .filter(Objects::nonNull)
                .filter(item -> StrUtil.isNotBlank(item.getCardNumber()))
                .collect(Collectors.groupingBy(item -> StrUtil.trim(item.getCardNumber())));

        for (Map.Entry<String, List<CardRecordDO>> entry : groupByCardNo.entrySet()) {
            String cardNumber = entry.getKey();
            List<CardRecordDO> sameCardList = entry.getValue();

            if (CollUtil.isEmpty(sameCardList)) {
                continue;
            }

            /*
             * 按 createTime + id 倒序。
             * 最新记录排在第一条。
             */
            sameCardList.sort(Comparator
                    .comparing(CardRecordDO::getCreateTime, Comparator.nullsLast(LocalDateTime::compareTo))
                    .thenComparing(CardRecordDO::getId, Comparator.nullsLast(Long::compareTo))
                    .reversed());

            CardRecordDO latestRecord = sameCardList.get(0);
            if (latestRecord == null || latestRecord.getId() == null) {
                continue;
            }

            Integer latestStatus = latestRecord.getStatus();

            /*
             * 关键规则 1：
             * 如果同一卡号最新一条已经是已清卡 / 已删卡，
             * 那么这组卡号不能再自动恢复任何历史记录为生效中。
             *
             * 例如：
             * 4136 status = 4 已清卡
             * 4134 status = 2 已重制
             *
             * 这种情况下 4134 不能恢复为 1。
             */
            if (Objects.equals(latestStatus, CARD_RECORD_STATUS_CLEARED)) {
                log.info(
                        "[normalizeCardStatus][最新卡已清卡，整组不做状态修正，storeId={}, cardNumber={}, latestRecordId={}, latestStatus={}]",
                        storeId, cardNumber, latestRecord.getId(), latestStatus);
                continue;
            }

            /*
             * 关键规则 2：
             * status = 3 是待生效。
             * 待生效不能在详情查询或普通修正逻辑中自动改成生效中。
             *
             * 是否从待生效变成生效中，应该由明确的业务逻辑处理，
             * 比如制卡成功回调、定时任务、或者根据 beginTime 判断。
             */
            if (Objects.equals(latestStatus, CARD_RECORD_STATUS_PENDING)) {
                log.info(
                        "[normalizeCardStatus][最新卡待生效，整组暂不做自动修正，storeId={}, cardNumber={}, latestRecordId={}, latestStatus={}]",
                        storeId, cardNumber, latestRecord.getId(), latestStatus);
                continue;
            }

            /*
             * 2. 正常修正：
             * 最新记录：未过期 = 生效中，已过期 = 已过期。
             * 历史记录：已重制。
             */
            for (int i = 0; i < sameCardList.size(); i++) {
                CardRecordDO item = sameCardList.get(i);

                if (item == null || item.getId() == null) {
                    continue;
                }

                Integer oldStatus = item.getStatus();

                /*
                 * 已清卡 / 已删卡是终态，不允许自动修改。
                 */
                if (Objects.equals(oldStatus, CARD_RECORD_STATUS_CLEARED)) {
                    continue;
                }

                /*
                 * 待生效不在这里自动修改。
                 */
                if (Objects.equals(oldStatus, CARD_RECORD_STATUS_PENDING)) {
                    continue;
                }

                Integer targetStatus;

                if (i == 0) {
                    if (item.getValidTime() != null && item.getValidTime().isBefore(now)) {
                        targetStatus = CARD_RECORD_STATUS_EXPIRED;
                    } else {
                        targetStatus = CARD_RECORD_STATUS_ACTIVE;
                    }
                } else {
                    targetStatus = CARD_RECORD_STATUS_REMAKE;
                }

                if (!Objects.equals(oldStatus, targetStatus)) {
                    int updateRows = hCardRecordMapper.updateStatusByIdAndStoreId(
                            item.getId(),
                            storeId,
                            targetStatus);

                    log.info(
                            "[normalizeCardStatus][修正卡片状态，storeId={}, cardRecordId={}, cardNumber={}, oldStatus={}, newStatus={}, updateRows={}]",
                            storeId,
                            item.getId(),
                            cardNumber,
                            oldStatus,
                            targetStatus,
                            updateRows);
                }
            }
        }

        /*
         * 3. 没有卡号的数据，只处理过期。
         */
        List<CardRecordDO> noCardNoList = cardRecordList.stream()
                .filter(Objects::nonNull)
                .filter(item -> StrUtil.isBlank(item.getCardNumber()))
                .collect(Collectors.toList());

        for (CardRecordDO item : noCardNoList) {
            if (item == null || item.getId() == null) {
                continue;
            }

            Integer oldStatus = item.getStatus();

            /*
             * 已清卡 / 已删卡不能改。
             */
            if (Objects.equals(oldStatus, CARD_RECORD_STATUS_CLEARED)) {
                continue;
            }

            /*
             * 待生效不在这里自动改。
             */
            if (Objects.equals(oldStatus, CARD_RECORD_STATUS_PENDING)) {
                continue;
            }

            Integer targetStatus = oldStatus;

            if (item.getValidTime() != null && item.getValidTime().isBefore(now)) {
                targetStatus = CARD_RECORD_STATUS_EXPIRED;
            }

            if (!Objects.equals(oldStatus, targetStatus)) {
                int updateRows = hCardRecordMapper.updateStatusByIdAndStoreId(
                        item.getId(),
                        storeId,
                        targetStatus);

                log.info(
                        "[normalizeCardStatus][修正无卡号卡片状态，storeId={}, cardRecordId={}, oldStatus={}, newStatus={}, updateRows={}]",
                        storeId,
                        item.getId(),
                        oldStatus,
                        targetStatus,
                        updateRows);
            }
        }
    }

    /**
     * 解析日志查询使用的 deviceId
     *
     * 优先级：
     * 1. 房间绑定的 deviceId（能转 Long）
     * 2. 回退到 roomId（兼容你旧系统里 lock_log.deviceId 实际存 roomId 的情况）
     */
    private Long resolveLogDeviceId(RoomDetailRespVO detail) {
        if (detail.getDeviceId() != null && !detail.getDeviceId().trim().isEmpty()) {
            try {
                return Long.valueOf(detail.getDeviceId().trim());
            } catch (NumberFormatException ex) {
                log.warn("房间 deviceId 不是数字，尝试回退 roomId 查询日志，deviceId={}", detail.getDeviceId());
            }
        }
        return detail.getRoomId();
    }

    /**
     * 展示层兜底：已经入库的历史 B1 伪 MAC 也不要再展示到页面。
     * 只要当前订单房间能解析到真实门锁 MAC，就用真实 MAC 替换 000C9C0C0102 这类伪值。
     */
    private void repairBClientPhysicalLogDeviceMacForDisplay(LogDO logDO, String roomLockMac) {
        if (logDO == null || !isValidLockMac(roomLockMac)) {
            return;
        }
        String cmd = StrUtil.blankToDefault(logDO.getCmd(), "").toUpperCase();
        if (!"B1".equals(cmd) && !"B2".equals(cmd) && !"B3".equals(cmd)) {
            return;
        }
        String currentMac = normalizeLockMac(logDO.getDeviceMac());
        if (isValidLockMac(currentMac) && currentMac.equalsIgnoreCase(normalizeLockMac(roomLockMac))) {
            return;
        }
        if (StrUtil.isBlank(currentMac) || isB1PseudoMac(currentMac)) {
            logDO.setDeviceMac(normalizeLockMac(roomLockMac));
            if (StrUtil.isNotBlank(logDO.getDescription()) && StrUtil.isNotBlank(currentMac)) {
                logDO.setDescription(logDO.getDescription().replace(currentMac, normalizeLockMac(roomLockMac)));
            }
        }
    }

    /**
     * 日志展示增强：
     * 1. 追加原始报文
     * 2. 手机号脱敏
     */
    private void decorateLog(LogDO logDO) {
        if (logDO == null) {
            return;
        }

        String desc = logDO.getDescription() == null ? "" : logDO.getDescription();
        String raw = logDO.getContentStr() == null ? "" : logDO.getContentStr();
        if (!raw.isEmpty()) {
            logDO.setDescription(desc + "，原始数据：" + raw);
        }

        if (logDO.getPhone() != null && !logDO.getPhone().trim().isEmpty()) {
            logDO.setPhone(maskPhone(logDO.getPhone()));
        }
    }

    /**
     * 手机号脱敏
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return phone;
        }
        String value = phone.trim();
        if (value.length() < 7) {
            return value;
        }
        return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
    }

    /**
     * 获取当前物业ID
     */
    private Integer getTenantId() {
        Object tenant = TenantContextHolder.getRequiredTenantId();
        return Integer.valueOf(String.valueOf(tenant));
    }

    /**
     * 换房
     *
     * 逻辑：
     * 1. 校验原入住单
     * 2. 校验新房间
     * 3. 校验新房间是否已被占用
     * 4. 创建新入住单
     * 5. 原入住单改为已换房/已退房
     * 6. 原房间改脏房
     * 7. 复制客人到新入住单，并把原客人改为已离店
     * 8. 写换房日志
     * 9. 联动更新工单和聊天记录
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long changeRoom(LiveOrderChangeRoomReqVO reqVO) {
        requireStorePermission(reqVO == null ? null : reqVO.getStoreId());

        // ============================================================
        // 1. 基础参数校验：校验请求对象、门店ID、原入住单ID、新房间ID
        // ============================================================

        // 1.1 校验换房请求对象不能为空
        if (reqVO == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_REQ_REQUIRED);
        }

        // 1.2 从请求对象中取出核心参数
        Long storeId = reqVO.getStoreId();
        Long oldOrderId = reqVO.getOldOrderId();
        Long newRoomId = reqVO.getNewRoomId();

        // 1.3 校验门店ID不能为空，换房必须基于当前门店操作，避免跨门店数据污染
        if (storeId == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_STORE_ID_REQUIRED);
        }

        // 1.4 校验原入住单ID不能为空
        if (oldOrderId == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_ID_REQUIRED);
        }

        // 1.5 校验新房间ID不能为空
        if (newRoomId == null) {
            throw exception(ErrorCodeConstants.ROOM_ID_REQUIRED);
        }

        // 1.6 当前操作时间，用于新订单入住时间、旧订单关闭时间、房态更新时间、日志时间等
        LocalDateTime now = LocalDateTime.now();

        // 1.7 当前操作人，用于 creator、updater、操作日志、工单记录等
        String operator = getOperator();

        try {

            // ============================================================
            // 2. 原入住单校验：查询并锁定原入住单，校验是否允许换房
            // ============================================================

            // 2.1 根据 oldOrderId + storeId 查询原入住单，并加锁
            // 目的：
            // 1）保证当前订单属于当前门店
            // 2）防止并发换房、退房、续住等操作同时修改该入住单
            LiveOrderDO oldOrder = liveOrderMapper.selectByIdAndStoreIdForUpdate(oldOrderId, storeId);

            // 2.2 原入住单不存在，或者不属于当前门店
            if (oldOrder == null) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_NOT_EXISTS);
            }

            // 2.3 只有入住中的订单才允许换房
            // status = 1 表示入住中
            if (!Objects.equals(oldOrder.getStatus(), 1)) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_STATUS_NOT_ALLOW_CHANGE_ROOM);
            }

            // 2.4 如果原订单已经被换房替代，则不允许重复换房
            // isReplaced = 1 表示该订单已经作为旧订单被关闭
            if (Objects.equals(oldOrder.getIsReplaced(), 1)) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_ALREADY_REPLACED);
            }

            // 2.5 取出原订单中的原房间ID和原退房时间
            Long oldRoomId = oldOrder.getRoomId();
            LocalDateTime oldLiveOutAt = oldOrder.getLiveOutAt();

            // 2.6 原入住单必须绑定房间，否则无法执行换房
            if (oldRoomId == null) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_ROOM_ID_EMPTY);
            }

            // 2.7 新房间不能和原房间相同
            if (Objects.equals(oldRoomId, newRoomId)) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_SAME_ROOM);
            }

            // 2.8 如果原订单退房时间已经到期，则不允许换房
            // 例如：订单已经超过退房时间，但还没有正常退房，这种情况不建议继续换房
            if (oldLiveOutAt != null && !oldLiveOutAt.isAfter(now)) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_LIVE_OUT_TIME_INVALID);
            }

            // ============================================================
            // 3. 房间校验：锁定原房间、新房间，并校验新房间是否可入住
            // ============================================================

            // 3.1 根据 oldRoomId + storeId 查询并锁定原房间
            // 目的：
            // 1）确认原房间属于当前门店
            // 2）防止并发修改原房间状态
            RoomDO oldRoom = roomMapper.selectByIdAndStoreIdForUpdate(oldRoomId, storeId);

            // 3.2 原房间不存在，或者不属于当前门店
            if (oldRoom == null) {
                throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
            }

            // 3.3 根据 newRoomId + storeId 查询并锁定新房间
            // 目的：
            // 1）确认新房间属于当前门店
            // 2）防止多个订单同时换入同一个房间
            RoomDO newRoom = roomMapper.selectByIdAndStoreIdForUpdate(newRoomId, storeId);

            // 3.4 新房间不存在，或者不属于当前门店
            if (newRoom == null) {
                throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
            }

            // 3.5 校验新房间是否允许换入
            // 一般这里会校验：
            // 1）新房间是否空闲
            // 2）新房间是否可用
            // 3）新房间是否清洁
            // 4）新房间是否维修中
            // 具体规则由 validateNewRoomCanChangeIn 方法内部控制
            validateNewRoomCanChangeIn(newRoom);

            // 3.6 校验新房间在当前时间段内是否已经存在冲突入住单
            // 条件必须包含：
            // 1）storeId：当前门店
            // 2）newRoomId：新房间
            // 3）now：当前换房入住时间
            // 4）oldLiveOutAt：原订单退房时间
            // 5）oldOrderId：排除当前原订单
            boolean conflict = liveOrderMapper.existsConflictActiveOrderInRoom(
                    storeId,
                    newRoomId,
                    now,
                    oldLiveOutAt,
                    oldOrderId);

            // 3.7 如果新房间已有冲突入住单，则不允许换入
            if (conflict) {
                throw exception(ErrorCodeConstants.ROOM_ALREADY_OCCUPIED);
            }

            // ============================================================
            // 4. 换房核心流程：创建新入住单、关闭旧入住单、更新房态、复制入住人
            // ============================================================

            // 4.1 查询原入住单下的入住人
            // 后续会复制到新入住单下面，保证换房后入住人信息不丢失
            List<GuestsDO> oldGuests = guestsMapper.selectListByOrderIdAndStoreId(oldOrderId, storeId);

            // 4.2 如果原订单没有入住人，不中断换房，只记录日志
            if (CollUtil.isEmpty(oldGuests)) {
                log.info("[changeRoom][原订单没有入住人，继续换房，storeId={}, oldOrderId={}]", storeId, oldOrderId);
            }

            // 4.3 构建新入住单
            // 新订单代表换入新房间后的入住记录
            LiveOrderDO newOrder = new LiveOrderDO();

            // 4.4 新订单必须绑定当前门店
            newOrder.setStoreId(storeId);

            // 4.5 新订单绑定新房间
            newOrder.setRoomId(newRoomId);

            // 4.6 新订单状态设置为入住中
            newOrder.setStatus(1);

            // 4.7 新订单入住时间使用当前换房时间
            newOrder.setLiveInAt(now);

            // 4.8 新订单退房时间沿用原订单退房时间
            newOrder.setLiveOutAt(oldLiveOutAt);

            // 4.9 新订单记录原订单ID，方便追溯换房链路
            newOrder.setOriginalOrderId(oldOrderId);

            // 4.10 新订单本身不是被替代订单
            newOrder.setIsReplaced(0);

            // 4.11 设置创建人、更新人
            newOrder.setCreator(operator);
            newOrder.setUpdater(operator);

            // 4.12 设置创建时间、更新时间
            newOrder.setCreateTime(now);
            newOrder.setUpdateTime(now);

            // 4.13 设置逻辑删除标识
            newOrder.setDeleted(false);

            // 4.14 插入新入住单
            int insertRows = liveOrderMapper.insert(newOrder);

            // 4.15 获取新入住单ID
            Long newOrderId = newOrder.getId();

            // 4.16 校验新入住单是否创建成功
            if (insertRows <= 0 || newOrderId == null) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_FAILED);
            }

            // 4.17 根据新入住单ID生成订单编号
            String newOrderCode = buildLiveOrderCode(newOrderId);

            // 4.18 回写新订单编号
            // 注意这里必须带 newOrderId + storeId，避免跨门店更新
            int updateCodeRows = liveOrderMapper.updateCodeByIdAndStoreId(
                    newOrderId,
                    storeId,
                    newOrderCode,
                    operator,
                    now);

            // 4.19 校验订单编号是否更新成功
            if (updateCodeRows <= 0) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_FAILED);
            }

            // 4.20 同步设置到内存对象，后续日志描述会用到
            newOrder.setCode(newOrderCode);

            // 4.21 关闭原入住单
            // 一般会处理：
            // 1）原订单状态变更
            // 2）原订单 isReplaced = 1
            // 3）原订单更新时间、更新人
            // 注意这里必须带 oldOrderId + storeId
            int closeOldRows = liveOrderMapper.closeOldOrderForChangeRoom(
                    oldOrderId,
                    storeId,
                    now,
                    operator);

            // 4.22 校验原入住单是否关闭成功
            if (closeOldRows <= 0) {
                throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_FAILED);
            }

            // 4.23 更新原房间状态
            // 换房后，原房间一般应变为空闲、待清洁或其他业务状态
            // 注意这里必须带 oldRoomId + storeId
            int updateOldRoomRows = roomMapper.updateOldRoomAfterChangeRoom(
                    oldRoomId,
                    storeId,
                    operator,
                    now);

            // 4.24 校验原房间状态是否更新成功
            if (updateOldRoomRows <= 0) {
                throw exception(ErrorCodeConstants.ROOM_UPDATE_FAILED);
            }

            // 4.25 更新新房间状态
            // 换房后，新房间应变为入住中
            // 注意这里必须带 newRoomId + storeId
            int updateNewRoomRows = roomMapper.updateNewRoomAfterChangeRoom(
                    newRoomId,
                    storeId,
                    operator,
                    now);

            // 4.26 校验新房间状态是否更新成功
            if (updateNewRoomRows <= 0) {
                throw exception(ErrorCodeConstants.ROOM_UPDATE_FAILED);
            }

            // 4.27 复制原入住单下的入住人到新入住单
            // 目的：
            // 1）换房后新订单仍然能看到入住人
            // 2）原订单保留历史入住人
            // 3）新旧订单数据完整可追溯
            copyGuestsForChangeRoom(
                    oldGuests,
                    oldOrderId,
                    newOrderId,
                    storeId,
                    now,
                    oldLiveOutAt,
                    operator);

            // 4.28 转移原订单下的权益券到新订单
            // 换房后权益券应跟随订单，而不是过期
            int transferCouponRows = couponMapper.transferByOrderId(
                    oldOrderId,
                    newOrderId,
                    storeId,
                    now,
                    operator);
            if (transferCouponRows > 0) {
                log.info("[changeRoom][订单权益券已转移，oldOrderId={}, newOrderId={}, storeId={}, transferCount={}]",
                        oldOrderId, newOrderId, storeId, transferCouponRows);
            }

            // ============================================================
            // 5. 后置处理：房号查询、操作日志、工单/聊天同步、返回新订单ID
            // ============================================================

            // 5.1 查询原房间号，用于换房描述和操作日志
            String oldRoomNo = roomMapper.selectRoomNoByIdAndStoreId(oldRoomId, storeId);

            // 5.2 查询新房间号，用于换房描述和操作日志
            String newRoomNo = roomMapper.selectRoomNoByIdAndStoreId(newRoomId, storeId);

            // 5.3 构建换房操作描述
            // 一般包含：
            // 1）原房间号
            // 2）新房间号
            // 3）原房间ID
            // 4）新房间ID
            // 5）原订单编号
            // 6）新订单编号
            // 7）原订单ID
            String desc = buildChangeRoomDesc(
                    oldRoomNo,
                    newRoomNo,
                    oldRoomId,
                    newRoomId,
                    oldOrder.getCode(),
                    newOrderCode,
                    oldOrderId,
                    now);

            // 5.4 给原订单记录换房日志
            // 这样从原订单详情进入时，可以看到该订单被换到了哪个房间
            createChangeRoomLog(storeId, oldOrderId, OperationType.CHANGE_ROOM_OUT, desc);

            // 5.5 给新订单记录换房日志
            // 这样从新订单详情进入时，也能看到该订单来源于哪个原订单
            createChangeRoomLog(storeId, newOrderId, OperationType.CHANGE_ROOM_IN, desc);

            // 5.6 如果换房来源于工单或聊天消息，这里同步更新工单/聊天状态
            // 常见处理：
            // 1）更新工单状态为已处理
            // 2）绑定新订单ID
            // 3）绑定新房间ID
            // 4）写入前台回复消息
            // 5）提示前端刷新查看信息
            String roomChangeReason = resolveRoomChangeReason(reqVO.getWorkOrderId(), storeId);
            String changeRoomReplyText = String.format(
                    "换房成功，已从 %s 房间更换至 %s 房间%s",
                    StrUtil.blankToDefault(oldRoomNo, String.valueOf(oldRoomId)),
                    StrUtil.blankToDefault(newRoomNo, String.valueOf(newRoomId)),
                    StrUtil.isBlank(roomChangeReason) ? "" : "，换房原因：" + roomChangeReason);

            updateWorkOrderAfterChangeRoom(
                    storeId,
                    reqVO.getWorkOrderId(),
                    reqVO.getChatId(),
                    oldOrderId,
                    newOrderId,
                    oldRoomId,
                    newRoomId,
                    oldRoomNo,
                    newRoomNo,
                    oldLiveOutAt,
                    desc,
                    changeRoomReplyText);

            // 5.7 打印换房成功日志，方便后续通过日志排查完整链路
            log.info("[changeRoom][换房成功，storeId={}，原订单ID={}，新订单ID={}，原房间ID={}，新房间ID={}]",
                    storeId, oldOrderId, newOrderId, oldRoomId, newRoomId);

            // 5.8 返回新入住单ID
            return newOrderId;

        } catch (ServiceException e) {

            // ============================================================
            // 6. 业务异常处理：业务异常直接抛出，保留原始错误码
            // ============================================================

            throw e;

        } catch (Exception e) {

            // ============================================================
            // 7. 未知异常处理：记录完整错误日志，并统一抛出换房失败
            // ============================================================

            log.error("[changeRoom][换房失败，storeId={}，原订单ID={}，新房间ID={}]",
                    storeId, oldOrderId, newRoomId, e);

            throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_FAILED);
        }
    }

    private String buildLiveOrderCode(Long orderId) {
        return "RZ"
                + DateUtils.parseDateToStr("yyyyMMdd", new Date())
                + String.format("%08d", orderId);
    }

    /**
     * 校验换房目标房间是否允许换入。
     *
     * 最新业务规则：
     * 1. 只能换入正常客房，健身房、公共房、公共区域不能换；
     * 2. 前提必须是空房：live_status=1 或 clean_state 出现“入住中/在住”等中文状态时，绝对不能换；
     * 3. live_status=2 直接视为空房；
     * 4. live_status=0/null/空时，兼容历史中文 clean_state：干净房/净房/空净房/脏房/空脏房 视为空房；
     * 5. 空净房可以直接换；空脏房允许换，但前端必须二次确认；
     * 6. 维修、停用等异常清洁状态不允许换入。
     */
    private void validateNewRoomCanChangeIn(RoomDO room) {
        if (room == null) {
            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
        }

        String status = StrUtil.trimToEmpty(room.getStatus());
        String cleanState = normalizeCleanState(room.getCleanState());
        Integer liveStatus = room.getLiveStatus();

        log.info(
                "[validateNewRoomCanChangeIn][校验目标房间，roomId={}, storeId={}, status={}, type={}, cleanState={}, liveStatus={}, emptyForChange={}]",
                room.getId(),
                room.getStoreId(),
                status,
                room.getType(),
                cleanState,
                liveStatus,
                isEmptyRoomForChange(room));

        // 1. 房间必须启用：h_room.status = 1。空状态兼容历史数据，非 1 明确不允许。
        if (StrUtil.isNotBlank(status) && !"1".equals(status)) {
            throw exception(ErrorCodeConstants.ROOM_STATUS_NOT_ALLOW_CHECK_IN);
        }

        // 2. 公共区域不允许换房：type = 1 是强规则；关键词是历史数据兜底。
        if (isPublicAreaRoom(room)) {
            throw exception(ErrorCodeConstants.ROOM_CHANGE_TARGET_PUBLIC_AREA);
        }

        // 3. 维修、停用这类异常清洁状态不允许换入。
        if (isAbnormalCleanState(cleanState)) {
            throw exception(ErrorCodeConstants.ROOM_STATUS_NOT_ALLOW_CHECK_IN);
        }

        // 4. 换房目标必须是空房。
        // 不能只判断 live_status=2，因为老数据存在 live_status=0/null，但 clean_state
        // 中文记录为“干净房/脏房”的情况。
        // live_status=1 或 clean_state=入住中/在住/已入住 等中文状态，仍然会被强制拦截。
        if (!isEmptyRoomForChange(room)) {
            log.warn(
                    "[validateNewRoomCanChangeIn][目标房间不是可换入空房，禁止换房，roomId={}, storeId={}, nickNum={}, status={}, type={}, cleanState={}, liveStatus={}]",
                    room.getId(),
                    room.getStoreId(),
                    room.getNickNum(),
                    status,
                    room.getType(),
                    cleanState,
                    liveStatus);
            throw exception(ErrorCodeConstants.ROOM_CHANGE_TARGET_NOT_EMPTY);
        }

        log.info(
                "[validateNewRoomCanChangeIn][目标房间允许换入，roomId={}, storeId={}, status={}, type={}, cleanState={}, liveStatus={}, dirtyRoom={}]",
                room.getId(),
                room.getStoreId(),
                status,
                room.getType(),
                cleanState,
                liveStatus,
                isDirtyRoomForChange(cleanState));
    }

    /**
     * 兼容 clean_state 历史中文值。
     */
    private String normalizeCleanState(String cleanState) {
        String state = StrUtil.trimToEmpty(cleanState).replaceAll("\\s+", "");
        if (StrUtil.isBlank(state)) {
            return "";
        }
        if (CLEAN_ROOM_STATES.contains(state)) {
            return "干净房";
        }
        if (DIRTY_ROOM_STATES.contains(state)) {
            return "脏房";
        }
        return state;
    }

    /**
     * clean_state 是否表示异常房态。
     */
    private boolean isAbnormalCleanState(String cleanState) {
        if (StrUtil.isBlank(cleanState)) {
            return false;
        }
        return ABNORMAL_CLEAN_STATES.stream().anyMatch(cleanState::contains);
    }

    /**
     * clean_state 是否表示历史中文入住状态。
     */
    private boolean isOccupiedByCleanState(String cleanState) {
        if (StrUtil.isBlank(cleanState)) {
            return false;
        }
        return OCCUPIED_CLEAN_STATE_KEYWORDS.stream().anyMatch(cleanState::contains);
    }

    /**
     * clean_state 是否表示空净房/空脏房。
     */
    private boolean isEmptyByCleanState(String cleanState) {
        if (StrUtil.isBlank(cleanState)) {
            return false;
        }
        return "干净房".equals(cleanState)
                || "脏房".equals(cleanState)
                || cleanState.contains("空");
    }

    /**
     * 是否是空脏房。后端不拦截，只用于日志；前端负责给操作人员二次确认。
     */
    private boolean isDirtyRoomForChange(String cleanState) {
        return "脏房".equals(cleanState) || StrUtil.contains(cleanState, "脏");
    }

    /**
     * 换房空房判断：数字 live_status 优先，中文 clean_state 兜底。
     */
    private boolean isEmptyRoomForChange(RoomDO room) {
        if (room == null) {
            return false;
        }

        Integer liveStatus = room.getLiveStatus();
        String cleanState = normalizeCleanState(room.getCleanState());

        // 已入住是强规则：无论 clean_state 是什么，都不能换入。
        if (Objects.equals(liveStatus, 1) || isOccupiedByCleanState(cleanState)) {
            return false;
        }

        // 正常新规则：2=空房。
        if (Objects.equals(liveStatus, 2)) {
            return true;
        }

        // 历史兼容：0/null 未维护时，用中文 clean_state 判断是否空房。
        if (Objects.equals(liveStatus, 0) || liveStatus == null) {
            return isEmptyByCleanState(cleanState);
        }

        // 其它异常数字状态，为安全起见不允许换。
        return false;
    }

    /**
     * 判断是否为公共区域房间。
     *
     * 优先使用 h_room.type：0=正常房间，1=公用房间。
     * 关键词判断只用于兼容部分老数据，例如没有维护 type，但名称叫“健身房/公共房/电梯/门禁”。
     */
    private boolean isPublicAreaRoom(RoomDO room) {
        if (room == null) {
            return false;
        }
        if (Objects.equals(room.getType(), 1)) {
            return true;
        }

        String text = StrUtil.nullToEmpty(room.getName())
                + " " + StrUtil.nullToEmpty(room.getNickNum())
                + " " + StrUtil.nullToEmpty(room.getNum())
                + " " + StrUtil.nullToEmpty(room.getRemark());

        return PUBLIC_ROOM_KEYWORDS.stream().anyMatch(text::contains);
    }

    private void copyGuestsForChangeRoom(List<GuestsDO> oldGuests,
            Long oldOrderId,
            Long newOrderId,
            Long storeId,
            LocalDateTime now,
            LocalDateTime newLiveOutAt,
            String operator) {
        if (CollUtil.isEmpty(oldGuests)) {
            return;
        }

        for (GuestsDO oldGuest : oldGuests) {
            GuestsDO newGuest = new GuestsDO();
            newGuest.setOrderId(newOrderId);
            newGuest.setStoreId(storeId);
            newGuest.setName(oldGuest.getName());
            newGuest.setPhone(oldGuest.getPhone());
            newGuest.setIdNumber(oldGuest.getIdNumber());
            newGuest.setIsMain(oldGuest.getIsMain());
            newGuest.setStatus(1);
            newGuest.setLiveInAt(now);
            newGuest.setLiveOutAt(newLiveOutAt);
            newGuest.setCreateBy(operator);
            newGuest.setUpdateBy(operator);
            newGuest.setCreator(operator);
            newGuest.setUpdater(operator);
            newGuest.setCreateTime(now);
            newGuest.setUpdateTime(now);
            newGuest.setDeleted(false);

            int insertGuestRows = guestsMapper.insert(newGuest);
            if (insertGuestRows <= 0) {
                throw exception(ErrorCodeConstants.GUEST_CREATE_FAILED);
            }

            int leaveGuestRows = guestsMapper.updateGuestLeaveByIdAndStoreId(
                    oldGuest.getId(),
                    oldOrderId,
                    storeId,
                    now,
                    operator);
            if (leaveGuestRows <= 0) {
                throw exception(ErrorCodeConstants.GUEST_UPDATE_FAILED);
            }
        }
    }

    private String buildChangeRoomDesc(String oldRoomNo,
            String newRoomNo,
            Long oldRoomId,
            Long newRoomId,
            String oldOrderCode,
            String newOrderCode,
            Long oldOrderId,
            LocalDateTime changeRoomTime) {
        return String.format(
                "换房时间：%s，从 %s 房间换至 %s 房间（原订单号：%s，新订单号：%s）",
                formatDateTime(changeRoomTime),
                StrUtil.blankToDefault(oldRoomNo, String.valueOf(oldRoomId)),
                StrUtil.blankToDefault(newRoomNo, String.valueOf(newRoomId)),
                StrUtil.blankToDefault(oldOrderCode, String.valueOf(oldOrderId)),
                newOrderCode);
    }

    private void createChangeRoomLog(Long storeId,
            Long orderId,
            OperationType operationType,
            String desc) {
        operationLogService.createOperationLog(storeId, orderId, operationType, desc);
    }

    private void updateWorkOrderAfterChangeRoom(Long storeId,
            Long workOrderId,
            Long chatId,
            Long oldOrderId,
            Long newOrderId,
            Long oldRoomId,
            Long newRoomId,
            String oldRoomNo,
            String newRoomNo,
            LocalDateTime liveOutAt,
            String desc,
            String replyText) {
        updateWorkOrder(
                storeId,
                workOrderId,
                chatId,
                oldOrderId,
                newOrderId,
                newRoomId,
                oldRoomId,
                liveOutAt,
                replyText);

        log.info(
                "[updateWorkOrderAfterChangeRoom][换房联动完成，storeId={}, workOrderId={}, chatId={}, oldOrderId={}, newOrderId={}, oldRoomId={}, newRoomId={}, oldRoomNo={}, newRoomNo={}, desc={}]",
                storeId, workOrderId, chatId, oldOrderId, newOrderId, oldRoomId, newRoomId, oldRoomNo, newRoomNo, desc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkOut(Long orderId, Long storeId) {
        requireStorePermission(storeId);
        doCheckOut(orderId, storeId, OperationType.MANUAL_CHECK_OUT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void autoCheckOut(Long orderId, Long storeId) {
        doCheckOut(orderId, storeId, OperationType.AUTO_CHECK_OUT);
    }

    private void doCheckOut(Long orderId, Long storeId, OperationType operationType) {
        if (orderId == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_STORE_ID_REQUIRED);
        }
        if (operationType != OperationType.MANUAL_CHECK_OUT
                && operationType != OperationType.AUTO_CHECK_OUT) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_TYPE_INVALID,
                    operationType == null ? null : operationType.getCode());
        }

        String username = operationType == OperationType.AUTO_CHECK_OUT
                ? "system"
                : SecurityFrameworkUtils.getLoginUsername();
        if (StrUtil.isBlank(username)) {
            username = SecurityFrameworkUtils.getLoginUserNickname();
        }
        if (StrUtil.isBlank(username)) {
            username = "system";
        }

        LiveOrderCheckoutBO checkoutBO = liveOrderMapper.selectCheckoutContextByIdAndStoreId(orderId, storeId);

        if (checkoutBO == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_NOT_EXISTS);
        }
        if (!storeId.equals(checkoutBO.getStoreId())) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_STORE_NOT_MATCH);
        }
        if (ORDER_STATUS_CHECKED_OUT.equals(checkoutBO.getStatus())) {
            log.info("[doCheckOut][订单已经是已退房状态，本次按幂等成功处理，operationType={}, orderId={}, storeId={}, roomId={}]",
                    operationType.getCode(), orderId, storeId, checkoutBO.getRoomId());
            return;
        }
        if (!ORDER_STATUS_LIVING.equals(checkoutBO.getStatus())) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_STATUS_INVALID_FOR_CHECKOUT);
        }
        if (checkoutBO.getRoomId() == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_ROOM_ID_EMPTY);
        }

        LocalDateTime now = LocalDateTime.now();
        int liveOrderRows = liveOrderMapper.updateForCheckOut(orderId, storeId, now, username);
        if (liveOrderRows <= 0) {
            LiveOrderCheckoutBO latestCheckoutBO = liveOrderMapper.selectCheckoutContextByIdAndStoreId(orderId,
                    storeId);
            if (latestCheckoutBO != null && ORDER_STATUS_CHECKED_OUT.equals(latestCheckoutBO.getStatus())) {
                log.info("[doCheckOut][订单已被其它请求退房，本次按幂等成功处理，operationType={}, orderId={}, storeId={}, roomId={}]",
                        operationType.getCode(), orderId, storeId, latestCheckoutBO.getRoomId());
                return;
            }
            throw exception(ErrorCodeConstants.LIVE_ORDER_CHECKOUT_FAILED);
        }

        guestsMapper.batchCheckOutByOrderIdAndStoreId(orderId, storeId, now, username);

        int roomRows = roomMapper.updateAfterCheckOut(
                checkoutBO.getRoomId(),
                storeId,
                username,
                now);
        if (roomRows <= 0) {
            throw exception(ErrorCodeConstants.ROOM_UPDATE_FAILED);
        }

        int expiredCouponRows = couponMapper.expireByOrderId(orderId, storeId, now, username);
        if (expiredCouponRows > 0) {
            log.info("[doCheckOut][订单权益券已过期，orderId={}, storeId={}, expiredCount={}]",
                    orderId, storeId, expiredCouponRows);
        }

        String desc = operationType == OperationType.AUTO_CHECK_OUT
                ? "订单到达预计离店时间，系统自动退房，退房时间：" + formatDateTime(now)
                : "人工办理退房，退房时间：" + formatDateTime(now);
        operationLogService.createOperationLog(storeId, orderId, operationType, desc);
    }

    /**
     * 新增入住人。
     *
     * 核心规则：
     * 1. 当前仍在住（status=1/null）的相同手机号，继续判定为重复；
     * 2. 相同手机号已经离店（status=2），允许重新入住，并恢复原入住人记录；
     * 3. 重新入住后，入住人有效期以当前入住单 liveOutAt 为准；
     * 4. 使用入住单行锁，防止并发点击产生两条相同的在住记录。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addGuest(LiveOrderGuestAddReqVO reqVO) {
        requireStorePermission(reqVO == null ? null : reqVO.getStoreId());
        return doAddGuest(reqVO);
    }

    /** Legacy public QR flow; phone verification is performed by its dedicated controller.
     *  A signed order invitation is still required to close that separately documented boundary. */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addGuestFromQrcode(LiveOrderGuestAddReqVO reqVO) {
        return doAddGuest(reqVO);
    }

    private Long doAddGuest(LiveOrderGuestAddReqVO reqVO) {
        if (reqVO == null) {
            throw exception(LIVE_ORDER_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        Long orderId = reqVO.getOrderId();
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }
        if (orderId == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }

        // 先锁定当前入住单。相同订单的新增/恢复入住人请求会串行执行，避免并发重复。
        LiveOrderDO liveOrder = validateLiveOrderCanAddGuest(orderId, storeId);

        String name = StrUtil.trim(reqVO.getName());
        String phone = StrUtil.trim(reqVO.getPhone());
        String requestIdNumber = StrUtil.blankToDefault(StrUtil.trim(reqVO.getIdNumber()), null);
        String requestRemark = StrUtil.blankToDefault(StrUtil.trim(reqVO.getRemark()), null);

        if (StrUtil.isBlank(name)) {
            throw exception(LIVE_ORDER_GUEST_NAME_REQUIRED);
        }
        if (StrUtil.isBlank(phone)) {
            throw exception(LIVE_ORDER_GUEST_PHONE_REQUIRED);
        }

        LocalDateTime now = LocalDateTime.now();
        String operator = SecurityFrameworkUtils.getLoginUsername();
        if (StrUtil.isBlank(operator)) {
            operator = SecurityFrameworkUtils.getLoginUserDisplayName();
        }
        if (StrUtil.isBlank(operator)) {
            operator = "system";
        }

        // 相同手机号存在已离店记录时，恢复该记录，而不是直接判定重复。
        GuestsDO checkedOutGuest = guestsMapper
                .selectLatestCheckedOutByOrderIdAndStoreIdAndPhoneForUpdate(orderId, storeId, phone);

        String effectiveIdNumber = requestIdNumber != null
                ? requestIdNumber
                : checkedOutGuest != null ? checkedOutGuest.getIdNumber() : null;
        String effectiveRemark = requestRemark != null
                ? requestRemark
                : checkedOutGuest != null ? checkedOutGuest.getRemark() : null;
        Integer requestedIsMain = Objects.equals(reqVO.getIsMain(), 1) ? 1 : 0;
        Integer effectiveIsMain = checkedOutGuest != null && Objects.equals(checkedOutGuest.getIsMain(), 1)
                ? 1
                : requestedIsMain;

        // 这里只校验“当前在住”的记录；status=2 的历史离店记录不参与重复判断。
        validateGuestDuplicate(orderId, storeId, phone, effectiveIdNumber);

        Long guestId;
        boolean reactivated = checkedOutGuest != null;
        if (reactivated) {
            int updateCount = guestsMapper.reactivateCheckedOutGuest(
                    checkedOutGuest.getId(),
                    orderId,
                    storeId,
                    name,
                    phone,
                    effectiveIdNumber,
                    effectiveIsMain,
                    effectiveRemark,
                    now,
                    liveOrder.getLiveOutAt(),
                    operator);

            if (updateCount <= 0) {
                // 通常表示同一记录已被并发请求恢复，再次按重复入住处理。
                throw exception(LIVE_ORDER_GUEST_PHONE_DUPLICATE);
            }
            guestId = checkedOutGuest.getId();
        } else {
            GuestsDO guest = GuestsDO.builder()
                    .storeId(storeId)
                    .orderId(orderId)
                    .name(name)
                    .phone(phone)
                    .idNumber(effectiveIdNumber)
                    .liveInAt(now)
                    .liveOutAt(liveOrder.getLiveOutAt())
                    .status(1)
                    .isMain(effectiveIsMain)
                    .remark(effectiveRemark)
                    .build();
            guestsMapper.insert(guest);
            guestId = guest.getId();
        }

        OperationType guestOperationType = reactivated
                ? OperationType.REACTIVATE_GUEST
                : OperationType.ADD_GUEST;
        operationLogService.createOperationLog(
                storeId,
                liveOrder.getId(),
                guestOperationType,
                (reactivated ? "恢复同住人入住：" : "新增同住人：") + name
                        + "，" + (reactivated ? "恢复时间：" : "新增时间：") + formatDateTime(now)
                        + "，手机号：" + maskPhone(phone));

        log.info("[addGuest] 入住人处理成功，storeId={}, orderId={}, guestId={}, phone={}, reactivated={}",
                storeId, orderId, guestId, phone, reactivated);
        return guestId;
    }

    /**
     * 客人离店
     *
     * 业务规则：
     * 1. 只更新当前客人为已离店
     * 2. 若订单下还有其他未离店客人，则不关闭入住单、不改房间脏房
     * 3. 只有当最后一位客人离店时，才将入住单改为已退房，并将房间改为脏房
     */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkOutGuest(Long guestId, Long storeId) {
        requireStorePermission(storeId);
        LocalDateTime now = LocalDateTime.now();

        if (guestId == null) {
            throw exception(LIVE_ORDER_GUEST_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        String operator = SecurityFrameworkUtils.getLoginUserDisplayName();
        if (StrUtil.isBlank(operator)) {
            operator = "system";
        }

        /*
         * 这里建议使用 FOR UPDATE。
         *
         * 原因：
         * 如果同一个订单下有两个客人同时离店：
         * A 客人离店事务正在执行
         * B 客人离店事务也同时执行
         *
         * 如果没有订单维度锁，两个事务都有可能看到“还有 1 个未离店客人”，
         * 然后都 return，最终导致所有客人都离店了，但是订单没有退房。
         *
         * selectCheckoutContextByGuestIdAndStoreIdForUpdate 会联查客人 + 入住单，
         * 并锁住当前客人行和当前入住单行。
         */
        GuestCheckoutContextRespDTO context = guestsMapper.selectCheckoutContextByGuestIdAndStoreIdForUpdate(guestId,
                storeId);

        if (context == null) {
            throw exception(LIVE_ORDER_GUEST_NOT_EXISTS);
        }

        if (context.getOrderId() == null) {
            throw exception(LIVE_ORDER_GUEST_ORDER_ID_MISSING);
        }

        if (context.getStoreId() == null || !Objects.equals(context.getStoreId(), storeId)) {
            throw exception(LIVE_ORDER_STORE_NOT_MATCH);
        }

        if (Objects.equals(context.getGuestStatus(), GUEST_STATUS_CHECKED_OUT)) {
            throw exception(LIVE_ORDER_GUEST_ALREADY_CHECKED_OUT);
        }

        if (Objects.equals(context.getOrderStatus(), ORDER_STATUS_CHECKED_OUT)) {
            throw exception(LIVE_ORDER_ORDER_ALREADY_CHECKED_OUT_FOR_GUEST);
        }

        int guestUpdateRows = guestsMapper.markGuestCheckedOut(
                guestId,
                storeId,
                now,
                operator);

        if (guestUpdateRows <= 0) {
            throw exception(LIVE_ORDER_GUEST_CHECKOUT_FAILED);
        }

        operationLogService.createOperationLog(
                storeId,
                context.getOrderId(),
                OperationType.GUEST_CHECK_OUT,
                "同住人离店：" + context.getGuestName() + "，离店时间：" + formatDateTime(now));

        long remainCount = guestsMapper.countNotCheckedOutByOrderIdAndStoreId(
                context.getOrderId(),
                storeId);

        if (remainCount > 0) {
            log.info("[checkOutGuest][客人离店完成，但订单下仍有其他未离店客人，不执行整单退房，storeId={}, orderId={}, guestId={}, remainCount={}]",
                    storeId, context.getOrderId(), guestId, remainCount);
            return;
        }

        int orderUpdateRows = liveOrderMapper.markOrderCheckedOut(
                context.getOrderId(),
                storeId,
                now,
                operator);

        if (orderUpdateRows > 0) {
            if (context.getRoomId() == null) {
                throw exception(LIVE_ORDER_ROOM_ID_MISSING);
            }

            int roomUpdateRows = roomMapper.markRoomDirty(
                    context.getRoomId(),
                    storeId,
                    now,
                    operator);

            if (roomUpdateRows <= 0) {
                throw exception(LIVE_ORDER_ROOM_DIRTY_UPDATE_FAILED);
            }

            int expiredCouponRows = couponMapper.expireByOrderId(
                    context.getOrderId(),
                    storeId,
                    now,
                    operator);
            if (expiredCouponRows > 0) {
                log.info("[checkOutGuest][最后一位客人离店，订单权益券已过期，orderId={}, storeId={}, expiredCount={}]",
                        context.getOrderId(), storeId, expiredCouponRows);
            }

            operationLogService.createOperationLog(
                    storeId,
                    context.getOrderId(),
                    OperationType.ALL_GUESTS_CHECK_OUT,
                    "最后一位住客离店，系统同步完成整单退房，退房时间：" + formatDateTime(now));

            log.info("[checkOutGuest][最后一位客人离店，整单退房完成，storeId={}, orderId={}, roomId={}]",
                    storeId, context.getOrderId(), context.getRoomId());
        } else {
            log.warn("[checkOutGuest][入住单已被其他请求退房，本次不重复处理，storeId={}, orderId={}]",
                    storeId, context.getOrderId());
        }
    }

    /**
     * 查询入住单下的入住人列表
     */
    @Override
    public List<LiveOrderGuestRespVO> getGuestList(Long orderId) {
        validateLiveOrderExists(orderId);
        return guestsMapper.selectGuestListByOrderId(orderId);
    }

    /**
     * 续住
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void continueStay(LiveOrderContinueStayReqVO reqVO) {
        requireStorePermission(reqVO == null ? null : reqVO.getStoreId());
        log.info("[continueStay] 开始续住，storeId={}, orderId={}, roomId={}, extendStayTime={}, workOrderId={}, chatId={}",
                reqVO != null ? reqVO.getStoreId() : null,
                reqVO != null ? reqVO.getOrderId() : null,
                reqVO != null ? reqVO.getRoomId() : null,
                reqVO != null ? reqVO.getExtendStayTime() : null,
                reqVO != null ? reqVO.getWorkOrderId() : null,
                reqVO != null ? reqVO.getChatId() : null);

        // 1. 基础校验 + 查询入住单
        LiveOrderDO order = validateAndGetOrderExt(reqVO);

        Long storeId = reqVO.getStoreId();
        Long orderId = reqVO.getOrderId();
        Long roomId = reqVO.getRoomId();

        LocalDateTime oldLiveOutAt = order.getLiveOutAt();

        // 2. 校验续住时间
        validateExtendStayTime(order, reqVO.getExtendStayTime());

        // 3. 如有工单，先做联表校验
        LiveOrderContinueStayContextRespVO workOrderContext = null;
        if (reqVO.getWorkOrderId() != null) {
            workOrderContext = validateWorkOrderContext(reqVO);
        }

        // 4. 如有聊天记录，先做联表校验
        LiveOrderContinueStayContextRespVO chatContext = null;
        if (reqVO.getChatId() != null) {
            chatContext = validateChatContext(reqVO);
        }

        String operator = getOperator();
        LocalDateTime now = LocalDateTime.now();

        // 5. 更新主入住单：必须带 storeId
        int updateOrderCount = liveOrderMapper.continueStay(
                storeId,
                orderId,
                roomId,
                oldLiveOutAt,
                reqVO.getExtendStayTime(),
                operator,
                now);

        if (updateOrderCount <= 0) {
            log.warn("[continueStay] 更新入住单失败，storeId={}, orderId={}, roomId={}, oldLiveOutAt={}, newLiveOutAt={}",
                    storeId, orderId, roomId, oldLiveOutAt, reqVO.getExtendStayTime());
            throw exception(LIVE_ORDER_CONTINUE_STAY_FAILED);
        }

        // 订单时间是有效期权威值，同时同步仍在住客人的预计离店时间，修复小程序因两表时间不一致而查不到订单。
        int updateGuestCount = guestsMapper.extendActiveGuestsStay(
                orderId,
                storeId,
                reqVO.getExtendStayTime(),
                operator,
                now);
        log.info("[continueStay] 已同步在住客人有效期，storeId={}, orderId={}, guestCount={}, newLiveOutAt={}",
                storeId, orderId, updateGuestCount, reqVO.getExtendStayTime());

        // 6. 如果有续房工单，更新工单状态和续住时间：必须带 storeId
        if (workOrderContext != null) {
            int updateWorkOrderCount = roomExtensionMapper.approveContinueStayWorkOrder(
                    storeId,
                    reqVO.getWorkOrderId(),
                    orderId,
                    roomId,
                    reqVO.getExtendStayTime(),
                    reqVO.getRemark(),
                    operator,
                    now);

            if (updateWorkOrderCount <= 0) {
                log.warn("[continueStay] 更新续住工单失败，storeId={}, workOrderId={}, orderId={}, roomId={}",
                        storeId, reqVO.getWorkOrderId(), orderId, roomId);
                throw exception(ROOM_EXTENSION_UPDATE_FAILED);
            }
        }

        // 7. 如果传了 chatId，把原聊天记录置为已读/已处理：必须带 storeId
        if (chatContext != null) {
            int updateChatCount = chatRecordMapper.markContinueStayChatProcessed(
                    storeId,
                    reqVO.getChatId(),
                    orderId,
                    reqVO.getWorkOrderId(),
                    operator,
                    now);

            if (updateChatCount <= 0) {
                log.warn("[continueStay] 更新聊天记录失败，storeId={}, chatId={}, orderId={}, workOrderId={}",
                        storeId, reqVO.getChatId(), orderId, reqVO.getWorkOrderId());
                throw exception(CHAT_RECORD_UPDATE_FAILED);
            }

            // 续住审批链路这里是通过 Mapper 直接把 h_chat_record.status 改成 1。
            // 直接改库不会触发 ChatRecordService 里的 WebSocket 状态事件，
            // 导致 B 端处理成功后，PC 待处理面板仍保留本地缓存。
            // 因此更新成功后再调用统一服务方法：数据库已是已读时会按幂等成功返回，
            // 并补发 MESSAGE_STATUS_CHANGED 给 PC，通知其移除弹框。
            chatRecordService.markMessageAsRead(reqVO.getChatId(), storeId);
        }

        // 8. 如果存在工单，则插入一条新的前台回复消息，并同步插入 h_message 给小程序顶部铃铛展示
        if (workOrderContext != null) {
            ChatRecordDO finishRecord = buildContinueStayFinishChatRecord(workOrderContext, reqVO, operator, now);
            finishRecord.setStoreId(storeId);
            if (chatRecordMapper.insert(finishRecord) <= 0) {
                throw exception(CHAT_RECORD_CREATE_FAILED);
            }
            insertContinueStayFinishMessage(workOrderContext, reqVO, finishRecord.getText());
        }

        // 9. 写操作日志：必须写入 storeId
        OperationLogSaveReqVO logReqVO = new OperationLogSaveReqVO();
        logReqVO.setStoreId(storeId);
        logReqVO.setOrderId(orderId);
        logReqVO.setOperationType(OperationType.EXTEND_STAY.getCode());
        logReqVO.setCreator(SecurityFrameworkUtils.getLoginUsername());
        logReqVO.setOperationDesc(
                buildOperateLogDesc(oldLiveOutAt, reqVO.getExtendStayTime(), reqVO.getRemark()));
        operationLogService.createOperationLog(logReqVO);

        log.info("[continueStay] 续住成功，storeId={}, orderId={}, roomId={}, oldLiveOutAt={}, newLiveOutAt={}",
                storeId, orderId, roomId, oldLiveOutAt, reqVO.getExtendStayTime());
    }

    /**
     * 校验并获取订单
     */
    private LiveOrderDO validateAndGetOrder(LiveOrderContinueStayReqVO reqVO) {
        if (reqVO.getOrderId() == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (reqVO.getExtendStayTime() == null) {
            throw exception(LIVE_ORDER_EXTEND_STAY_TIME_REQUIRED);
        }

        LiveOrderDO order = liveOrderMapper.selectById(reqVO.getOrderId());
        if (order == null || Boolean.TRUE.equals(order.getDeleted())) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }

        if (Objects.equals(order.getStatus(), LIVE_ORDER_STATUS_CHECKED_OUT)) {
            throw exception(LIVE_ORDER_ALREADY_CHECKED_OUT);
        }
        if (!Objects.equals(order.getStatus(), LIVE_ORDER_STATUS_STAYING)) {
            throw exception(LIVE_ORDER_STATUS_INVALID_FOR_CONTINUE_STAY);
        }

        if (order.getRoomId() == null) {
            throw exception(LIVE_ORDER_ROOM_ID_EMPTY);
        }

        if (!Objects.equals(order.getRoomId(), reqVO.getRoomId())) {
            throw exception(LIVE_ORDER_ROOM_NOT_MATCH);
        }

        if (reqVO.getStoreId() != null && !Objects.equals(order.getStoreId(), reqVO.getStoreId())) {
            throw exception(LIVE_ORDER_STORE_NOT_MATCH);
        }

        return order;
    }

    /**
     * 校验续住请求，并查询当前门店下的入住单
     */
    private LiveOrderDO validateAndGetOrderExt(LiveOrderContinueStayReqVO reqVO) {
        if (reqVO == null) {
            throw exception(LIVE_ORDER_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        Long orderId = reqVO.getOrderId();
        Long roomId = reqVO.getRoomId();

        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }
        if (orderId == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (roomId == null) {
            throw exception(LIVE_ORDER_ROOM_ID_REQUIRED);
        }
        if (reqVO.getExtendStayTime() == null) {
            throw exception(LIVE_ORDER_CONTINUE_STAY_TIME_REQUIRED);
        }

        LiveOrderDO order = liveOrderMapper.selectOne(new LambdaQueryWrapperX<LiveOrderDO>()
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));

        if (order == null) {
            log.warn("[validateAndGetOrder] 入住单不存在或不属于当前门店，storeId={}, orderId={}, roomId={}",
                    storeId, orderId, roomId);
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }

        // 如果你的入住中状态是 1，这里建议也校验
        if (!Objects.equals(order.getStatus(), 1)) {
            log.warn("[validateAndGetOrder] 当前入住单不是入住中状态，storeId={}, orderId={}, roomId={}, status={}",
                    storeId, orderId, roomId, order.getStatus());
            throw exception(LIVE_ORDER_STATUS_NOT_ALLOW_CONTINUE_STAY);
        }

        return order;
    }

    /**
     * 校验续住时间
     */
    private void validateExtendStayTime(LiveOrderDO order, LocalDateTime extendStayTime) {
        if (extendStayTime == null) {
            throw exception(LIVE_ORDER_CONTINUE_STAY_TIME_REQUIRED);
        }

        if (order.getLiveOutAt() == null) {
            throw exception(LIVE_ORDER_LIVE_OUT_TIME_EMPTY);
        }

        // 新退房时间必须大于原退房时间
        if (!extendStayTime.isAfter(order.getLiveOutAt())) {
            log.warn("[validateExtendStayTime] 续住时间必须大于原退房时间，orderId={}, oldLiveOutAt={}, extendStayTime={}",
                    order.getId(), order.getLiveOutAt(), extendStayTime);
            throw exception(LIVE_ORDER_CONTINUE_STAY_TIME_INVALID);
        }

        // 建议：新退房时间也要大于当前时间
        if (!extendStayTime.isAfter(LocalDateTime.now())) {
            log.warn("[validateExtendStayTime] 续住后的退房时间不能小于当前时间，orderId={}, extendStayTime={}",
                    order.getId(), extendStayTime);
            throw exception(LIVE_ORDER_CONTINUE_STAY_TIME_INVALID);
        }
    }

    /**
     * 校验续房工单上下文
     * 使用 MPJLambdaWrapper 联表查询
     */
    private LiveOrderContinueStayContextRespVO validateWorkOrderContext(LiveOrderContinueStayReqVO reqVO) {
        LiveOrderContinueStayContextRespVO context = roomExtensionMapper
                .selectContinueStayWorkOrderContext(reqVO.getWorkOrderId());

        if (context == null) {
            throw exception(ROOM_EXTENSION_NOT_EXISTS);
        }

        if (!Objects.equals(context.getWorkOrderOrderId(), reqVO.getOrderId())
                || !Objects.equals(context.getWorkOrderRoomId(), reqVO.getRoomId())) {
            throw exception(ROOM_EXTENSION_RELATION_INVALID);
        }

        // 已拒绝、已取消的工单，不允许再拿来做续住成功处理
        if (Objects.equals(context.getWorkOrderStatus(), ROOM_EXTENSION_STATUS_REJECTED)
                || Objects.equals(context.getWorkOrderStatus(), ROOM_EXTENSION_STATUS_CANCELLED)) {
            throw exception(ROOM_EXTENSION_RELATION_INVALID);
        }

        return context;
    }

    // /**
    // * 校验聊天上下文
    // * 使用 MPJLambdaWrapper 联表查询
    // */
    // private LiveOrderContinueStayContextRespVO
    // validateChatContext(LiveOrderContinueStayReqVO reqVO) {
    // LiveOrderContinueStayContextRespVO context =
    // chatRecordMapper.selectContinueStayChatContext(reqVO.getChatId());
    //
    // if (context == null) {
    // throw exception(CHAT_RECORD_NOT_EXISTS);
    // }
    //
    // // 聊天记录必须属于当前订单
    // if (!Objects.equals(context.getChatOrderId(), reqVO.getOrderId())) {
    // throw exception(CHAT_RECORD_RELATION_INVALID);
    // }
    //
    // // 如果这次传了 workOrderId，那么聊天记录也必须挂在该工单下
    // if (reqVO.getWorkOrderId() != null
    // && !Objects.equals(context.getChatRequestId(), reqVO.getWorkOrderId())) {
    // throw exception(CHAT_RECORD_RELATION_INVALID);
    // }
    //
    // return context;
    // }

    /**
     * 构建续住完成后的前台回复聊天记录
     */
    private ChatRecordDO buildContinueStayFinishChatRecord(LiveOrderContinueStayContextRespVO context,
            LiveOrderContinueStayReqVO reqVO,
            String operator,
            LocalDateTime now) {
        ChatRecordDO record = new ChatRecordDO();

        // 核心：必须写入当前门店
        record.setStoreId(reqVO.getStoreId());

        record.setOrderId(reqVO.getOrderId());
        record.setRequestId(context.getChatRequestId());
        record.setPhone(context.getPhone());

        // 0 = 前台，1 = 客户。按你当前字典调整
        record.setType(CHAT_TYPE_FRONT_DESK);
        record.setStatus(CHAT_STATUS_UNREAD);
        // 续住处理结果属于工单消息，不进入“送物”聊天角标。
        record.setMessageType(CHAT_MESSAGE_TYPE_WORK_ORDER);

        record.setText(buildContinueStayFinishText(reqVO.getExtendStayTime()));

        record.setCreator(operator);
        record.setCreateTime(now);
        record.setUpdater(operator);
        record.setUpdateTime(now);
        record.setDeleted(false);

        return record;
    }

    /**
     * 插入续住完成后的住客侧消息，供小程序顶部铃铛和消息中心展示。
     */
    private void insertContinueStayFinishMessage(LiveOrderContinueStayContextRespVO context,
            LiveOrderContinueStayReqVO reqVO,
            String content) {
        MessageDO message = MessageDO.builder()
                .requestId(reqVO.getWorkOrderId())
                .storeId(reqVO.getStoreId())
                .orderId(reqVO.getOrderId())
                .phone(context.getPhone())
                .type(1)
                .status(CHAT_STATUS_UNREAD)
                .targetRole("guest")
                .title("续住申请已同意")
                .content(StrUtil.blankToDefault(content, "您好，您的续住申请已处理完成。"))
                .build();

        if (messageMapper.insert(message) <= 0) {
            throw exception(CHAT_RECORD_CREATE_FAILED);
        }
    }

    /**
     * 构建续住完成后的前台回复文案
     *
     * @param extendStayTime 新的退房时间
     * @return 前台回复消息
     */
    private String buildContinueStayFinishText(LocalDateTime extendStayTime) {
        if (extendStayTime == null) {
            return "您好，您的续住申请已处理完成。";
        }
        return "您好，您的续住申请已处理完成，新的退房时间为：" + formatDateTime(extendStayTime);
    }

    /**
     * 构造操作日志描述
     */
    private String buildOperateLogDesc(LocalDateTime oldLiveOutAt, LocalDateTime newLiveOutAt, String remark) {
        StringBuilder sb = new StringBuilder();
        sb.append("续住成功，续住时间：")
                .append(formatDateTime(LocalDateTime.now()))
                .append("，原退房时间：")
                .append(oldLiveOutAt == null ? "--" : formatDateTime(oldLiveOutAt))
                .append("，新退房时间：")
                .append(formatDateTime(newLiveOutAt));
        if (StringUtils.hasText(remark)) {
            sb.append("，备注：").append(remark.trim());
        }
        return sb.toString();
    }

    private String formatDateTime(LocalDateTime time) {
        return time == null ? "--" : time.format(DATE_TIME_FORMATTER);
    }

    /**
     * 校验入住单是否允许新增入住人
     *
     * 注意：
     * 1. 必须使用 orderId + storeId 查询
     * 2. 防止当前门店操作到其它门店的入住单
     */
    private LiveOrderDO validateLiveOrderCanAddGuest(Long orderId, Long storeId) {
        if (orderId == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        // 当前方法在 addGuest 的事务内调用，使用 FOR UPDATE 串行化同一入住单的客人变更。
        LiveOrderDO liveOrder = liveOrderMapper.selectByIdAndStoreIdForUpdate(orderId, storeId);
        if (liveOrder != null) {
            return liveOrder;
        }

        // FOR UPDATE 查询本身只返回入住中订单；再普通查询一次，用于区分“不存在”和“状态不允许”。
        LiveOrderDO existingOrder = liveOrderMapper.selectByIdAndStoreId(orderId, storeId);
        if (existingOrder == null) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }
        throw exception(LIVE_ORDER_STATUS_NOT_LIVING);
    }

    /**
     * 校验入住人重复
     *
     * 规则：
     * 1. 同一个门店
     * 2. 同一个入住单
     * 3. 手机号不能重复
     * 4. 身份证不为空时，身份证不能重复
     */
    private void validateGuestDuplicate(Long orderId, Long storeId, String phone, String idNumber) {
        if (orderId == null) {
            throw exception(LIVE_ORDER_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(LIVE_ORDER_STORE_ID_REQUIRED);
        }

        // 1. 校验手机号重复
        if (StrUtil.isNotBlank(phone)) {
            GuestsDO phoneExists = guestsMapper.selectByOrderIdAndStoreIdAndPhone(orderId, storeId, phone);
            if (phoneExists != null) {
                throw exception(LIVE_ORDER_GUEST_PHONE_DUPLICATE);
            }
        }

        // 2. 校验身份证重复
        if (StrUtil.isNotBlank(idNumber)) {
            GuestsDO idNumberExists = guestsMapper.selectByOrderIdAndStoreIdAndIdNumber(orderId, storeId, idNumber);
            if (idNumberExists != null) {
                throw exception(LIVE_ORDER_GUEST_ID_NUMBER_DUPLICATE);
            }
        }
    }

    /**
     * 校验原入住单是否允许换房
     */
    private LiveOrderDO validateOldOrderForChangeRoom(Long oldOrderId) {
        LiveOrderDO oldOrder = liveOrderMapper.selectById(oldOrderId);
        if (oldOrder == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_NOT_EXISTS);
        }

        // 必须是在住状态才允许换房
        if (oldOrder.getStatus() == null || oldOrder.getStatus() != 1L) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_STATUS_INVALID);
        }

        // 已换房的不允许重复换房
        if (oldOrder.getIsReplaced() != null && oldOrder.getIsReplaced() == 1) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_ALREADY_REPLACED);
        }

        return oldOrder;
    }

    /**
     * 校验目标房间
     */
    /**
     * 校验目标房间是否允许换入
     */
    private RoomDO validateNewRoomForChangeRoom(LiveOrderDO oldOrder, Long newRoomId) {
        if (newRoomId == null) {
            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
        }

        RoomDO newRoom = roomMapper.selectById(newRoomId);
        if (newRoom == null || Boolean.TRUE.equals(newRoom.getDeleted())) {
            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
        }

        // 1. 不能换到原房间
        if (Objects.equals(oldOrder.getRoomId(), newRoomId)) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_SAME_ROOM);
        }

        // 2. 必须同门店（如果你的业务要求同门店换房）
        if (!Objects.equals(oldOrder.getStoreId(), newRoom.getStoreId())) {
            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
        }

        // 3. 房间必须启用
        if (!Objects.equals(String.valueOf(newRoom.getStatus()), "1")) {
            throw exception(ErrorCodeConstants.ROOM_DISABLED);
        }

        // 4. 目标房间必须绑定主门锁。
        // h_room.device_id 已删除，不能再从房间表判断，必须查询当前绑定表 h_room_device_bind。
        RoomDeviceBindDO masterLock = roomDeviceBindMapper.selectMasterLockByRoomId(oldOrder.getStoreId(), newRoomId);
        if (masterLock == null || StrUtil.isBlank(masterLock.getDeviceMac())) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_CHANGE_ROOM_TARGET_LOCK_NOT_BOUND);
        }

        return newRoom;
    }

    /**
     * 更新工单
     *
     * @param workOrderId    工单ID
     * @param chatId         聊天记录ID
     * @param extendStayTime 退房时间
     * @param txt            反馈信息
     */
    private void updateWorkOrder(Long workOrderId, Long chatId, LocalDateTime extendStayTime, String txt) {
        if (workOrderId == null || workOrderId <= 0) {
            return;
        }

        RoomExtensionDO extend = roomExtensionMapper.selectById(workOrderId);
        if (extend == null) {
            return;
        }

        extend.setStatus(1);
        extend.setExtendStayTime(extendStayTime);
        extend.setUpdateBy(getOperator());
        extend.setUpdateTime(LocalDateTime.now());
        int n = roomExtensionMapper.updateById(extend);

        if (n <= 0) {
            return;
        }

        // 如果有 chatId，则把原聊天记录状态改为已处理
        if (chatId != null && chatId > 0) {
            ChatRecordDO chat = chatRecordMapper.selectById(chatId);
            if (chat != null) {
                chat.setStatus(1);
                chat.setUpdater(getOperator());
                chat.setUpdateTime(LocalDateTime.now());
                chatRecordMapper.updateById(chat);
            }
        }

        // 插入一条新的聊天反馈记录
        ChatRecordDO record = new ChatRecordDO();
        record.setText(txt);
        record.setType(0);
        record.setStatus(0);
        record.setPhone(extend.getSubmitPhone());
        record.setOrderId(extend.getOrderId());
        record.setRequestId(extend.getId());
        record.setStoreId(extend.getStoreId());
        record.setMessageType(0);
        record.setCreator(getOperator());
        record.setCreator(getOperator());
        record.setCreateTime(LocalDateTime.now());
        chatRecordMapper.insert(record);
    }

    /**
     * 当前操作人
     */
    private String getOperator() {
        String operator = SecurityFrameworkUtils.getLoginUserDisplayName();
        return (operator != null && !operator.trim().isEmpty()) ? operator : "system";
    }

    private LiveOrderDO validateOldOrderForChangeRoom(Long oldOrderId, Long storeId) {
        LiveOrderDO oldOrder = liveOrderMapper.selectByIdAndStoreIdForUpdate(oldOrderId, storeId);

        if (oldOrder == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_NOT_EXISTS);
        }

        if (!Objects.equals(oldOrder.getStatus(), 1)) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_STATUS_NOT_LIVING);
        }

        if (Objects.equals(oldOrder.getIsReplaced(), 1)) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_ALREADY_REPLACED);
        }

        if (oldOrder.getRoomId() == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_ROOM_ID_EMPTY);
        }

        return oldOrder;
    }

    private RoomDO validateNewRoomForChangeRoom(Long storeId, Long newRoomId) {
        RoomDO room = roomMapper.selectByIdAndStoreIdForUpdate(newRoomId, storeId);

        if (room == null) {
            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
        }

        return room;
    }

    @Override
    public LiveOrderQrcodeRespVO addGuestQrcode(LiveOrderQrcodeReqVO reqVO) {
        validateLiveOrderExists(reqVO.getOrderId(), reqVO.getStoreId());
        LiveOrderQrcodeRespVO respVO = new LiveOrderQrcodeRespVO();
        // 小程序码的 page 参数需要使用分包路径
        String pagePath = "subpackages/store/pages/live/scanAddGuest/scanAddGuest";
        String scene = "orderId=" + reqVO.getOrderId() + "&storeId=" + reqVO.getStoreId();

        respVO.setContent(pagePath + "?" + scene);

        // 获取环境版本，默认正式版
        String envVersion = reqVO.getEnvVersion();
        if (envVersion == null || envVersion.isEmpty()) {
            envVersion = "release";
        }

        try {
            // 获取 access_token
            String accessToken = getWxAccessToken();
            if (accessToken == null) {
                log.error("[generateQrcode] 获取accessToken失败，请检查 wx.miniapp.appid 和 wx.miniapp.secret 配置");
                return respVO;
            }

            log.info("[generateQrcode] 开始生成小程序码，orderId={}, envVersion={}", reqVO.getOrderId(), envVersion);

            // 调用微信接口生成小程序码（圆形，支持环境版本）
            String url = "https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=" + accessToken;

            JSONObject params = new JSONObject();
            params.put("scene", scene);
            params.put("page", pagePath);
            params.put("env_version", envVersion);
            params.put("width", 500);
            params.put("check_path", false);

            log.info("[generateQrcode] 请求参数: {}", params.toString());

            okhttp3.RequestBody body = okhttp3.RequestBody.create(
                    okhttp3.MediaType.parse("application/json; charset=utf-8"),
                    params.toString());

            okhttp3.Request request = new okhttp3.Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            // 创建带超时配置的OkHttpClient
            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .build();

            try (okhttp3.Response response = client.newCall(request).execute()) {
                if (response.body() != null) {
                    byte[] bytes = response.body().bytes();
                    if (bytes != null && bytes.length > 0 && bytes[0] == '{') {
                        // 返回的是JSON，说明出错了
                        String result = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                        JSONObject errorJson = JSONObject.parseObject(result);
                        log.error("[generateQrcode] 微信接口返回错误: {}, errcode={}, errmsg={}",
                                result, errorJson.getInteger("errcode"), errorJson.getString("errmsg"));
                    } else {
                        // 返回的是图片二进制数据
                        String base64 = cn.hutool.core.codec.Base64.encode(bytes);
                        respVO.setQrcodeBase64("data:image/png;base64," + base64);
                        log.info("[generateQrcode] 小程序码生成成功，orderId={}, base64长度={}",
                                reqVO.getOrderId(), base64.length());
                    }
                }
            }

        } catch (Exception e) {
            log.error("[generateQrcode] 小程序码生成失败，orderId={}", reqVO.getOrderId(), e);
        }

        return respVO;
    }

    private String getWxAccessToken() {
        String url = String.format(
                "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                wxMiniAppAppId, wxMiniAppSecret);

        try {
            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .build();

            okhttp3.Request request = new okhttp3.Request.Builder()
                    .url(url)
                    .get()
                    .build();

            try (okhttp3.Response response = client.newCall(request).execute()) {
                if (response.body() != null) {
                    String body = response.body().string();
                    JSONObject result = JSONObject.parseObject(body);
                    if (result.containsKey("access_token")) {
                        return result.getString("access_token");
                    }
                    log.error("[getWxAccessToken] 获取失败: {}", body);
                }
            }
        } catch (Exception e) {
            log.error("[getWxAccessToken] 获取accessToken异常", e);
        }

        return null;
    }

}