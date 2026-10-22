package com.nexloko.lkl.module.hotel.service.roomextension;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderContinueStayReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.dto.RoomExtensionApproveDTO;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.RoomExtensionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.RoomExtensionSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.bill.BillMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.message.MessageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.service.chatrecord.ChatRecordService;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 续房 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
@Slf4j
public class RoomExtensionServiceImpl implements RoomExtensionService {

    // ==================================================
// h_room_extension：续房 / 客需申请类型
// 字段：type
// 注释：类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）
// ==================================================

    /**
     * 申请类型：续住
     */
    private static final Integer ROOM_EXTENSION_TYPE_EXTEND_STAY = 1;

    /**
     * 申请类型：预约清洁
     */
    private static final Integer ROOM_EXTENSION_TYPE_CLEAN = 2;

    /**
     * 申请类型：换房
     */
    private static final Integer ROOM_EXTENSION_TYPE_CHANGE_ROOM = 3;

    /**
     * 申请类型：送物
     */
    private static final Integer ROOM_EXTENSION_TYPE_DELIVER_GOODS = 4;

    /**
     * 申请类型：开发票
     */
    private static final Integer ROOM_EXTENSION_TYPE_INVOICE = 5;

    /**
     * 申请类型：退房
     */
    private static final Integer ROOM_EXTENSION_TYPE_CHECK_OUT = 6;


// ==================================================
// h_room_extension：续房 / 客需申请状态
// 字段：status
// 注释：续住状态（0=待处理, 1=已通过, 2=已拒绝, 3=已取消）
// ==================================================

    /**
     * 续房 / 客需申请状态：待处理
     */
    private static final Integer ROOM_EXTENSION_STATUS_PENDING = 0;

    /**
     * 续房 / 客需申请状态：已通过
     */
    private static final Integer ROOM_EXTENSION_STATUS_APPROVED = 1;

    /**
     * 续房 / 客需申请状态：已拒绝
     */
    private static final Integer ROOM_EXTENSION_STATUS_REJECTED = 2;

    /**
     * 续房 / 客需申请状态：已取消
     */
    private static final Integer ROOM_EXTENSION_STATUS_CANCELLED = 3;


// ==================================================
// h_chat_record：聊天发送方类型
// 字段：type
// 注释：类型（0=前台发送，1=客户发送）
// ==================================================

    /**
     * 聊天发送方类型：前台发送
     */
    private static final Integer CHAT_RECORD_TYPE_FRONT_DESK = 0;

    /**
     * 聊天发送方类型：客户发送
     */
    private static final Integer CHAT_RECORD_TYPE_CUSTOMER = 1;


// ==================================================
// h_chat_record：聊天消息状态
// 字段：status
// 注释：状态（0=未读，1=已读，2=已拒绝）
// ==================================================

    /**
     * 聊天消息状态：未读
     */
    private static final Integer CHAT_RECORD_STATUS_UNREAD = 0;

    /**
     * 聊天消息状态：已读 / 已处理
     */
    private static final Integer CHAT_RECORD_STATUS_READ = 1;

    /**
     * 聊天消息状态：已拒绝
     */
    private static final Integer CHAT_RECORD_STATUS_REJECTED = 2;


// ==================================================
// h_chat_record：消息类型
// 字段：message_type
// 注释：信息类型（0=文本聊天，1=工单，2=文件，3=图片）
// ==================================================

    /**
     * 消息类型：文本聊天
     */
    private static final Integer CHAT_MESSAGE_TYPE_TEXT = 0;

    /**
     * 消息类型：工单
     */
    private static final Integer CHAT_MESSAGE_TYPE_WORK_ORDER = 1;

    /**
     * 消息类型：文件
     */
    private static final Integer CHAT_MESSAGE_TYPE_FILE = 2;

    /**
     * 消息类型：图片
     */
    private static final Integer CHAT_MESSAGE_TYPE_IMAGE = 3;


    @Resource
    private RoomExtensionMapper roomExtensionMapper;

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private ChatRecordMapper chatRecordMapper;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private MessageMapper messageMapper;

    @Resource
    private ChatRecordService chatRecordService;

    @Resource
    private BillMapper billMapper;

    /**
     * 统一复用入住单续住服务，避免“完结工单”和“入住单续住”维护两套互相不一致的逻辑。
     */
    @Resource
    private LiveOrderService liveOrderService;

