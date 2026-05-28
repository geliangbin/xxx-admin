package com.nexloko.lkl.module.hotel.service.roomextension;

import cn.hutool.core.date.DateUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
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

        /**
         * 1. 查询申请记录
         *
         * requestId 对应 h_room_extension.id
         */
        RoomExtensionDO roomExtension = roomExtensionMapper.selectOne(
                new LambdaQueryWrapper<RoomExtensionDO>()
                        .eq(RoomExtensionDO::getId, requestId)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getDeleted, false)
                        .last("LIMIT 1")
        );

        if (roomExtension == null) {
            log.warn("【完结续房申请】申请不存在或门店不匹配，requestId={}, storeId={}",
                    requestId, storeId);
            throw new RuntimeException("申请不存在或无权限处理");
        }

        /**
         * 0 = 申请中
         * 1 = 已处理 / 已通过
         */
        if (!Objects.equals(roomExtension.getStatus(), 0)) {
            log.warn("【完结续房申请】申请已处理，requestId={}, storeId={}, currentStatus={}",
                    requestId, storeId, roomExtension.getStatus());
            throw new RuntimeException("申请已处理或不存在");
        }

        String updateBy = SecurityFrameworkUtils.getLoginUserDisplayName();
        Date now = new Date();

        /**
         * 2. 更新申请表状态 h_room_extension
         */
        LambdaUpdateWrapper<RoomExtensionDO> roomExtensionUpdateWrapper = new LambdaUpdateWrapper<>();
        roomExtensionUpdateWrapper
                .eq(RoomExtensionDO::getId, requestId)
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getDeleted, false)
                .eq(RoomExtensionDO::getStatus, 0)
                .set(RoomExtensionDO::getStatus, 1)
                .set(RoomExtensionDO::getUpdateBy, updateBy)
                .set(RoomExtensionDO::getUpdateTime, now);

        int roomExtensionUpdated = roomExtensionMapper.update(null, roomExtensionUpdateWrapper);

        log.info("【完结续房申请】更新 h_room_extension 完成，requestId={}, storeId={}, updated={}",
                requestId, storeId, roomExtensionUpdated);

        if (roomExtensionUpdated <= 0) {
            throw new RuntimeException("申请已处理或不存在");
        }

        /**
         * 3. 更新消息表状态 h_chat_record
         *
         * 注意：
         * 这里是更新待处理消息状态，不是插入通知消息。
         */
        chatRecordService.markMessageAsRead(chatId, storeId);

        /**
         * 4. 根据申请类型执行业务逻辑
         *
         * type:
         * 1 = 续住
         * 2 = 预约清洁
         * 3 = 换房
         * 4 = 送物
         * 5 = 开发票
         * 6 = 退房
         */
        Integer type = roomExtension.getType();

        log.info("【完结续房申请】开始处理业务逻辑，requestId={}, storeId={}, type={}, orderId={}",
                requestId, storeId, type, roomExtension.getOrderId());

        if (Objects.equals(type, 1)) {
            this.handleExtendStay(roomExtension, storeId);
        }

        if (Objects.equals(type, 3)) {
            this.handleReplaceRoom(roomExtension, storeId);
        }

        if (Objects.equals(type, 5)) {
            this.handleBill(roomExtension, storeId, updateBy);
        }

        log.info("【完结续房申请】处理完成，requestId={}, chatId={}, storeId={}, type={}",
                requestId, chatId, storeId, type);
    }

    /**
     * 处理续房申请
     *
     * @param roomExtension 续房申请
     * @param storeId       门店ID
     */
    private void handleExtendStay(RoomExtensionDO roomExtension, Long storeId) {
        Long orderId = roomExtension.getOrderId();

        if (orderId == null) {
            throw new RuntimeException("订单ID不能为空");
        }

        if (roomExtension.getExtendStayTime() == null) {
            throw new RuntimeException("续住时间不能为空");
        }

        Date now = new Date();

        /**
         * 1. 更新入住订单退房时间
         */
        LambdaUpdateWrapper<LiveOrderDO> liveOrderUpdateWrapper = new LambdaUpdateWrapper<>();
        liveOrderUpdateWrapper
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .set(LiveOrderDO::getLiveOutAt, roomExtension.getExtendStayTime())
                .set(LiveOrderDO::getUpdateTime, now);

        int liveOrderUpdated = liveOrderMapper.update(null, liveOrderUpdateWrapper);

        log.info("【续房申请】更新订单退房时间完成，storeId={}, orderId={}, extendStayTime={}, updated={}",
                storeId, orderId, roomExtension.getExtendStayTime(), liveOrderUpdated);

        if (liveOrderUpdated <= 0) {
            throw new RuntimeException("续房申请处理成功，但更新订单退房时间失败");
        }

        /**
         * 2. 发送续房成功通知消息
         *
         * 注意：
         * 这里插入的是 MessageDO，对应消息通知表。
         * 不能使用 chatRecordMapper。
         * 不能强转 Collection。
         */
        MessageDO message = new MessageDO();
        message.setType(1);
        message.setStoreId(storeId);
        message.setOrderId(roomExtension.getOrderId());
        message.setPhone(roomExtension.getSubmitPhone());
        message.setTitle("续房通知");
        message.setContent("续房成功");
        message.setCreateTime(LocalDateTime.now());
        message.setStatus(0);

        int messageInserted = messageMapper.insert(message);

        log.info("【续房申请】续房成功消息已发送，storeId={}, orderId={}, phone={}, inserted={}",
                storeId,
                roomExtension.getOrderId(),
                roomExtension.getSubmitPhone(),
                messageInserted);

        if (messageInserted <= 0) {
            throw new RuntimeException("续房成功，但通知消息发送失败");
        }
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
        message.setType(3);
        message.setStoreId(storeId);
        message.setOrderId(roomExtension.getOrderId());
        message.setPhone(roomExtension.getSubmitPhone());
        message.setTitle("换房通知");
        message.setContent("换房成功");
        message.setCreateTime(LocalDateTime.now());
        message.setStatus(0);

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

        if (roomExtension == null) {
            throw new RuntimeException("发票申请信息不能为空");
        }

        Long requestId = roomExtension.getId();
        Long billId = roomExtension.getBillId();

        log.info("【开发票申请】开始处理，requestId={}, billId={}, storeId={}, orderId={}, phone={}",
                requestId,
                billId,
                storeId,
                roomExtension.getOrderId(),
                roomExtension.getSubmitPhone());

        if (billId == null) {
            log.warn("【开发票申请】billId为空，无法更新 h_bill，requestId={}, storeId={}",
                    requestId, storeId);
            throw new RuntimeException("发票ID不能为空，无法完成开发票申请");
        }

        Date now = new Date();

        /*
         * 这里使用 MyBatis-Plus UpdateWrapper。
         *
         * 注意：
         * h_bill 表里有两个相似字段：
         *
         * 1. updateTime
         *    业务处理时间，表示什么时候开发票完成。
         *
         * 2. update_time
         *    系统更新时间。
         *
         * 因为这两个字段非常容易和 BaseDO 里的 updateTime 混淆，
         * 所以这里使用数据库字段名写法，避免 Lambda 字段映射错乱。
         */
        UpdateWrapper<BillDO> billUpdateWrapper = new UpdateWrapper<>();
        billUpdateWrapper
                .eq("id", billId)
                .eq("store_id", storeId)
                .eq("deleted", false)
                .eq("status", 0)
                .set("status", 1)
                .set("updateTime", now)
                .set("update_time", now)
                .set("updater", updateBy);

        int billUpdated = billMapper.update(null, billUpdateWrapper);

        log.info("【开发票申请】更新 h_bill 完成，requestId={}, billId={}, storeId={}, updated={}",
                requestId, billId, storeId, billUpdated);

        if (billUpdated <= 0) {
            log.warn("【开发票申请】更新 h_bill 失败，可能发票不存在、门店不匹配、已删除或状态不是申请中，requestId={}, billId={}, storeId={}",
                    requestId, billId, storeId);

            throw new RuntimeException("发票申请处理失败，发票不存在或已处理");
        }

        /*
         * 给小程序发送发票处理成功通知。
         * 如果小程序消息通知列表使用 MessageDO，这里保留。
         */
        MessageDO message = new MessageDO();
        message.setType(5);
        message.setStoreId(storeId);
        message.setOrderId(roomExtension.getOrderId());
        message.setPhone(roomExtension.getSubmitPhone());
        message.setTitle("发票通知");
        message.setContent("发票已开具");
        message.setCreateTime(LocalDateTime.now());
        message.setStatus(0);

        int messageInserted = messageMapper.insert(message);

        log.info("【开发票申请】发票成功通知已发送，storeId={}, orderId={}, phone={}, inserted={}",
                storeId,
                roomExtension.getOrderId(),
                roomExtension.getSubmitPhone(),
                messageInserted);

        if (messageInserted <= 0) {
            throw new RuntimeException("发票状态已更新，但通知消息发送失败");
        }

        log.info("【开发票申请】处理完成，requestId={}, billId={}, storeId={}",
                requestId, billId, storeId);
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

        Long requestId = dto.getRequestId();
        Long chatId = dto.getChatId();
        Long storeId = dto.getStoreId();

        // 1. 更改续房申请状态
        this.approveRequest(requestId, storeId);

        // 2. 更改消息表状态
        this.markMessageAsRead(chatId, storeId);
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
     * 更新续房申请为已完结
     *
     * @param requestId 续房申请ID
     * @param storeId 门店ID
     */
    private void approveRequest(Long requestId, Long storeId) {
        String currentUser = SecurityFrameworkUtils.getLoginUserDisplayName();
        Date now = new Date();

        LambdaUpdateWrapper<RoomExtensionDO> updateWrapper = Wrappers.lambdaUpdate(RoomExtensionDO.class)
                .eq(RoomExtensionDO::getId, requestId)
                .eq(RoomExtensionDO::getStoreId, storeId)
                .set(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_APPROVED)
                .set(RoomExtensionDO::getUpdateBy, currentUser)
                .set(RoomExtensionDO::getUpdateTime, now);

        int rows = roomExtensionMapper.update(null, updateWrapper);

        if (rows <= 0) {
            throw exception(ROOM_EXTENSION_APPROVE_REQUEST_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }
    }

    /**
     * 更新聊天消息为已读 / 已处理
     *
     * @param messageId 消息ID
     * @param storeId 门店ID
     */
    private void markMessageAsRead(Long messageId, Long storeId) {
        String currentUser = SecurityFrameworkUtils.getLoginUserDisplayName();
        Date now = new Date();

        LambdaUpdateWrapper<ChatRecordDO> updateWrapper = Wrappers.lambdaUpdate(ChatRecordDO.class)
                .eq(ChatRecordDO::getId, messageId)
                .eq(ChatRecordDO::getStoreId, storeId)
                .set(ChatRecordDO::getStatus, CHAT_RECORD_STATUS_READ)
                .set(ChatRecordDO::getUpdater, currentUser)
                .set(ChatRecordDO::getUpdateTime, now);

        int rows = chatRecordMapper.update(null, updateWrapper);

        if (rows <= 0) {
            throw exception(ROOM_EXTENSION_APPROVE_CHAT_NOT_EXISTS_OR_STORE_NOT_MATCH);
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

        // 3. 构建拒绝记录 params JSON
        Date now = new Date();
        String currentUser = SecurityFrameworkUtils.getLoginUserDisplayName();
        String paramsJson = this.buildRejectParamsJson(reason, now);

        // 4. 更新续房申请状态为已拒绝
        this.updateRoomExtensionRejected(requestId, storeId, currentUser, now, paramsJson);

        // 5. 更新原聊天消息为已读 / 已处理
        this.markMessageAsRead(chatId, storeId, currentUser, now);

        // 6. 插入一条拒绝原因消息
        this.insertRejectChatRecord(extension, storeId, reason, currentUser, now);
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
        );

        if (extension == null) {
            throw exception(ROOM_EXTENSION_REJECT_REQUEST_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }

        return extension;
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
                // 如果你只允许待处理状态才能拒绝，可以打开下面这一行
                // .eq(RoomExtensionDO::getStatus, 0)
                .set(RoomExtensionDO::getStatus, ROOM_EXTENSION_STATUS_REJECTED)
                .set(RoomExtensionDO::getUpdateBy, currentUser)
                .set(RoomExtensionDO::getUpdateTime, now)
                // 注意：这里要求 RoomExtensionDO 里面有 params 字段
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
        LambdaUpdateWrapper<ChatRecordDO> updateWrapper = Wrappers.lambdaUpdate(ChatRecordDO.class)
                .eq(ChatRecordDO::getId, messageId)
                .eq(ChatRecordDO::getStoreId, storeId)
                .set(ChatRecordDO::getStatus, CHAT_RECORD_STATUS_READ)
                .set(ChatRecordDO::getUpdater, currentUser)
                .set(ChatRecordDO::getUpdateTime, now);

        int rows = chatRecordMapper.update(null, updateWrapper);

        if (rows <= 0) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }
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

        record.setText(reason);
        record.setType(CHAT_RECORD_TYPE_FRONT_DESK);
        record.setStatus(CHAT_RECORD_STATUS_UNREAD);
        record.setPhone(extension.getSubmitPhone());
        record.setOrderId(extension.getOrderId());
        record.setRequestId(extension.getId());

        // 关键：新插入的拒绝消息也必须带 storeId
        record.setStoreId(storeId);

        record.setMessageType(CHAT_MESSAGE_TYPE_TEXT);
        record.setCreator(currentUser);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdater(currentUser);
        record.setUpdateTime(LocalDateTime.now());

        int rows = chatRecordMapper.insert(record);

        if (rows <= 0) {
            throw exception(ROOM_EXTENSION_REJECT_CHAT_INSERT_FAILED);
        }
    }


}