package com.nexloko.lkl.module.hotel.service.chatrecord;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.collection.CollUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.mq.producer.HotelChatRealtimePublisher;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatMarkReadReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatMessagePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatPendingReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatPhoneStatRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatRecordChatRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatSendReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatSessionReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatquickimage.ChatQuickImageDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.billcompany.BillCompanyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatquickimage.ChatQuickImageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.bill.BillMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.billcompany.BillCompanyMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;
import static org.springframework.util.StringUtils.hasText;

@Service
@Slf4j
public class ChatRecordServiceImpl implements ChatRecordService {

    /** 文本消息 */
    private static final int MESSAGE_TYPE_TEXT = 0;

    /** 图片消息：PC 端只允许从当前酒店已上传的快捷图片中筛选发送，不再开放普通文件发送。 */
    private static final int MESSAGE_TYPE_IMAGE = 3;

    private static final String TEXT_IMAGE_PLACEHOLDER = "[图片]";

    /** WebSocket 事件类型：新普通聊天消息。 */
    private static final String EVENT_CHAT_MESSAGE_CREATED = "CHAT_MESSAGE_CREATED";

    /** WebSocket 事件类型：新客需工单。 */
    private static final String EVENT_WORK_ORDER_CREATED = "WORK_ORDER_CREATED";

    /** WebSocket 事件类型：单条消息状态变化。 */
    private static final String EVENT_MESSAGE_STATUS_CHANGED = "MESSAGE_STATUS_CHANGED";

    /** WebSocket 事件类型：会话消息批量已读。 */
    private static final String EVENT_SESSION_MESSAGES_READ = "SESSION_MESSAGES_READ";

    @Resource
    private ChatRecordMapper chatRecordMapper;

    @Resource
    private ChatQuickImageMapper chatQuickImageMapper;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomExtensionMapper roomExtensionMapper;

    @Resource
    private HotelChatRealtimePublisher hotelChatRealtimePublisher;

    @Resource
    private GuestsMapper guestsMapper;

    @Resource
    private BillMapper billMapper;

    @Resource
    private BillCompanyMapper billCompanyMapper;

    // ========================= 基础 CRUD =========================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createChatRecord(ChatRecordSaveReqVO reqVO) {
        validateSaveReqVO(reqVO, false);
        validateStoreId(reqVO.getStoreId());

        ChatRecordDO record = BeanUtils.toBean(reqVO, ChatRecordDO.class);

        // 新增本身不需要 where store_id，但是入库数据必须带 storeId
        record.setStoreId(reqVO.getStoreId());

        chatRecordMapper.insert(record);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateChatRecord(ChatRecordSaveReqVO reqVO) {
        validateSaveReqVO(reqVO, true);
        validateStoreId(reqVO.getStoreId());

        validateChatRecordExists(reqVO.getId(), reqVO.getStoreId());

        ChatRecordDO updateObj = BeanUtils.toBean(reqVO, ChatRecordDO.class);

        int updateCount = chatRecordMapper.update(updateObj,
                new LambdaUpdateWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, reqVO.getId())
                        .eq(ChatRecordDO::getStoreId, reqVO.getStoreId()));

        if (updateCount <= 0) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChatRecord(Long id, Long storeId) {
        validateId(id);
        validateStoreId(storeId);

        validateChatRecordExists(id, storeId);

        int deleteCount = chatRecordMapper.delete(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, id)
                        .eq(ChatRecordDO::getStoreId, storeId));

        if (deleteCount <= 0) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteChatRecordListByIds(List<Long> ids, Long storeId) {
        validateIds(ids);
        validateStoreId(storeId);

        List<ChatRecordDO> existsList = chatRecordMapper.selectList(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .in(ChatRecordDO::getId, ids)
                        .eq(ChatRecordDO::getStoreId, storeId));

        if (CollUtil.isEmpty(existsList) || existsList.size() != ids.size()) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }

        int deleteCount = chatRecordMapper.delete(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .in(ChatRecordDO::getId, ids)
                        .eq(ChatRecordDO::getStoreId, storeId));

        if (deleteCount <= 0) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public ChatRecordDO getChatRecord(Long id, Long storeId) {
        validateId(id);
        validateStoreId(storeId);

        ChatRecordDO record = chatRecordMapper.selectOne(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, id)
                        .eq(ChatRecordDO::getStoreId, storeId));