    /**
     * 新增续房记录
     *
     * @param createReqVO 新增请求对象
     * @return 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRoomExtension(RoomExtensionSaveReqVO createReqVO) {
        // 1. 基础参数校验
        validateCreateParam(createReqVO);

        // 2. 对象转换
        RoomExtensionDO roomExtension = BeanUtils.toBean(createReqVO, RoomExtensionDO.class);

        // 3. 插入数据
        roomExtensionMapper.insert(roomExtension);

        // 4. 返回主键
        return roomExtension.getId();
    }

    /**
     * 修改续房记录
     *
     * @param updateReqVO 修改请求对象
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoomExtension(RoomExtensionSaveReqVO updateReqVO) {
        // 1. 基础参数校验
        validateUpdateParam(updateReqVO);

        // 2. 校验记录存在
        validateRoomExtensionExists(updateReqVO.getId());

        // 3. 转换并更新
        RoomExtensionDO updateObj = BeanUtils.toBean(updateReqVO, RoomExtensionDO.class);
        roomExtensionMapper.updateById(updateObj);
    }

    /**
     * 删除单条续房记录
     *
     * @param id 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomExtension(Long id) {
        // 1. ID不能为空
        validateId(id);

        // 2. 校验存在
        validateRoomExtensionExists(id);

        // 3. 删除
        roomExtensionMapper.deleteById(id);
    }

    /**
     * 批量删除续房记录
     *
     * @param ids 主键ID列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomExtensionListByIds(List<Long> ids) {
        // 1. 校验ID列表
        List<Long> validIds = validateIds(ids);

        // 2. 逐个校验是否存在
        for (Long id : validIds) {
            validateRoomExtensionExists(id);
        }

        // 3. 批量删除
        roomExtensionMapper.deleteByIds(validIds);
    }

    /**
     * 查询续房详情
     *
     * @param id 主键ID
     * @return 续房记录
     */
    @Override
    public RoomExtensionDO getRoomExtension(Long id) {
        validateId(id);
        return roomExtensionMapper.selectById(id);
    }

