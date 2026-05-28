package com.nexloko.lkl.module.hotel.service.message;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.message.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 消息列 Service 接口
 *
 * @author 耐克斯
 */
public interface MessageService {

    /**
     * 创建消息列
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createMessage(@Valid MessageSaveReqVO createReqVO);

    /**
     * 更新消息列
     *
     * @param updateReqVO 更新信息
     */
    void updateMessage(@Valid MessageSaveReqVO updateReqVO);

    /**
     * 删除消息列
     *
     * @param id 编号
     */
    void deleteMessage(Long id);

    /**
    * 批量删除消息列
    *
    * @param ids 编号
    */
    void deleteMessageListByIds(List<Long> ids);

    /**
     * 获得消息列
     *
     * @param id 编号
     * @return 消息列
     */
    MessageDO getMessage(Long id);

    /**
     * 获得消息列分页
     *
     * @param pageReqVO 分页查询
     * @return 消息列分页
     */
    PageResult<MessageDO> getMessagePage(MessagePageReqVO pageReqVO);

}