        if (record == null) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }

        return record;
    }

    @Override
    public PageResult<ChatRecordDO> getChatRecordPage(ChatRecordPageReqVO reqVO) {
        validateParam(reqVO);
        validateStoreId(reqVO.getStoreId());
        validatePage(reqVO.getPageNo(), reqVO.getPageSize());

        Page<ChatRecordDO> page = new Page<>(reqVO.getPageNo(), reqVO.getPageSize());

        LambdaQueryWrapper<ChatRecordDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ChatRecordDO::getStoreId, reqVO.getStoreId());
        wrapper.eq(reqVO.getRequestId() != null, ChatRecordDO::getRequestId, reqVO.getRequestId());
        wrapper.eq(reqVO.getOrderId() != null, ChatRecordDO::getOrderId, reqVO.getOrderId());
        wrapper.eq(reqVO.getType() != null, ChatRecordDO::getType, reqVO.getType());
        wrapper.eq(reqVO.getStatus() != null, ChatRecordDO::getStatus, reqVO.getStatus());
        wrapper.eq(reqVO.getMessageType() != null, ChatRecordDO::getMessageType, reqVO.getMessageType());
        wrapper.like(hasText(reqVO.getPhone()), ChatRecordDO::getPhone, reqVO.getPhone());
        wrapper.like(hasText(reqVO.getText()), ChatRecordDO::getText, reqVO.getText());
        wrapper.orderByDesc(ChatRecordDO::getCreateTime);

        Page<ChatRecordDO> result = chatRecordMapper.selectPage(page, wrapper);
        return new PageResult<>(result.getRecords(), result.getTotal());
    }

    // ========================= 聊天业务接口 =========================

    @Override
    public Integer getUnreadCount(Long storeId) {
        validateStoreId(storeId);

        // 未读角标必须与待处理面板使用同一套业务校验，避免“角标有数量、面板却为空”。
        ChatPendingReqVO reqVO = new ChatPendingReqVO();
        reqVO.setStoreId(storeId);
        reqVO.setStatus(0);
        reqVO.setType(1);
        return getPendingRequests(reqVO).size();
    }

    /**
     * 获取待处理消息列表
     *
     * 对应旧 SQL：
     *
     * SELECT
     * m.id,
     * m.request_id as requestId,
     * m.hotelId,
     * m.hotelId as storeId,
     * m.order_id as orderId,
     * m.type,
     * m.text,
     * m.createBy,
     * m.createTime,
     * m.phone,
     * m.updateBy,
     * m.updateTime,
     * m.contentArr1,
     * m.status,
     * m.message_type as messageType,
     * m.arguments,
     * o.room_id as roomId,
     * o.code as orderCode,
     * e.type as applyType,
     * e.extendStayTime,
     * e.id as workOrderId,
     * r.nickNum
     * FROM h_chat_record m
     * LEFT JOIN h_live_order o ON m.order_id = o.id AND o.del_flag = 0
     * LEFT JOIN h_room r ON o.room_id = r.id AND r.del_flag = 0
     * LEFT JOIN h_room_extension e ON m.request_id = e.id
     * WHERE ...
     * ORDER BY m.createTime DESC
     */
    @Override
    public List<ChatRecordChatRespVO> getPendingRequests(ChatPendingReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null || reqVO.getStoreId() <= 0) {
            return Collections.emptyList();
        }

        MPJLambdaWrapper<ChatRecordDO> wrapper = new MPJLambdaWrapper<ChatRecordDO>()
                /*
                 * =========================
                 * 1. 查询 h_chat_record 主表字段
                 * =========================
                 */
                .selectAs(ChatRecordDO::getId, ChatRecordChatRespVO::getId)
                .selectAs(ChatRecordDO::getRequestId, ChatRecordChatRespVO::getRequestId)

                /*
                 * 旧字段 hotelId 原样返回
                 */
                .selectAs(ChatRecordDO::getStoreId, ChatRecordChatRespVO::getStoreId)

                /*
                 * 兼容前端 storeId 字段
                 *
                 * 旧 SQL：
                 * m.hotelId as storeId
                 */
                .selectAs(ChatRecordDO::getStoreId, ChatRecordChatRespVO::getStoreId)

                .selectAs(ChatRecordDO::getOrderId, ChatRecordChatRespVO::getOrderId)
                .selectAs(ChatRecordDO::getType, ChatRecordChatRespVO::getType)
                .selectAs(ChatRecordDO::getText, ChatRecordChatRespVO::getText)
                .selectAs(ChatRecordDO::getCreator, ChatRecordChatRespVO::getCreator)
                .selectAs(ChatRecordDO::getCreateTime, ChatRecordChatRespVO::getCreateTime)
                .selectAs(ChatRecordDO::getPhone, ChatRecordChatRespVO::getPhone)
                .selectAs(ChatRecordDO::getUpdater, ChatRecordChatRespVO::getUpdater)
                .selectAs(ChatRecordDO::getUpdateTime, ChatRecordChatRespVO::getUpdateTime)
                .selectAs(ChatRecordDO::getContentArr1, ChatRecordChatRespVO::getContentArr1)
                .selectAs(ChatRecordDO::getStatus, ChatRecordChatRespVO::getStatus)
                .selectAs(ChatRecordDO::getMessageType, ChatRecordChatRespVO::getMessageType)
                .selectAs(ChatRecordDO::getArguments, ChatRecordChatRespVO::getArguments)

                /*
                 * =========================
                 * 2. 查询 h_live_order 订单表字段
                 * =========================
                 *
                 * 旧 SQL：
                 * o.room_id as roomId
                 * o.code as orderCode
                 */
                .selectAs(LiveOrderDO::getRoomId, ChatRecordChatRespVO::getRoomId)
                .selectAs(LiveOrderDO::getCode, ChatRecordChatRespVO::getOrderCode)

                /*
                 * =========================
                 * 3. 查询 h_room_extension 工单 / 续房表字段
                 * =========================
                 *
                 * 旧 SQL：
                 * e.type as applyType
                 * e.extendStayTime
                 * e.id as workOrderId
                 */
                .selectAs(RoomExtensionDO::getType, ChatRecordChatRespVO::getApplyType)
                .selectAs(RoomExtensionDO::getExtendStayTime, ChatRecordChatRespVO::getExtendStayTime)
                .selectAs(RoomExtensionDO::getId, ChatRecordChatRespVO::getWorkOrderId)

                /*
                 * =========================
                 * 4. 查询 h_room 房间表字段
                 * =========================
                 *
                 * 旧 SQL：
                 * r.nickNum
                 */
                .selectAs(RoomDO::getNickNum, ChatRecordChatRespVO::getNickNum)

                /*
                 * =========================
                 * 5. 查询 h_bill 发票表字段（仅 applyType=5 时有值）
                 * =========================
                 */
                .selectAs(BillDO::getCompanyId, ChatRecordChatRespVO::getCompanyId)

                /*
                 * =========================
                 * 6. 查询 h_bill_company 发票抬头表字段（仅 applyType=5 时有值）
                 * =========================
                 */
                .selectAs(BillCompanyDO::getName, ChatRecordChatRespVO::getCompanyName)
                .selectAs(BillCompanyDO::getTaxNumber, ChatRecordChatRespVO::getTaxNumber)
                .selectAs(BillCompanyDO::getAddress, ChatRecordChatRespVO::getCompanyAddress)
                .selectAs(BillCompanyDO::getCompanyPhone, ChatRecordChatRespVO::getCompanyPhone)
                .selectAs(BillCompanyDO::getBankName, ChatRecordChatRespVO::getBankName)
                .selectAs(BillCompanyDO::getBankCardNumber, ChatRecordChatRespVO::getBankCardNumber)

                /*
                 * =========================
                 * 7. LEFT JOIN h_live_order
                 * =========================
                 *
                 * 旧 SQL：
                 * LEFT JOIN h_live_order o
                 * ON m.order_id = o.id
                 * AND o.del_flag = 0
                 */
                .leftJoin(
                        LiveOrderDO.class,
                        on -> on
                                .eq(LiveOrderDO::getId, ChatRecordDO::getOrderId)
                                .eq(LiveOrderDO::getDeleted, 0))

                /*
                 * =========================
                 * 8. LEFT JOIN h_room
                 * =========================
                 *
                 * 旧 SQL：
                 * LEFT JOIN h_room r
                 * ON o.room_id = r.id
                 * AND r.del_flag = 0
                 */
                .leftJoin(
                        RoomDO.class,
                        on -> on
                                .eq(RoomDO::getId, LiveOrderDO::getRoomId)
                                .eq(RoomDO::getDeleted, 0))

                /*
                 * =========================
                 * 9. LEFT JOIN h_room_extension
                 * =========================
                 *
                 * 旧 SQL：
                 * LEFT JOIN h_room_extension e
                 * ON m.request_id = e.id
                 */
                .leftJoin(
                        RoomExtensionDO.class,
                        RoomExtensionDO::getId,
                        ChatRecordDO::getRequestId)

                /*
                 * =========================
                 * 10. LEFT JOIN h_bill（发票表，通过 room_extension.billId 关联）
                 * =========================
                 */
                .leftJoin(
                        BillDO.class,
                        on -> on
                                .eq(BillDO::getId, RoomExtensionDO::getBillId)
                                .eq(BillDO::getDeleted, false))

                /*
                 * =========================
                 * 11. LEFT JOIN h_bill_company（发票抬头表，通过 bill.companyId 关联）
                 * =========================
                 */
                .leftJoin(
                        BillCompanyDO.class,
                        BillCompanyDO::getId,
                        BillDO::getCompanyId)

                /*
                 * =========================
                 * 12. WHERE 查询条件
                 * =========================
                 */

                /*
                 * 消息状态
                 *
                 * 旧 SQL：
                 * AND m.status = #{status}
                 */
                .eq(reqVO.getStatus() != null,
                        ChatRecordDO::getStatus,
                        reqVO.getStatus())

                /*
                 * 门店 ID
                 *
                 * 旧 SQL：
                 * AND m.hotelId = #{storeId}
                 */
                .eq(reqVO.getStoreId() != null,
                        ChatRecordDO::getStoreId,
                        reqVO.getStoreId())

                /*
                 * 手机号模糊查询
                 *
                 * 旧 SQL：
                 * AND m.phone LIKE CONCAT('%', #{phone}, '%')
                 */
                .like(hasText(reqVO.getPhone()),
                        ChatRecordDO::getPhone,
                        reqVO.getPhone())

                /*
                 * 订单号模糊查询
                 *
                 * 旧 SQL：
                 * AND o.code LIKE CONCAT('%', #{orderCode}, '%')
                 */
                .like(hasText(reqVO.getOrderCode()),
                        LiveOrderDO::getCode,
                        reqVO.getOrderCode())

                /*
                 * 订单 ID 精确查询
                 *
                 * 旧 SQL：
                 * AND m.order_id = #{orderId}
                 */
                .eq(reqVO.getOrderId() != null,
                        ChatRecordDO::getOrderId,
                        reqVO.getOrderId())

                /*
                 * 房间号模糊查询
                 *
                 * 旧 SQL：
                 * AND r.nickNum LIKE CONCAT('%', #{nickNum}, '%')
                 */
                .like(hasText(reqVO.getNickNum()),
                        RoomDO::getNickNum,
                        reqVO.getNickNum())

                /*
                 * 发送方类型
                 *
                 * 旧 SQL：
                 * AND m.type = #{type}
                 */
                .eq(reqVO.getType() != null,
                        ChatRecordDO::getType,
                        reqVO.getType())

                /*
                 * 消息类型
                 *
                 * 旧 SQL：
                 * AND m.message_type = #{messageType}
                 */
                .eq(reqVO.getMessageType() != null,
                        ChatRecordDO::getMessageType,
                        reqVO.getMessageType())

                /*
                 * 开始时间
                 *
                 * 旧 SQL：
                 * AND m.createTime >= #{beginTime}
                 */
                .ge(reqVO.getBeginTime() != null,
                        ChatRecordDO::getCreateTime,
                        reqVO.getBeginTime())

                /*
                 * 结束时间
                 *
                 * 旧 SQL：
                 * AND m.createTime <= #{endTime}
                 */
                .le(reqVO.getEndTime() != null,
                        ChatRecordDO::getCreateTime,
                        reqVO.getEndTime())

                /*
                 * 排序
                 *
                 * 旧 SQL：
                 * ORDER BY m.createtime DESC
                 *
                 * 建议统一使用实体字段 createTime。
                 */
                .orderByDesc(ChatRecordDO::getCreateTime);

        List<ChatRecordChatRespVO> joinedList = chatRecordMapper.selectJoinList(ChatRecordChatRespVO.class, wrapper);
        return filterActuallyPending(joinedList, reqVO.getStoreId());
    }

    /**
     * 对联表结果做业务级最终校验。
     *
     * h_chat_record.status=0 只能说明消息表仍是未读，不能说明对应工单仍待处理。
     * 历史数据或异常中断可能出现“工单已通过/拒绝，但消息仍未读”的不一致数据。
     * 因此：
     * 1. 所有待处理消息必须仍能找到当前门店的有效入住单；
     * 2. 有 requestId 的工单消息，h_room_extension 必须存在且 status=0；
     * 3. 工单缺失、已删除、跨门店、已处理的数据一律不返回给前端。
     */
    private List<ChatRecordChatRespVO> filterActuallyPending(List<ChatRecordChatRespVO> joinedList,
            Long storeId) {
        if (CollUtil.isEmpty(joinedList) || storeId == null) {
            return Collections.emptyList();
        }

        Set<Long> orderIds = joinedList.stream()
                .map(ChatRecordChatRespVO::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, LiveOrderDO> validOrderMap = orderIds.isEmpty()
                ? Collections.emptyMap()
                : liveOrderMapper.selectList(new LambdaQueryWrapper<LiveOrderDO>()
                        .select(LiveOrderDO::getId, LiveOrderDO::getStatus, LiveOrderDO::getIsReplaced)
                        .in(LiveOrderDO::getId, orderIds)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getDeleted, false))
                        .stream()
                        .collect(Collectors.toMap(LiveOrderDO::getId, Function.identity(), (left, right) -> left));

        Set<Long> requestIds = joinedList.stream()
                .map(ChatRecordChatRespVO::getRequestId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, RoomExtensionDO> workOrderMap = requestIds.isEmpty()
                ? Collections.emptyMap()
                : roomExtensionMapper.selectList(new LambdaQueryWrapper<RoomExtensionDO>()
                        .select(RoomExtensionDO::getId,
                                RoomExtensionDO::getStatus,
                                RoomExtensionDO::getType,
                                RoomExtensionDO::getOrderId)
                        .in(RoomExtensionDO::getId, requestIds)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getDeleted, false))
                        .stream()
                        .collect(Collectors.toMap(RoomExtensionDO::getId, Function.identity(), (left, right) -> left));

        return joinedList.stream()
                .filter(item -> isActuallyPending(item, validOrderMap, workOrderMap))
                .collect(Collectors.toList());
    }

    /**
     * 判断一条消息是否仍能进入实际业务处理页。
     *
     * 发票（type=5）允许关联已经退房的入住单；其它客需、普通聊天必须仍是入住中，
     * 且原订单不能已经被换房替代。这样能拦截“弹框还在、点击后页面无数据”的历史残留。
     */
    private boolean isActuallyPending(ChatRecordChatRespVO item,
            Map<Long, LiveOrderDO> validOrderMap,
            Map<Long, RoomExtensionDO> workOrderMap) {
        if (item == null || item.getOrderId() == null) {
            return false;
        }

        LiveOrderDO liveOrder = validOrderMap.get(item.getOrderId());
        if (liveOrder == null) {
            return false;
        }

        if (item.getRequestId() == null) {
            return Objects.equals(liveOrder.getStatus(), 1)
                    && !Objects.equals(liveOrder.getIsReplaced(), 1);
        }

        RoomExtensionDO workOrder = workOrderMap.get(item.getRequestId());
        if (workOrder == null || !Objects.equals(workOrder.getStatus(), 0)) {
            return false;
        }
        if (workOrder.getOrderId() != null
                && !Objects.equals(workOrder.getOrderId(), item.getOrderId())) {
            return false;
        }

        // 开发票可以在离店后继续处理；其它类型必须仍绑定有效入住中的原订单。
        if (Objects.equals(workOrder.getType(), 5)) {
            return true;
        }
        return Objects.equals(liveOrder.getStatus(), 1)
                && !Objects.equals(liveOrder.getIsReplaced(), 1);
    }

    /**
     * 单条消息标记为已读
     *
     * MyBatis-Plus 更新逻辑：
     *
     * UPDATE h_chat_record
     * SET status = 1,
     * updateBy = 当前登录人,
     * updateTime = 当前时间
     * WHERE id = ?
     * AND hotelId = ?
     *
     * 注意：
     * 你之前 XML 里写的是：
     * m.hotelId,
     * m.hotelId as storeId
     *
     * 所以这里默认数据库字段还是 hotelId。
     * 如果你数据库已经改成 store_id，那下面实体映射也要跟着改。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markMessageAsRead(Long id, Long storeId) {
        if (id == null) {
            throw exception(HOTEL_CHAT_RECORD_196);
        }
        if (storeId == null) {
            throw exception(HOTEL_CHAT_RECORD_197);
        }

        // 先查询业务路由字段。状态事件需要 orderId + phone，其他在线管理端才能精确刷新对应房间。
        ChatRecordDO record = chatRecordMapper.selectOne(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, id)
                        .eq(ChatRecordDO::getStoreId, storeId)
                        .last("LIMIT 1"));
        if (record == null) {
            throw exception(HOTEL_CHAT_RECORD_198);
        }

        // 已读消息按幂等成功处理。重复完结、网络重试、多个管理端同时处理时不再抛 500。
        // 重要：即使数据库已经是已读，也必须继续推送 MESSAGE_STATUS_CHANGED。
        // 场景：B 端小程序 / 其它管理端已经先把 h_chat_record.status 改成 1，
        // PC 悬浮待处理面板仍可能保留本地 pendingList 缓存；如果这里直接 return，
        // PC 收不到状态变更事件，就会出现“B端已同意，PC弹框还在”的问题。
        if (Objects.equals(record.getStatus(), 1)) {
            pushStatusChangedAfterCommit(
                    EVENT_MESSAGE_STATUS_CHANGED,
                    id,
                    storeId,
                    record.getOrderId(),
                    record.getPhone(),
                    1,
                    0,
                    "message-idempotent");
            log.info("【聊天记录】消息已经是已读状态，本次按幂等成功返回并补发状态事件，id={}, storeId={}", id, storeId);
            return;
        }

        String currentUser = SecurityFrameworkUtils.getLoginUserDisplayName();
        Date now = new Date();

        LambdaUpdateWrapper<ChatRecordDO> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper
                .eq(ChatRecordDO::getId, id)
                .eq(ChatRecordDO::getStoreId, storeId)
                .ne(ChatRecordDO::getStatus, 1)
                .set(ChatRecordDO::getStatus, 1)
                .set(ChatRecordDO::getUpdater, currentUser)
                .set(ChatRecordDO::getUpdateTime, now);

        int updateCount = chatRecordMapper.update(null, updateWrapper);
        if (updateCount <= 0) {
            // 并发请求可能已经先一步改成已读，再查一次确认后按幂等成功返回。
            ChatRecordDO latest = chatRecordMapper.selectOne(
                    new LambdaQueryWrapper<ChatRecordDO>()
                            .eq(ChatRecordDO::getId, id)
                            .eq(ChatRecordDO::getStoreId, storeId)
                            .last("LIMIT 1"));
            if (latest != null && Objects.equals(latest.getStatus(), 1)) {
                pushStatusChangedAfterCommit(
                        EVENT_MESSAGE_STATUS_CHANGED,
                        id,
                        storeId,
                        latest.getOrderId(),
                        latest.getPhone(),
                        1,
                        0,
                        "message-concurrent-idempotent");
                log.info("【聊天记录】并发处理后消息已读，本次按幂等成功返回并补发状态事件，id={}, storeId={}",
                        id, storeId);
                return;
            }
            throw exception(HOTEL_CHAT_RECORD_199);
        }

        pushStatusChangedAfterCommit(
                EVENT_MESSAGE_STATUS_CHANGED,
                id,
                storeId,
                record.getOrderId(),
                record.getPhone(),
                1,
                updateCount,
                "message");
    }

    @Override
    public List<ChatPhoneStatRespVO> statChatByPhoneWithUnread(ChatSessionReqVO reqVO) {
        validateParam(reqVO);

        Long storeId = resolveStoreIdOrThrow(reqVO.getStoreId());

        ChatSessionReqVO query = new ChatSessionReqVO();
        query.setStoreId(storeId);
        query.setOrderId(reqVO.getOrderId());
        query.setRoomId(reqVO.getRoomId());
        query.setPhone(reqVO.getPhone());
        query.setKeyword(reqVO.getKeyword());

        /*
         * 注意：
         * 这里是自定义 Mapper SQL：chatRecordMapper.selectPhoneStatWithUnread(query)
         * 对应 XML / 注解 SQL 里面必须加：
         *
         * WHERE cr.store_id = #{storeId}
         *
         * 如果关联 h_live_order，也必须加：
         * AND lo.store_id = #{storeId}
         */
        return chatRecordMapper.selectPhoneStatWithUnread(query);
    }

    @Override
    public void saveGuestMessage(ChatRecordDO record) {
        log.info("【聊天记录】保存客人消息，record={}", record);

        if (record == null) {
            log.warn("【聊天记录】保存客人消息失败，record为空");
            return;
        }

        chatRecordMapper.insert(record);

        log.info("【聊天记录】保存客人消息成功，chatId={}, storeId={}, orderId={}, phone={}",
                record.getId(), record.getStoreId(), record.getOrderId(), record.getPhone());
    }

    @Override
    public ChatRecordDO getGuestMessageExt(Long id, Long storeId) {
        log.info("【聊天记录】根据id和storeId查询客人消息，id={}, storeId={}", id, storeId);

        if (id == null || id <= 0) {
            log.warn("【聊天记录】聊天记录ID为空，id={}, storeId={}", id, storeId);
            return null;
        }

        if (storeId == null || storeId <= 0) {
            log.warn("【聊天记录】门店ID为空，id={}, storeId={}", id, storeId);
            return null;
        }

        ChatRecordDO chatRecord = chatRecordMapper.selectOne(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, id)
                        .eq(ChatRecordDO::getStoreId, storeId)
                        .eq(ChatRecordDO::getType, 1));

        if (chatRecord == null) {
            log.warn("【聊天记录】未查询到客人消息，id={}, storeId={}", id, storeId);
            return null;
        }

        log.info("【聊天记录】查询客人消息成功，id={}, storeId={}, orderId={}, phone={}",
                chatRecord.getId(), chatRecord.getStoreId(), chatRecord.getOrderId(), chatRecord.getPhone());

        return chatRecord;
    }

    @Override
    public List<ChatPhoneStatRespVO> getSessions(ChatSessionReqVO reqVO) {
        return statChatByPhoneWithUnread(reqVO);
    }

    @Override
    public PageResult<ChatRecordChatRespVO> getChatMessagesPage(ChatMessagePageReqVO reqVO) {
        validateParam(reqVO);

        Long storeId = resolveStoreIdOrThrow(reqVO.resolveStoreId());

        Integer pageNo = reqVO.getPageNo();
        Integer pageSize = reqVO.getPageSize();
        validatePage(pageNo, pageSize);

        Page<ChatRecordDO> page = new Page<>(pageNo, pageSize);

        Long orderId = reqVO.getOrderId();
        if (orderId == null && hasText(reqVO.getPhone())) {
            // 前端传 roomId 时，先通过 storeId + phone + roomId 精确定位当前入住订单，避免同手机号多房间串消息。
            if (reqVO.getRoomId() != null) {
                orderId = resolveCurrentLiveOrderByStoreIdAndPhone(storeId, reqVO.getPhone(), reqVO.getRoomId())
                        .getId();
            }
        }

        LambdaQueryWrapper<ChatRecordDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ChatRecordDO::getStoreId, storeId);
        wrapper.eq(hasText(reqVO.getPhone()), ChatRecordDO::getPhone, reqVO.getPhone());
        wrapper.eq(orderId != null, ChatRecordDO::getOrderId, orderId);
        wrapper.eq(reqVO.getRequestId() != null, ChatRecordDO::getRequestId, reqVO.getRequestId());
        wrapper.orderByDesc(ChatRecordDO::getCreateTime);

        Page<ChatRecordDO> result = chatRecordMapper.selectPage(page, wrapper);

        List<ChatRecordChatRespVO> records = buildChatRespList(result.getRecords(), storeId);

        return new PageResult<>(records, result.getTotal());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer markMessagesAsRead(ChatMarkReadReqVO reqVO) {
        validateParam(reqVO);

        Long storeId = resolveStoreIdOrThrow(reqVO.getStoreId());

        if (!hasText(reqVO.getPhone()) && reqVO.getOrderId() == null) {
            throw exception(CHAT_RECORD_PHONE_OR_ORDER_REQUIRED);
        }

        Long orderId = reqVO.getOrderId();
        if (orderId == null && hasText(reqVO.getPhone())) {
            // 标记已读也必须精确到订单。否则同一个手机号住两个房间时，会把另一个房间的未读一起清掉。
            LiveOrderDO liveOrder = resolveCurrentLiveOrderByStoreIdAndPhone(storeId, reqVO.getPhone(),
                    reqVO.getRoomId());
            orderId = liveOrder.getId();
        }

        LambdaUpdateWrapper<ChatRecordDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ChatRecordDO::getStoreId, storeId)
                .eq(ChatRecordDO::getType, 1)
                .eq(ChatRecordDO::getStatus, 0)
                .isNull(ChatRecordDO::getRequestId)
                .eq(orderId != null, ChatRecordDO::getOrderId, orderId)
                .eq(hasText(reqVO.getPhone()), ChatRecordDO::getPhone, reqVO.getPhone())
                .set(ChatRecordDO::getStatus, 1);

        int updateCount = chatRecordMapper.update(null, wrapper);
        if (updateCount > 0) {
            pushStatusChangedAfterCommit(
                    EVENT_SESSION_MESSAGES_READ,
                    null,
                    storeId,
                    orderId,
                    reqVO.getPhone(),
                    1,
                    updateCount,
                    "session");
        }
        return updateCount;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long sendStaffMessage(ChatSendReqVO reqVO) {
        validateSendReqVO(reqVO);

        Long storeId = resolveStoreIdOrThrow(reqVO.getStoreId());

        LiveOrderDO liveOrder = resolveLiveOrderOrThrow(storeId, reqVO);

        Long orderId = liveOrder.getId();
        Long roomId = liveOrder.getRoomId();

        if (reqVO.getRoomId() != null && roomId != null && !reqVO.getRoomId().equals(roomId)) {
            throw exception(CHAT_ROOM_NOT_MATCH);
        }

        int messageType = resolveMessageType(reqVO.getMessageType());

        ChatQuickImageDO quickImage = null;
        String arguments = reqVO.getArguments();
        String text = reqVO.getText();
        if (messageType == MESSAGE_TYPE_IMAGE) {
            quickImage = resolveQuickImageForSend(storeId, reqVO.getQuickImageId());
            arguments = buildQuickImageArguments(quickImage);
            text = hasText(text) ? text : TEXT_IMAGE_PLACEHOLDER + " " + quickImage.getName();
        }

        ChatRecordDO record = new ChatRecordDO();
        record.setStoreId(storeId);
        record.setOrderId(orderId);
        record.setRequestId(reqVO.getRequestId());
        record.setPhone(reqVO.getPhone());
        record.setType(reqVO.getType() != null ? reqVO.getType() : 0);
        record.setMessageType(messageType);
        record.setText(normalizeMessageText(text, messageType));
        record.setStatus(0);
        record.setArguments(arguments);
        record.setCreateTime(LocalDateTime.now());
        record.setContentArr1(reqVO.getContentArr1());

        chatRecordMapper.insert(record);

        ChatRecordChatRespVO vo = buildChatResp(record, storeId);

        hotelChatRealtimePublisher.publishToGuest(
                storeId,
                orderId,
                record.getPhone(),
                JSON.toJSONString(vo));

        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveGuestMessage(ChatRecordDO record, Long storeId) {
        validateGuestMessageRecord(record, storeId);

        record.setStoreId(storeId);
        LiveOrderDO liveOrder = resolveLiveOrderForGuestMessageOrThrow(storeId, record.getOrderId(), record.getPhone(),
                null);
        record.setOrderId(liveOrder.getId());

        if (record.getType() == null) {
            record.setType(1);
        }

        int messageType = resolveMessageType(record.getMessageType());
        record.setMessageType(messageType);
        record.setText(normalizeMessageText(record.getText(), messageType));

        if (record.getStatus() == null) {
            record.setStatus(0);
        }

        chatRecordMapper.insert(record);

        ChatRecordChatRespVO vo = buildChatResp(record, storeId);
        pushMessageCreatedAfterCommit(vo);
    }

    @Override
    public void getGuestMessage(Long id, Long storeId) {
        validateId(id);
        validateStoreId(storeId);

        ChatRecordDO record = chatRecordMapper.selectOne(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, id)
                        .eq(ChatRecordDO::getStoreId, storeId));

        if (record == null) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }

        ChatRecordChatRespVO vo = buildChatResp(record, storeId);
        pushMessageCreatedAfterCommit(vo);
    }

    /**
     * 新消息/工单入库成功后推送。
     *
     * 在事务存在时必须等事务提交后再发 WebSocket，避免前端收到事件后立即查询，
     * 却因为数据库尚未提交而查不到最新未读数量。
     */
    private void pushMessageCreatedAfterCommit(ChatRecordChatRespVO vo) {
        if (vo == null || vo.getStoreId() == null) {
            return;
        }

        JSONObject event = (JSONObject) JSON.toJSON(vo);
        String eventType = vo.getRequestId() == null
                ? EVENT_CHAT_MESSAGE_CREATED
                : EVENT_WORK_ORDER_CREATED;
        event.put("event", eventType);
        event.put("eventType", eventType);
        event.put("occurredAt", LocalDateTime.now().toString());

        pushToHotelAfterCommit(vo.getStoreId(), event.toJSONString());
    }

    private void pushStatusChangedAfterCommit(String eventType,
            Long id,
            Long storeId,
            Long orderId,
            String phone,
            Integer status,
            Integer changedCount,
            String scope) {
        JSONObject event = new JSONObject();
        event.put("event", eventType);
        event.put("eventType", eventType);
        event.put("id", id);
        event.put("storeId", storeId);
        event.put("hotelId", storeId);
        event.put("orderId", orderId);
        event.put("phone", phone);
        event.put("status", status);
        event.put("changedCount", changedCount);
        event.put("scope", scope);
        event.put("occurredAt", LocalDateTime.now().toString());
        pushToHotelAfterCommit(storeId, event.toJSONString());
    }

    private void pushToHotelAfterCommit(final Long storeId, final String messageJson) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    hotelChatRealtimePublisher.publishToHotel(storeId, messageJson);
                }
            });
            return;
        }
        hotelChatRealtimePublisher.publishToHotel(storeId, messageJson);
    }

    // ========================= private validate =========================

    private void validateSaveReqVO(ChatRecordSaveReqVO reqVO, boolean requireId) {
        validateParam(reqVO);

        if (requireId && reqVO.getId() == null) {
            throw exception(CHAT_RECORD_ID_REQUIRED);
        }

        validateStoreId(reqVO.getStoreId());
    }

    private void validateSendReqVO(ChatSendReqVO reqVO) {
        validateParam(reqVO);
        validateStoreId(reqVO.getStoreId());

        if (!hasText(reqVO.getPhone())) {
            throw exception(CHAT_RECORD_PHONE_REQUIRED);
        }

        validateMessageContent(resolveMessageType(reqVO.getMessageType()), reqVO.getText(), reqVO.getArguments(),
                reqVO.getQuickImageId());
    }

    private void validateGuestMessageRecord(ChatRecordDO record, Long storeId) {
        validateParam(record);
        validateStoreId(storeId);

        if (!hasText(record.getPhone())) {
            throw exception(CHAT_RECORD_PHONE_REQUIRED);
        }
        if (record.getOrderId() == null || record.getOrderId() <= 0) {
            throw exception(CHAT_RECORD_PHONE_OR_ORDER_REQUIRED);
        }

        validateMessageContent(resolveMessageType(record.getMessageType()), record.getText(), record.getArguments(),
                null);
    }

    private int resolveMessageType(Integer messageType) {
        return messageType == null ? MESSAGE_TYPE_TEXT : messageType;
    }

    /**
     * 文本消息校验 text；图片消息必须来自当前酒店已上传的快捷图片。
     *
     * 现在的业务边界：
     * 1. 住客小程序只发送文本；
     * 2. PC 客服端只发送文本 + 当前酒店图片库中的快捷图片；
     * 3. PC 端不再开放普通文件发送，也不再把图片写死在前端页面。
     */
    private void validateMessageContent(int messageType, String text, String arguments, Long quickImageId) {
        if (messageType == MESSAGE_TYPE_IMAGE) {
            if (quickImageId == null) {
                throw exception(CHAT_QUICK_IMAGE_ID_REQUIRED);
            }
            return;
        }

        if (!hasText(text)) {
            throw exception(CHAT_RECORD_TEXT_REQUIRED);
        }
    }

    private ChatQuickImageDO resolveQuickImageForSend(Long storeId, Long quickImageId) {
        if (quickImageId == null) {
            throw exception(CHAT_QUICK_IMAGE_ID_REQUIRED);
        }

        ChatQuickImageDO image = chatQuickImageMapper.selectOne(
                new LambdaQueryWrapper<ChatQuickImageDO>()
                        .eq(ChatQuickImageDO::getId, quickImageId)
                        .eq(ChatQuickImageDO::getStoreId, storeId)
                        .last("limit 1"));
        if (image == null) {
            throw exception(CHAT_QUICK_IMAGE_NOT_EXISTS);
        }
        if (image.getStatus() != null && image.getStatus() != 0) {
            throw exception(CHAT_QUICK_IMAGE_DISABLED);
        }
        if (!hasText(image.getImageUrl())) {
            throw exception(CHAT_QUICK_IMAGE_URL_REQUIRED);
        }
        return image;
    }

    private String buildQuickImageArguments(ChatQuickImageDO image) {
        JSONObject json = new JSONObject();
        json.put("fileUrl", image.getImageUrl());
        json.put("url", image.getImageUrl());
        json.put("fileName", hasText(image.getFileName()) ? image.getFileName() : image.getName());
        json.put("quickImageId", image.getId());
        json.put("imageId", image.getId());
        json.put("imageType", image.getImageType());
        json.put("name", image.getName());
        return json.toJSONString();
    }

    private boolean hasFileUrl(String arguments) {
        if (!hasText(arguments)) {
            return false;
        }

        try {
            JSONObject json = JSON.parseObject(arguments);
            return hasText(json.getString("fileUrl")) || hasText(json.getString("url"));
        } catch (Exception e) {
            log.warn("【聊天消息】解析图片扩展参数失败，arguments={}", arguments, e);
            return false;
        }
    }

    private String normalizeMessageText(String text, int messageType) {
        if (hasText(text)) {
            return text;
        }

        if (messageType == MESSAGE_TYPE_IMAGE) {
            return TEXT_IMAGE_PLACEHOLDER;
        }

        return text;
    }

    private void validateParam(Object param) {
        if (param == null) {
            throw exception(CHAT_RECORD_PARAM_REQUIRED);
        }
    }

    private void validateId(Long id) {
        if (id == null) {
            throw exception(CHAT_RECORD_ID_REQUIRED);
        }
    }

    private void validateIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw exception(CHAT_RECORD_IDS_REQUIRED);
        }

        boolean hasNull = ids.stream().anyMatch(Objects::isNull);
        if (hasNull) {
            throw exception(CHAT_RECORD_BATCH_PARAM_INVALID);
        }
    }

    private void validateStoreId(Long storeId) {
        if (storeId == null) {
            throw exception(CHAT_RECORD_HOTEL_ID_REQUIRED);
        }
    }

    private Long resolveStoreIdOrThrow(Long storeId) {
        if (storeId == null) {
            throw exception(CHAT_RECORD_HOTEL_ID_RESOLVE_FAILED);
        }
        return storeId;
    }

    private void validatePage(Integer pageNo, Integer pageSize) {
        if (pageNo == null || pageNo <= 0) {
            throw exception(CHAT_RECORD_PAGE_NO_INVALID);
        }

        if (pageSize == null || pageSize <= 0) {
            throw exception(CHAT_RECORD_PAGE_SIZE_INVALID);
        }
    }

    private void validateChatRecordExists(Long id, Long storeId) {
        ChatRecordDO exists = chatRecordMapper.selectOne(
                new LambdaQueryWrapper<ChatRecordDO>()
                        .eq(ChatRecordDO::getId, id)
                        .eq(ChatRecordDO::getStoreId, storeId));

        if (exists == null) {
            throw exception(CHAT_RECORD_NOT_EXISTS);
        }
    }

    // ========================= private build VO =========================

    private List<ChatRecordChatRespVO> buildChatRespList(List<ChatRecordDO> records, Long storeId) {
        if (CollUtil.isEmpty(records)) {
            return Collections.emptyList();
        }

        validateStoreId(storeId);

        Set<Long> orderIds = records.stream()
                .map(ChatRecordDO::getOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Set<Long> requestIds = records.stream()
                .map(ChatRecordDO::getRequestId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, LiveOrderDO> orderMap = selectLiveOrderMapByIdsAndStoreId(orderIds, storeId);

        Set<Long> roomIds = orderMap.values().stream()
                .map(LiveOrderDO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, RoomDO> roomMap = selectRoomMapByIdsAndStoreId(roomIds, storeId);

        Map<Long, RoomExtensionDO> extensionMap = selectRoomExtensionMapByIdsAndStoreId(requestIds, storeId);

        return records.stream()
                .map(record -> buildChatResp(record, storeId, orderMap, roomMap, extensionMap))
                .collect(Collectors.toList());
    }

    private ChatRecordChatRespVO buildChatResp(ChatRecordDO record, Long storeId) {
        return buildChatResp(
                record,
                storeId,
                Collections.emptyMap(),
                Collections.emptyMap(),
                Collections.emptyMap());
    }

    private ChatRecordChatRespVO buildChatResp(ChatRecordDO record,
            Long storeId,
            Map<Long, LiveOrderDO> orderMap,
            Map<Long, RoomDO> roomMap,
            Map<Long, RoomExtensionDO> extensionMap) {
        validateStoreId(storeId);

        ChatRecordChatRespVO vo = BeanUtils.toBean(record, ChatRecordChatRespVO.class);
        vo.setStoreId(record.getStoreId());
        vo.setStatus(record.getStatus());
        vo.setStatus(record.getStatus());

        LiveOrderDO order = orderMap.get(record.getOrderId());

        if (order == null && record.getOrderId() != null) {
            order = liveOrderMapper.selectOne(
                    new LambdaQueryWrapper<LiveOrderDO>()
                            .eq(LiveOrderDO::getId, record.getOrderId())
                            .eq(LiveOrderDO::getStoreId, storeId));
        }

        if (order != null) {
            vo.setOrderCode(order.getCode());
            vo.setRoomId(order.getRoomId());

            RoomDO room = roomMap.get(order.getRoomId());

            if (room == null && order.getRoomId() != null) {
                room = roomMapper.selectOne(
                        new LambdaQueryWrapper<RoomDO>()
                                .eq(RoomDO::getId, order.getRoomId())
                                .eq(RoomDO::getStoreId, storeId));
            }

            if (room != null) {
                vo.setNickNum(room.getNickNum());
            }
        }

        RoomExtensionDO extension = extensionMap.get(record.getRequestId());

        if (extension == null && record.getRequestId() != null) {
            extension = roomExtensionMapper.selectOne(
                    new LambdaQueryWrapper<RoomExtensionDO>()
                            .eq(RoomExtensionDO::getId, record.getRequestId())
                            .eq(RoomExtensionDO::getStoreId, storeId));
        }

        if (extension != null) {
            vo.setApplyType(extension.getType());
            vo.setExtendStayTime(extension.getExtendStayTime());
            vo.setWorkOrderId(extension.getId());

            if (extension.getStatus() != null) {
                vo.setStatus(extension.getStatus());
            }
        }

        return vo;
    }

    // ========================= private mapper helper =========================

    private Map<Long, LiveOrderDO> selectLiveOrderMapByIdsAndStoreId(Set<Long> orderIds, Long storeId) {
        if (CollUtil.isEmpty(orderIds)) {
            return Collections.emptyMap();
        }

        List<LiveOrderDO> list = liveOrderMapper.selectList(
                new LambdaQueryWrapper<LiveOrderDO>()
                        .in(LiveOrderDO::getId, orderIds)
                        .eq(LiveOrderDO::getStoreId, storeId));

        if (CollUtil.isEmpty(list)) {
            return Collections.emptyMap();
        }

        return list.stream()
                .collect(Collectors.toMap(LiveOrderDO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, RoomDO> selectRoomMapByIdsAndStoreId(Set<Long> roomIds, Long storeId) {
        if (CollUtil.isEmpty(roomIds)) {
            return Collections.emptyMap();
        }

        List<RoomDO> list = roomMapper.selectList(
                new LambdaQueryWrapper<RoomDO>()
                        .in(RoomDO::getId, roomIds)
                        .eq(RoomDO::getStoreId, storeId));

        if (CollUtil.isEmpty(list)) {
            return Collections.emptyMap();
        }

        return list.stream()
                .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (a, b) -> a));
    }

    private Map<Long, RoomExtensionDO> selectRoomExtensionMapByIdsAndStoreId(Set<Long> requestIds, Long storeId) {
        if (CollUtil.isEmpty(requestIds)) {
            return Collections.emptyMap();
        }

        List<RoomExtensionDO> list = roomExtensionMapper.selectList(
                new LambdaQueryWrapper<RoomExtensionDO>()
                        .in(RoomExtensionDO::getId, requestIds)
                        .eq(RoomExtensionDO::getStoreId, storeId));

        if (CollUtil.isEmpty(list)) {
            return Collections.emptyMap();
        }

        return list.stream()
                .collect(Collectors.toMap(RoomExtensionDO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 解析当前聊天消息对应的入住订单。
     *
     * 规则：
     * 1. 如果前端传了 orderId：优先使用 orderId，并校验订单是否属于当前门店和手机号；
     * 2. 如果前端没传 orderId：根据 storeId + phone 查询当前入住订单；
     * 3. 如果查不到：报错；
     * 4. 如果查到多个：报错，让前端必须传 orderId，避免发错房间。
     */
    private LiveOrderDO resolveLiveOrderOrThrow(Long storeId, ChatSendReqVO reqVO) {
        Long orderId = reqVO.getOrderId();
        String phone = reqVO.getPhone();

        if (!hasText(phone)) {
            throw exception(CHAT_SEND_PHONE_EMPTY);
        }

        // 情况一：前端已经传了 orderId。此时也必须校验：当前门店 + 当前订单 + 当前手机号 + 当前房间 + 入住中。
        if (orderId != null) {
            return resolveLiveOrderForGuestMessageOrThrow(storeId, orderId, phone, reqVO.getRoomId());
        }

        // 情况二：前端没传 orderId，后端根据 storeId + phone(+roomId) 自动查。
        // 如果同手机号在当前门店有多个入住中订单，会抛 CHAT_LIVE_ORDER_NOT_UNIQUE，要求前端传具体 orderId。
        return resolveCurrentLiveOrderByStoreIdAndPhone(storeId, phone, reqVO.getRoomId());
    }

    /**
     * 校验指定订单是否可以聊天。
     *
     * 只允许当前门店、当前手机号、当前房间下的入住中订单聊天；
     * 已离店 / 已退房 / 未到入住时间的订单，都不能继续发送消息。
     */
    private LiveOrderDO resolveLiveOrderForGuestMessageOrThrow(Long storeId, Long orderId, String phone, Long roomId) {
        if (orderId == null || orderId <= 0) {
            throw exception(CHAT_ORDER_NOT_EXISTS);
        }

        LiveOrderDO liveOrder = liveOrderMapper.selectOne(
                new LambdaQueryWrapper<LiveOrderDO>()
                        .eq(LiveOrderDO::getId, orderId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .last("LIMIT 1"));

        if (liveOrder == null) {
            throw exception(CHAT_ORDER_NOT_EXISTS);
        }

        if (roomId != null && liveOrder.getRoomId() != null && !roomId.equals(liveOrder.getRoomId())) {
            throw exception(CHAT_ROOM_NOT_MATCH);
        }

        Long guestCount = guestsMapper.selectCount(
                new LambdaQueryWrapper<GuestsDO>()
                        .eq(GuestsDO::getOrderId, orderId)
                        .eq(GuestsDO::getStoreId, storeId)
                        .eq(GuestsDO::getPhone, phone)
                        .eq(GuestsDO::getDeleted, false)
                        .and(wrapper -> wrapper
                                .eq(GuestsDO::getStatus, 1)
                                .or()
                                .isNull(GuestsDO::getStatus)));

        if (guestCount == null || guestCount <= 0) {
            throw exception(CHAT_ORDER_PHONE_NOT_MATCH);
        }

        assertCurrentLivingOrder(liveOrder);
        return liveOrder;
    }

    /**
     * 根据门店ID + 手机号查询当前入住中的订单。
     *
     * 第一步：从 h_guests 根据 phone + storeId 查询客人关联的 orderId；
     * 第二步：从 h_live_order 根据 orderId + storeId + roomId + 入住状态查询当前有效订单。
     */
    private LiveOrderDO resolveCurrentLiveOrderByStoreIdAndPhone(Long storeId, String phone) {
        return resolveCurrentLiveOrderByStoreIdAndPhone(storeId, phone, null);
    }

    private LiveOrderDO resolveCurrentLiveOrderByStoreIdAndPhone(Long storeId, String phone, Long roomId) {
        // 1. 先查住客表，拿到这个手机号在当前门店对应的订单ID。
        List<GuestsDO> guestsList = guestsMapper.selectList(
                new LambdaQueryWrapper<GuestsDO>()
                        .eq(GuestsDO::getStoreId, storeId)
                        .eq(GuestsDO::getPhone, phone)
                        .eq(GuestsDO::getDeleted, false)
                        .and(wrapper -> wrapper
                                .eq(GuestsDO::getStatus, 1)
                                .or()
                                .isNull(GuestsDO::getStatus)));

        if (guestsList == null || guestsList.isEmpty()) {
            throw exception(CHAT_GUEST_NOT_FOUND);
        }

        // 2. 提取 orderId，去重，过滤空值
        List<Long> orderIds = guestsList.stream()
                .map(GuestsDO::getOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (orderIds.isEmpty()) {
            throw exception(CHAT_GUEST_ORDER_EMPTY);
        }

        LocalDateTime now = LocalDateTime.now();

        LambdaQueryWrapper<LiveOrderDO> wrapper = new LambdaQueryWrapper<LiveOrderDO>()
                .in(LiveOrderDO::getId, orderIds)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getStatus, 1)
                .le(LiveOrderDO::getLiveInAt, now)
                .ge(LiveOrderDO::getLiveOutAt, now);

        if (roomId != null) {
            wrapper.eq(LiveOrderDO::getRoomId, roomId);
        }

        wrapper.orderByDesc(LiveOrderDO::getCreateTime);

        // 3. 根据订单ID + 门店ID + 房间ID 查询当前入住中的订单
        List<LiveOrderDO> liveOrders = liveOrderMapper.selectList(wrapper);

        if (liveOrders == null || liveOrders.isEmpty()) {
            throw exception(CHAT_LIVE_ORDER_NOT_FOUND);
        }

        if (liveOrders.size() > 1) {
            throw exception(CHAT_LIVE_ORDER_NOT_UNIQUE);
        }

        return liveOrders.get(0);
    }

    private void assertCurrentLivingOrder(LiveOrderDO liveOrder) {
        LocalDateTime now = LocalDateTime.now();
        if (liveOrder.getStatus() == null || !Integer.valueOf(1).equals(liveOrder.getStatus())) {
            throw exception(CHAT_LIVE_ORDER_NOT_FOUND);
        }
        if (liveOrder.getLiveInAt() != null && liveOrder.getLiveInAt().isAfter(now)) {
            throw exception(CHAT_LIVE_ORDER_NOT_FOUND);
        }
        if (liveOrder.getLiveOutAt() != null && liveOrder.getLiveOutAt().isBefore(now)) {
            throw exception(CHAT_LIVE_ORDER_NOT_FOUND);
        }
    }

}