    /**
     * 分页查询续房记录
     *
     * @param pageReqVO 分页请求参数
     * @return 分页结果
     */
    @Override
    public PageResult<RoomExtensionDO> getRoomExtensionPage(RoomExtensionPageReqVO pageReqVO) {
        if (pageReqVO == null) {
            throw exception(ROOM_EXTENSION_PARAM_REQUIRED);
        }
        // 分类工单页必须按被授权的门店分页，防止通过请求参数跨门店读取订单/住客信息。
        Long storeId = pageReqVO.getStoreId();
        if (storeId == null || !userStoreService.getLoginAuthorizedStoreIds().contains(storeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该门店工单");
        }
        return roomExtensionMapper.selectPage(pageReqVO);
    }

    /**
     * 完结续房申请
     *
     * 同时更改：
     * 1. h_room_extension.status
     * 2. h_chat_record.status
     *
     * @param requestId 申请ID，对应 h_room_extension.id
     * @param chatId    消息ID，对应 h_chat_record.id
     * @param storeId   门店ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long requestId, Long chatId, Long storeId) {
        log.info("【完结续房申请】开始处理，requestId={}, chatId={}, storeId={}",
                requestId, chatId, storeId);

        if (requestId == null) {
            throw new RuntimeException("申请ID不能为空");
        }
        if (chatId == null) {
            throw new RuntimeException("消息ID不能为空");
        }
        if (storeId == null) {
            throw new RuntimeException("门店ID不能为空");
        }

        // 不能使用 selectOne(...last("LIMIT 1 FOR UPDATE"))。
        // 当前 MyBatis-Plus 的 selectOne 会在 SQL 尾部再次追加 LIMIT 1，
        // 最终生成 "... FOR UPDATE LIMIT 1"，在 MySQL 中属于错误语法。
        // requestId 是主键，本身最多只会命中一条，因此改用 selectList + FOR UPDATE。
        List<RoomExtensionDO> lockedExtensions = roomExtensionMapper.selectList(
                new LambdaQueryWrapper<RoomExtensionDO>()
                        .eq(RoomExtensionDO::getId, requestId)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getDeleted, false)
                        .last("FOR UPDATE")
        );
        RoomExtensionDO roomExtension = lockedExtensions.isEmpty() ? null : lockedExtensions.get(0);

        if (roomExtension == null) {
            log.warn("【完结续房申请】申请不存在或门店不匹配，requestId={}, storeId={}", requestId, storeId);
            throw new RuntimeException("申请不存在或无权限处理");
        }

        Integer status = roomExtension.getStatus();
        if (Objects.equals(status, ROOM_EXTENSION_STATUS_REJECTED)
                || Objects.equals(status, ROOM_EXTENSION_STATUS_CANCELLED)) {
            log.warn("【完结续房申请】申请已拒绝或取消，requestId={}, storeId={}, status={}",
                    requestId, storeId, status);
            throw new RuntimeException("申请已拒绝或取消，不能再次完结");
        }

        Integer type = roomExtension.getType();

        // 续住必须统一走 LiveOrderService.continueStay：同时更新订单、在住客人、工单、聊天和操作日志。
        // 这里也兼容历史错误数据：NFC 回调曾提前把 status 改为 1，但订单时间仍未更新。
        if (Objects.equals(type, ROOM_EXTENSION_TYPE_EXTEND_STAY)) {
            approveContinueStayIdempotently(roomExtension, chatId, storeId);
            log.info("【完结续房申请】续住处理完成，requestId={}, chatId={}, storeId={}",
                    requestId, chatId, storeId);
            return;
        }

        // 换房工单不能在通用弹窗中直接“同意”。
        // 必须进入入住详情，选择目标房间并调用 LiveOrderService.changeRoom；
        // 只有新入住单、房态、住客、工单和聊天状态全部更新成功后，事务才会提交。
        // 注意：该判断必须放在“已通过幂等返回”之前，否则历史 status=1 的换房工单会被误判为已处理，
        // 无法继续进入真正的换房链路。
        if (Objects.equals(type, ROOM_EXTENSION_TYPE_CHANGE_ROOM)) {
            throw new RuntimeException("换房工单不能直接完结，请进入入住详情选择目标房间并执行换房");
        }

        // 非续住、非换房工单已通过时按幂等成功处理，避免重复点击产生 500。
        if (Objects.equals(status, ROOM_EXTENSION_STATUS_APPROVED)) {
            chatRecordService.markMessageAsRead(chatId, storeId);
            log.info("【完结续房申请】非续住申请已处理，本次按幂等成功返回，requestId={}, chatId={}, storeId={}",
                    requestId, chatId, storeId);
            return;
        }

        String updateBy = SecurityFrameworkUtils.getLoginUserDisplayName();
        Date now = new Date();

        int roomExtensionUpdated = roomExtensionMapper.update(null,
                new LambdaUpdateWrapper<RoomExtensionDO>()
                        .eq(RoomExtensionDO::getId, requestId)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getDeleted, false)
                        .eq(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_PENDING)
                        .set(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_APPROVED)
                        .set(RoomExtensionDO::getUpdateBy, updateBy)
                        .set(RoomExtensionDO::getUpdater, updateBy)
                        .set(RoomExtensionDO::getUpdateTime, now));

        if (roomExtensionUpdated <= 0) {
            // 并发场景再次查询；若另一请求已完成，则仍按幂等成功。
            RoomExtensionDO latest = roomExtensionMapper.selectById(requestId);
            if (latest != null && Objects.equals(latest.getStoreId(), storeId)
                    && Objects.equals(latest.getStatus(), ROOM_EXTENSION_STATUS_APPROVED)) {
                chatRecordService.markMessageAsRead(chatId, storeId);
                return;
            }
            throw new RuntimeException("申请状态已变化，请刷新后重试");
        }

        chatRecordService.markMessageAsRead(chatId, storeId);

        if (Objects.equals(type, ROOM_EXTENSION_TYPE_INVOICE)) {
            this.handleBill(roomExtension, storeId, updateBy);
        } else if (this.shouldSendApproveGuestMessage(type)) {
            this.insertApproveGuestMessage(roomExtension, storeId);
        }

        log.info("【完结续房申请】处理完成，requestId={}, chatId={}, storeId={}, type={}",
                requestId, chatId, storeId, type);
    }

    /**
     * 幂等完结续住工单。
     *
     * <p>订单的 live_out_at 是入住有效期权威值：</p>
     * <ul>
     *     <li>目标时间晚于订单时间：执行完整续住链路；</li>
     *     <li>目标时间等于或早于订单时间：禁止回退订单，只补齐工单审核人和聊天状态；</li>
     *     <li>status=1 但订单仍是旧时间：视为历史 NFC 回调污染，继续修复订单。</li>
     * </ul>
     */
    private void approveContinueStayIdempotently(RoomExtensionDO extension, Long chatId, Long storeId) {
        if (extension.getOrderId() == null) {
            throw new RuntimeException("续住申请订单ID不能为空");
        }
        if (extension.getRoomId() == null) {
            throw new RuntimeException("续住申请房间ID不能为空");
        }
        if (extension.getExtendStayTime() == null) {
            throw new RuntimeException("续住时间不能为空");
        }

        // 同上：selectOne 会把 LIMIT 1 追加到 FOR UPDATE 后面，形成非法 SQL。
        List<LiveOrderDO> lockedOrders = liveOrderMapper.selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, extension.getOrderId())
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, extension.getRoomId())
                .eq(LiveOrderDO::getDeleted, false)
                .last("FOR UPDATE"));
        LiveOrderDO order = lockedOrders.isEmpty() ? null : lockedOrders.get(0);

        if (order == null) {
            throw new RuntimeException("入住订单不存在、门店不匹配或房间不匹配");
        }
        if (!Objects.equals(order.getStatus(), 1)) {
            throw new RuntimeException("当前订单不是入住中状态，不能续住");
        }
        if (order.getLiveOutAt() == null) {
            throw new RuntimeException("当前订单离店时间为空，不能续住");
        }

        LocalDateTime target = extension.getExtendStayTime();
        LocalDateTime current = order.getLiveOutAt();

        if (target.isAfter(current)) {
            LiveOrderContinueStayReqVO reqVO = new LiveOrderContinueStayReqVO();
            reqVO.setOrderId(extension.getOrderId());
            reqVO.setStoreId(storeId);
            reqVO.setRoomId(extension.getRoomId());
            reqVO.setExtendStayTime(target);
            reqVO.setRemark(extension.getRemark());
            reqVO.setWorkOrderId(extension.getId());
            reqVO.setChatId(chatId);

            liveOrderService.continueStay(reqVO);
            return;
        }

        String operator = SecurityFrameworkUtils.getLoginUserDisplayName();
        LocalDateTime now = LocalDateTime.now();

        // 当前订单已经达到或超过目标时间，说明本次是重复完结或历史数据补处理。
        // 绝不把订单时间回退，只修复工单“处理人”和状态。
        int updateCount = roomExtensionMapper.update(null,
                new LambdaUpdateWrapper<RoomExtensionDO>()
                        .eq(RoomExtensionDO::getId, extension.getId())
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getOrderId, extension.getOrderId())
                        .eq(RoomExtensionDO::getRoomId, extension.getRoomId())
                        .eq(RoomExtensionDO::getType, ROOM_EXTENSION_TYPE_EXTEND_STAY)
                        .eq(RoomExtensionDO::getDeleted, false)
                        .in(RoomExtensionDO::getStatus,
                                ROOM_EXTENSION_STATUS_PENDING,
                                ROOM_EXTENSION_STATUS_APPROVED)
                        .set(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_APPROVED)
                        .set(RoomExtensionDO::getUpdateBy, operator)
                        .set(RoomExtensionDO::getUpdater, operator)
                        .set(RoomExtensionDO::getUpdateTime, now));

        if (updateCount <= 0) {
            throw new RuntimeException("续住工单状态已变化，请刷新后重试");
        }

        chatRecordService.markMessageAsRead(chatId, storeId);
        log.info("【续住幂等处理】订单有效期已达到目标值，不回退订单。requestId={}, orderId={}, current={}, target={}",
                extension.getId(), extension.getOrderId(), current, target);
    }

    /**
     * 处理换房申请
     *
     * @param roomExtension 换房申请
     * @param storeId       门店ID
     */
    private void handleReplaceRoom(RoomExtensionDO roomExtension, Long storeId) {
        /**
         * 发送换房成功通知消息
         *
         * 注意：
         * 这里插入的是 MessageDO。
         * 不能使用 chatRecordMapper。
         */
        MessageDO message = new MessageDO();
        message.setRequestId(roomExtension.getId());
        message.setType(ROOM_EXTENSION_TYPE_CHANGE_ROOM);
        message.setStoreId(storeId);
        message.setOrderId(roomExtension.getOrderId());
        message.setPhone(roomExtension.getSubmitPhone());
        message.setTitle("换房通知");
        message.setContent("换房成功");
        message.setTargetRole("guest");
        message.setCreateTime(LocalDateTime.now());
        message.setStatus(CHAT_RECORD_STATUS_UNREAD);

        int messageInserted = messageMapper.insert(message);

        log.info("【换房申请】换房成功消息已发送，storeId={}, orderId={}, phone={}, inserted={}",
                storeId,
                roomExtension.getOrderId(),
                roomExtension.getSubmitPhone(),
                messageInserted);

        if (messageInserted <= 0) {
            throw new RuntimeException("换房成功，但通知消息发送失败");
        }
    }


    /**
     * 处理开发票申请
     *
     * 作用：
     * 1. 根据 h_room_extension.billId 找到 h_bill
     * 2. 将 h_bill.status 从 0 改成 1
     * 3. 设置 h_bill.updateTime 为当前处理时间
     * 4. 设置 h_bill.update_time / updater
     * 5. 给小程序发送一条“发票已开具”的通知消息
     *
     * h_bill.status:
     * 0 = 申请中
     * 1 = 已开发票
     *
     * @param roomExtension 申请记录，对应 h_room_extension
     * @param storeId       门店ID
     * @param updateBy      处理人
     */
    private void handleBill(RoomExtensionDO roomExtension, Long storeId, String updateBy) {
        if (roomExtension == null || roomExtension.getBillId() == null) {
            throw new RuntimeException("发票申请信息或发票ID不能为空");
        }

        BillDO bill = billMapper.selectOne(new LambdaQueryWrapper<BillDO>()
                .eq(BillDO::getId, roomExtension.getBillId())
                .eq(BillDO::getStoreId, storeId)
                .eq(BillDO::getDeleted, false)
                .last("LIMIT 1"));
        if (bill == null) {
            throw exception(BILL_NOT_EXISTS);
        }
        // 通用工单弹窗没有上传发票文件的能力，禁止把空文件发票直接完结。
        // 管理员应进入“酒店管理 -> 发票管理”，上传 /OFD/XML 后再完成开票。
        if (StrUtil.isBlank(bill.getBillFile())) {
            throw exception(BILL_FILE_REQUIRED);
        }

        LocalDateTime now = LocalDateTime.now();
        int billUpdated = billMapper.update(null, new LambdaUpdateWrapper<BillDO>()
                .set(BillDO::getStatus, 1)
                .set(BillDO::getEmailStatus, 0)
                .set(BillDO::getUpdateBy, updateBy)
                .set(BillDO::getProcessedTime, now)
                .set(BillDO::getUpdater, updateBy)
                .set(BillDO::getUpdateTime, now)
                .eq(BillDO::getId, bill.getId())
                .eq(BillDO::getStoreId, storeId)
                .eq(BillDO::getStatus, 0)
                .eq(BillDO::getDeleted, false));
        if (billUpdated <= 0) {
            throw exception(BILL_ALREADY_PROCESSED);
        }

        MessageDO message = MessageDO.builder()
                .requestId(roomExtension.getId())
                .type(5)
                .storeId(storeId)
                .orderId(roomExtension.getOrderId())
                .phone(roomExtension.getSubmitPhone())
                .title("电子发票已开具")
                .content("您的电子发票已开具，可在小程序开票记录中查看和下载。")
                .targetRole("guest")
                .status(0)
                .build();
        if (messageMapper.insert(message) <= 0) {
            throw new RuntimeException("发票状态已更新，但通知消息发送失败");
        }
    }


    /**
     * 校验续房记录是否存在
     *
     * @param id 主键ID
     */
    private void validateRoomExtensionExists(Long id) {
        if (roomExtensionMapper.selectById(id) == null) {
            throw exception(ROOM_EXTENSION_NOT_EXISTS);
        }
    }

    /**
     * 校验新增参数
     *
     * @param reqVO 请求参数
     */
    private void validateCreateParam(RoomExtensionSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_EXTENSION_PARAM_REQUIRED);
        }

        // 这里继续补充你的业务字段校验，例如：
        // if (reqVO.getOrderId() == null) {
        //     throw exception(XXXXXX);
        // }
        // if (reqVO.getExtensionHours() == null || reqVO.getExtensionHours() <= 0) {
        //     throw exception(XXXXXX);
        // }
    }

    /**
     * 校验修改参数
     *
     * @param reqVO 请求参数
     */
    private void validateUpdateParam(RoomExtensionSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_EXTENSION_PARAM_REQUIRED);
        }
        if (reqVO.getId() == null) {
            throw exception(ROOM_EXTENSION_ID_REQUIRED);
        }

        // 这里继续补充你的业务字段校验
        // 比如修改时也要求 orderId、续住时间、金额等不能为空
    }

    /**
     * 校验单个ID
     *
     * @param id 主键ID
     */
    private void validateId(Long id) {
        if (id == null) {
            throw exception(ROOM_EXTENSION_ID_REQUIRED);
        }
    }

    /**
     * 校验ID列表
     *
     * @param ids ID列表
     * @return 过滤后的有效ID列表
     */
    private List<Long> validateIds(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            throw exception(ROOM_EXTENSION_IDS_REQUIRED);
        }

        List<Long> validIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(validIds)) {
            throw exception(ROOM_EXTENSION_IDS_REQUIRED);
        }

        return validIds;
    }



    public RoomExtensionServiceImpl(RoomExtensionMapper roomExtensionMapper,
                                    ChatRecordMapper chatRecordMapper) {
        this.roomExtensionMapper = roomExtensionMapper;
        this.chatRecordMapper = chatRecordMapper;
    }

    /**
     * 完结续房申请
     *
     * 业务说明：
     * 1. 更新续房申请表状态
     * 2. 更新聊天消息表状态
     *
     * 安全要求：
     * 1. 必须传 requestId
     * 2. 必须传 chatId
     * 3. 必须传 storeId
     * 4. 更新申请表时，必须 where id = ? and store_id = ?
     * 5. 更新消息表时，必须 where id = ? and store_id = ?
     *
     * @param dto 完结续房申请参数
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void approve(RoomExtensionApproveDTO dto) {
        this.validateApproveParam(dto);
        // 所有入口统一委托给同一套业务实现，避免 DTO 入口只改状态、不更新入住订单。
        this.approve(dto.getRequestId(), dto.getChatId(), dto.getStoreId());
    }

    /**
     * 校验完结续房申请参数
     *
     * @param dto 完结参数
     */
    private void validateApproveParam(RoomExtensionApproveDTO dto) {
        if (dto == null) {
            throw exception(ROOM_EXTENSION_APPROVE_REQ_REQUIRED);
        }

        if (dto.getRequestId() == null) {
            throw exception(ROOM_EXTENSION_APPROVE_REQUEST_ID_REQUIRED);
        }

        if (dto.getChatId() == null) {
            throw exception(ROOM_EXTENSION_APPROVE_CHAT_ID_REQUIRED);
        }

        if (dto.getStoreId() == null) {
            throw exception(ROOM_EXTENSION_APPROVE_STORE_ID_REQUIRED);
        }
    }

    /**
     * 拒绝续房申请
     *
     * 业务动作：
     * 1. 校验 requestId、chatId、storeId、reason
     * 2. 根据 requestId + storeId 查询续房申请
     * 3. 更新续房申请状态为已拒绝
     * 4. 更新原聊天消息为已读 / 已处理
     * 5. 插入一条拒绝原因消息，返回给客户侧展示
     *
     * @param requestId 续房申请ID
     * @param chatId 聊天消息ID
     * @param storeId 门店ID
     * @param reason 拒绝原因
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectRequest(Long requestId, Long chatId, Long storeId, String reason) {
        // 1. 参数校验
        this.validateRejectParam(requestId, chatId, storeId, reason);

        // 2. 查询续房申请，必须带 storeId
        RoomExtensionDO extension = this.getRoomExtensionByIdAndStoreId(requestId, storeId);

        // 3. 只有待处理工单允许拒绝，避免已经换房成功后又被改成拒绝。
        if (Objects.equals(extension.getStatus(), ROOM_EXTENSION_STATUS_APPROVED)) {
            throw new RuntimeException("工单已处理，不能再次拒绝");
        }
        if (Objects.equals(extension.getStatus(), ROOM_EXTENSION_STATUS_REJECTED)) {
            throw new RuntimeException("工单已拒绝，请勿重复操作");
        }
        if (Objects.equals(extension.getStatus(), ROOM_EXTENSION_STATUS_CANCELLED)) {
            throw new RuntimeException("工单已取消，不能拒绝");
        }

        // 原消息必须与工单、订单、门店完全匹配，防止拿错 chatId 后误处理其他住客消息。
        this.validateRejectChatRelation(extension, chatId, storeId);

        String normalizedReason = reason.trim();

        // 4. 构建拒绝记录 params JSON
        Date now = new Date();
        String currentUser = SecurityFrameworkUtils.getLoginUserDisplayName();
        String paramsJson = this.buildRejectParamsJson(normalizedReason, now);

        // 5. 更新工单状态为已拒绝。原 reason 是住客提交的申请原因，不能覆盖；
        //    拒绝原因统一保存到 arguments.reason，由小程序接口解析为 rejectReason。
        this.updateRoomExtensionRejected(requestId, storeId, currentUser, now, paramsJson);

        // 6. 更新原聊天消息为已读 / 已处理
        this.markMessageAsRead(chatId, storeId, currentUser, now);

        // 7. 插入一条拒绝原因消息
        this.insertRejectChatRecord(extension, storeId, normalizedReason, currentUser, now);
    }

    /**
     * 校验拒绝续房申请参数
     *
     * @param requestId 续房申请ID
     * @param chatId 聊天消息ID
     * @param storeId 门店ID
     * @param reason 拒绝原因
     */
    private void validateRejectParam(Long requestId, Long chatId, Long storeId, String reason) {
        if (requestId == null) {
            throw exception(ROOM_EXTENSION_REJECT_REQUEST_ID_REQUIRED);
        }

        if (chatId == null) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(ROOM_EXTENSION_REJECT_STORE_ID_REQUIRED);
        }

        if (reason == null || reason.trim().isEmpty()) {
            throw exception(ROOM_EXTENSION_REJECT_REASON_REQUIRED);
        }
    }

    /**
     * 根据申请ID和门店ID查询续房申请
     *
     * 关键：
     * 必须 where id = ? and store_id = ?
     *
     * @param requestId 续房申请ID
     * @param storeId 门店ID
     * @return 续房申请
     */
    private RoomExtensionDO getRoomExtensionByIdAndStoreId(Long requestId, Long storeId) {
        RoomExtensionDO extension = roomExtensionMapper.selectOne(
                Wrappers.lambdaQuery(RoomExtensionDO.class)
                        .eq(RoomExtensionDO::getId, requestId)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getDeleted, false)
                        .last("LIMIT 1")
        );

        if (extension == null) {
            throw exception(ROOM_EXTENSION_REJECT_REQUEST_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }

        return extension;
    }

    /**
     * 校验拒绝操作中的聊天消息确实属于当前工单。
     */
    private void validateRejectChatRelation(RoomExtensionDO extension, Long chatId, Long storeId) {
        ChatRecordDO sourceChat = chatRecordMapper.selectOne(
                Wrappers.lambdaQuery(ChatRecordDO.class)
                        .eq(ChatRecordDO::getId, chatId)
                        .eq(ChatRecordDO::getStoreId, storeId)
                        .eq(ChatRecordDO::getRequestId, extension.getId())
                        .eq(ChatRecordDO::getOrderId, extension.getOrderId())
                        .eq(ChatRecordDO::getDeleted, false)
                        .last("LIMIT 1")
        );
        if (sourceChat == null) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }
    }

    /**
     * 构建拒绝记录 params JSON
     *
     * @param reason 拒绝原因
     * @param now 当前时间
     * @return params JSON
     */
    private String buildRejectParamsJson(String reason, Date now) {
        Map<String, Object> params = new HashMap<>();

        params.put("reason", reason);
        params.put("operatorId", SecurityFrameworkUtils.getLoginUserId());
        params.put("operatorName", SecurityFrameworkUtils.getLoginUserDisplayName());
        params.put("rejectTime", DateUtil.format(now, "yyyy-MM-dd HH:mm:ss"));

        return JsonUtils.toJsonString(params);
    }

    /**
     * 更新续房申请为已拒绝
     *
     * @param requestId 续房申请ID
     * @param storeId 门店ID
     * @param currentUser 当前操作人
     * @param now 当前时间
     * @param paramsJson 拒绝参数 JSON
     */
    private void updateRoomExtensionRejected(Long requestId,
                                             Long storeId,
                                             String currentUser,
                                             Date now,
                                             String paramsJson) {
        LambdaUpdateWrapper<RoomExtensionDO> updateWrapper = Wrappers.lambdaUpdate(RoomExtensionDO.class)
                .eq(RoomExtensionDO::getId, requestId)
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_PENDING)
                .eq(RoomExtensionDO::getDeleted, false)
                .set(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_REJECTED)
                .set(RoomExtensionDO::getUpdateBy, currentUser)
                .set(RoomExtensionDO::getUpdater, currentUser)
                .set(RoomExtensionDO::getUpdateTime, now)
                .set(RoomExtensionDO::getArguments, paramsJson);

        int rows = roomExtensionMapper.update(null, updateWrapper);

        if (rows <= 0) {
            throw exception(ROOM_EXTENSION_REJECT_REQUEST_UPDATE_FAILED);
        }
    }

    /**
     * 更新聊天消息为已读 / 已处理
     *
     * @param messageId 消息ID
     * @param storeId 门店ID
     * @param currentUser 当前操作人
     * @param now 当前时间
     */
    private void markMessageAsRead(Long messageId,
                                   Long storeId,
                                   String currentUser,
                                   Date now) {
        // currentUser / now 保留在方法参数中用于兼容原调用链，实际审计字段与实时状态推送
        // 统一由 ChatRecordService.markMessageAsRead 处理。
        try {
            chatRecordService.markMessageAsRead(messageId, storeId);
        } catch (IllegalArgumentException ex) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }
    }

    /**
     * 获取客需工单类型名称，用于生成清晰的拒绝通知。
     */
    private String getWorkOrderTypeName(Integer type) {
        if (type == null) {
            return "客需";
        }
        switch (type) {
            case 1:
                return "续住";
            case 2:
                return "预约清洁";
            case 3:
                return "换房";
            case 4:
                return "送物";
            case 5:
                return "开发票";
            case 6:
                return "退房";
            default:
                return "客需";
        }
    }

    /**
     * 通用弹框“同意”后，哪些工单需要直接补一条小程序顶部铃铛消息。
     *
     * 说明：
     * 1. 续住：走 LiveOrderService.continueStay，在入住单链路里发消息；
     * 2. 换房：必须去入住详情选择目标房间，换房成功后在换房链路里发消息；
     * 3. 开发票：走 handleBill / BillService，在发票链路里发消息；
     * 4. 预约清洁：通用弹框可直接同意，因此这里补发小程序消息。
     */
    private boolean shouldSendApproveGuestMessage(Integer type) {
        return Objects.equals(type, ROOM_EXTENSION_TYPE_CLEAN);
    }

    /**
     * 插入住客侧“申请已同意”消息，供小程序顶部铃铛和消息中心展示。
     */
    private void insertApproveGuestMessage(RoomExtensionDO extension, Long storeId) {
        String typeName = getWorkOrderTypeName(extension.getType());
        String messageText = buildApproveMessageText(extension.getType());

        MessageDO message = MessageDO.builder()
                .requestId(extension.getId())
                .storeId(storeId)
                .orderId(extension.getOrderId())
                .phone(extension.getSubmitPhone())
                .type(extension.getType())
                .status(CHAT_RECORD_STATUS_UNREAD)
                .targetRole("guest")
                .title(typeName + "申请已同意")
                .content(messageText)
                .build();

        if (messageMapper.insert(message) <= 0) {
            throw new RuntimeException(typeName + "申请已同意，但小程序通知消息发送失败");
        }
    }

    /**
     * 构建同意后的住客侧消息文案。
     */
    private String buildApproveMessageText(Integer type) {
        if (Objects.equals(type, ROOM_EXTENSION_TYPE_CLEAN)) {
            return "您的预约清洁申请已同意，酒店会尽快为您安排清洁。";
        }
        return getWorkOrderTypeName(type) + "申请已同意，酒店会尽快为您处理。";
    }

    /**
     * 插入一条拒绝消息
     *
     * 作用：
     * 当前台拒绝续房申请后，给客户侧生成一条文本消息，
     * 内容就是拒绝原因。
     *
     * @param extension 续房申请
     * @param storeId 门店ID
     * @param reason 拒绝原因
     * @param currentUser 当前操作人
     * @param now 当前时间
     */
    private void insertRejectChatRecord(RoomExtensionDO extension,
                                        Long storeId,
                                        String reason,
                                        String currentUser,
                                        Date now) {
        ChatRecordDO record = new ChatRecordDO();

        String typeName = getWorkOrderTypeName(extension.getType());
        record.setText(typeName + "申请已拒绝，原因：" + reason);
        record.setType(CHAT_RECORD_TYPE_FRONT_DESK);
        record.setStatus(CHAT_RECORD_STATUS_UNREAD);
        record.setPhone(extension.getSubmitPhone());
        record.setOrderId(extension.getOrderId());
        record.setRequestId(extension.getId());

        // 关键：新插入的拒绝消息也必须带 storeId
        record.setStoreId(storeId);

        // 工单拒绝通知属于工单消息，不再进入“送物”聊天角标。
        record.setMessageType(CHAT_MESSAGE_TYPE_WORK_ORDER);
        record.setCreator(currentUser);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdater(currentUser);
        record.setUpdateTime(LocalDateTime.now());

        int rows = chatRecordMapper.insert(record);

        if (rows <= 0) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_INSERT_FAILED);
        }

        String messageText = typeName + "申请已拒绝，原因：" + reason;
        MessageDO message = MessageDO.builder()
                .requestId(extension.getId())
                .storeId(storeId)
                .orderId(extension.getOrderId())
                .phone(extension.getSubmitPhone())
                .type(extension.getType())
                .status(CHAT_RECORD_STATUS_UNREAD)
                .targetRole("guest")
                .title(typeName + "申请已拒绝")
                .content(messageText)
                .build();
        if (messageMapper.insert(message) <= 0) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_INSERT_FAILED);
        }
    }


}
