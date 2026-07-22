package com.nexloko.lkl.module.hotel.service.app.chatrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.app.chatrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 送物聊天记录 Service 接口
 *
 * storeId 统一规则：
 *
 * 1. 有 VO 的方法：
 *    - storeId 从 VO 中获取
 *    - 方法参数不再额外传 storeId
 *
 * 2. 没有 VO 的方法：
 *    - 必须显式增加 storeId 参数
 *
 * 3. 查询、详情、删除、批量删除、标记已读、重新推送等操作：
 *    - 必须使用 id + storeId
 *    - 必须避免跨门店查询、修改、删除数据
 *
 * 4. ChatRecordDO 类型的方法：
 *    - 虽然 DO 里通常也有 storeId
 *    - 但为了调用链清晰，仍然建议显式传 storeId
 *
 * @author 耐克斯
 */
public interface AppChatRecordService {

    /**
     * 创建送物聊天记录
     *
     * storeId 已经在 ChatRecordSaveReqVO 中
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createChatRecord(@Valid ChatRecordSaveReqVO createReqVO);

    /**
     * 更新送物聊天记录
     *
     * storeId 已经在 ChatRecordSaveReqVO 中
     *
     * @param updateReqVO 更新信息
     */
    void updateChatRecord(@Valid ChatRecordSaveReqVO updateReqVO);

    /**
     * 删除送物聊天记录
     *
     * 必须使用 id + storeId 删除，避免跨门店误删
     *
     * @param id 编号
     * @param storeId 门店ID
     */
    void deleteChatRecord(@NotNull(message = "聊天记录ID不能为空") Long id,
                          @NotNull(message = "门店ID不能为空") Long storeId);

    /**
     * 批量删除送物聊天记录
     *
     * 必须使用 ids + storeId 删除，避免跨门店误删
     *
     * @param ids 编号列表
     * @param storeId 门店ID
     */
    void deleteChatRecordListByIds(@NotEmpty(message = "聊天记录ID列表不能为空") List<Long> ids,
                                   @NotNull(message = "门店ID不能为空") Long storeId);

    /**
     * 获得送物聊天记录
     *
     * 必须使用 id + storeId 查询，避免跨门店查看数据
     *
     * @param id 编号
     * @param storeId 门店ID
     * @return 送物聊天记录
     */
    ChatRecordDO getChatRecord(@NotNull(message = "聊天记录ID不能为空") Long id,
                               @NotNull(message = "门店ID不能为空") Long storeId);

    /**
     * 获得送物聊天记录分页
     *
     * storeId 已经在 ChatRecordPageReqVO 中
     *
     * @param pageReqVO 分页查询
     * @return 送物聊天记录分页
     */
    PageResult<ChatRecordDO> getChatRecordPage(@Valid ChatRecordPageReqVO pageReqVO);

    /**
     * 获取当前门店下客户发送的未读消息总数
     *
     * @param storeId 门店ID
     * @return 未读消息数量
     */
    Integer getUnreadCount(@NotNull(message = "门店ID不能为空") Long storeId);

    /**
     * 获取客流未读数和工单未读数
     *
     * @param storeId 门店ID
     * @return 未读消息数量统计
     */
    UnreadCountRespVO getUnreadCountTotal(@NotNull(message = "门店ID不能为空") Long storeId);

    /**
     * 获取待处理消息列表
     *
     * @param reqVO 查询参数
     * @return 待处理消息列表
     */
    List<ChatRecordChatRespVO> getPendingRequests(ChatPendingReqVO reqVO);

    /**
     /**
     * 单条消息标记为已读
     *
     * @param id 消息 ID
     * @param storeId 门店 ID
     */
    void markMessageAsRead(Long id, Long storeId);

    /**
     * 按手机号统计会话信息，包含消息总数和未读数量
     *
     * storeId 已经在 ChatSessionReqVO 中
     *
     * @param reqVO 查询条件
     * @return 会话统计列表
     */
    List<AppChatPhoneStatRespVO> statChatByPhoneWithUnread(@Valid AppChatSessionReqVO reqVO);

    /**
     * 获取会话列表，按手机号聚合
     *
     * storeId 已经在 ChatSessionReqVO 中
     *
     * @param reqVO 查询条件
     * @return 会话列表
     */
    List<AppChatPhoneStatRespVO> getSessions(@Valid AppChatSessionReqVO reqVO);

    PageResult<AppChatPhoneStatRespVO> getSessionsPage(@Valid AppChatSessionReqVO reqVO);

    /**
     * 分页查询指定手机号的聊天消息记录
     *
     * storeId 已经在 ChatMessagePageReqVO 中
     *
     * @param reqVO 查询条件
     * @return 聊天消息分页结果
     */
    PageResult<ChatRecordChatRespVO> getChatMessagesPage(@Valid ChatMessagePageReqVO reqVO);

    /**
     * 按条件批量标记消息为已读
     *
     * storeId 已经在 ChatMarkReadReqVO 中
     *
     * @param reqVO 已读条件
     * @return 本次更新为已读的消息数量
     */
    Integer markMessagesAsRead(@Valid ChatMarkReadReqVO reqVO);

    /**
     * 前台发送消息给客户，并保存聊天记录
     *
     * storeId 已经在 ChatSendReqVO 中
     *
     * @param reqVO 发送消息参数
     * @return 新生成的聊天记录ID
     */
    Long sendStaffMessage(@Valid ChatSendReqVO reqVO);

    /**
     * 客户发送消息后，保存聊天记录并推送给酒店前台
     *
     * 虽然 ChatRecordDO 中通常包含 storeId，
     * 但这里显式传 storeId，保证调用链清晰。
     *
     * @param record 聊天记录
     * @param storeId 门店ID
     */
    void saveGuestMessage(@Valid ChatRecordDO record,
                          @NotNull(message = "门店ID不能为空") Long storeId);

    /**
     * 根据聊天记录ID重新获取消息，并推送给酒店前台
     *
     * 必须使用 id + storeId 查询，避免跨门店重新推送错误消息
     *
     * @param id 聊天记录ID
     * @param storeId 门店ID
     */
    void getGuestMessage(@NotNull(message = "聊天记录ID不能为空") Long id,
                         @NotNull(message = "门店ID不能为空") Long storeId);


    /**
     * 保存客人消息
     *
     * @param record 聊天记录
     */
    void saveGuestMessage(ChatRecordDO record);



    /**
     * 根据聊天记录 ID + 门店 ID 查询客人消息
     *
     * @param id 聊天记录 ID
     * @param storeId 门店 ID
     * @return 聊天记录
     */
    ChatRecordDO getGuestMessageExt(Long id, Long storeId);


}