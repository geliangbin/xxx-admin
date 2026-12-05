package com.nexloko.lkl.module.hotel.service.message;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.message.vo.MessagePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.message.vo.MessageSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.module.hotel.dal.mysql.message.MessageMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 消息列 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class MessageServiceImpl implements MessageService {

    @Resource
    private MessageMapper messageMapper;

    /**
     * 新增消息
     *
     * @param createReqVO 新增请求参数
     * @return 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createMessage(MessageSaveReqVO createReqVO) {
        // 1. 基础参数校验
        validateCreateParam(createReqVO);

        // 2. 转换对象
        MessageDO message = BeanUtils.toBean(createReqVO, MessageDO.class);

        // 3. 插入
        messageMapper.insert(message);

        // 4. 返回主键
        return message.getId();
    }

    /**
     * 修改消息
     *
     * @param updateReqVO 修改请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateMessage(MessageSaveReqVO updateReqVO) {
        // 1. 基础参数校验
        validateUpdateParam(updateReqVO);

        // 2. 校验记录是否存在
        validateMessageExists(updateReqVO.getId());

        // 3. 转换对象
        MessageDO updateObj = BeanUtils.toBean(updateReqVO, MessageDO.class);

        // 4. 更新
        messageMapper.updateById(updateObj);
    }

    /**
     * 删除单条消息
     *
     * @param id 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long id) {
        // 1. 校验ID
        validateId(id);

        // 2. 校验是否存在
        validateMessageExists(id);

        // 3. 删除
        messageMapper.deleteById(id);
    }

    /**
     * 批量删除消息
     *
     * @param ids 主键ID列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessageListByIds(List<Long> ids) {
        // 1. 校验ID列表
        List<Long> validIds = validateIds(ids);

        // 2. 逐个校验是否存在
        for (Long id : validIds) {
            validateMessageExists(id);
        }

        // 3. 批量删除
        messageMapper.deleteByIds(validIds);
    }

    /**
     * 查询消息详情
     *
     * @param id 主键ID
     * @return 消息详情
     */
    @Override
    public MessageDO getMessage(Long id) {
        validateId(id);
        return messageMapper.selectById(id);
    }

    /**
     * 分页查询消息
     *
     * @param pageReqVO 分页参数
     * @return 分页结果
     */
    @Override
    public PageResult<MessageDO> getMessagePage(MessagePageReqVO pageReqVO) {
        validatePageParam(pageReqVO);
        return messageMapper.selectPage(pageReqVO);
    }

    /**
     * 校验消息是否存在
     *
     * @param id 主键ID
     */
    private void validateMessageExists(Long id) {
        if (messageMapper.selectById(id) == null) {
            throw exception(MESSAGE_NOT_EXISTS);
        }
    }

    /**
     * 校验新增参数
     *
     * @param reqVO 请求参数
     */
    private void validateCreateParam(MessageSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(MESSAGE_PARAM_REQUIRED);
        }

        // 这里可以继续补充业务字段校验，例如：
        // if (reqVO.getOrderId() == null) {
        //     throw exception(MESSAGE_ORDER_ID_REQUIRED);
        // }
        // if (reqVO.getSenderId() == null) {
        //     throw exception(MESSAGE_SENDER_ID_REQUIRED);
        // }
        // if (!hasText(reqVO.getContent())) {
        //     throw exception(MESSAGE_CONTENT_REQUIRED);
        // }
    }

    /**
     * 校验修改参数
     *
     * @param reqVO 请求参数
     */
    private void validateUpdateParam(MessageSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(MESSAGE_PARAM_REQUIRED);
        }
        if (reqVO.getId() == null) {
            throw exception(MESSAGE_ID_REQUIRED);
        }

        // 这里也可以继续补充业务字段校验
        // if (!hasText(reqVO.getContent())) {
        //     throw exception(MESSAGE_CONTENT_REQUIRED);
        // }
    }

    /**
     * 校验单个ID
     *
     * @param id 主键ID
     */
    private void validateId(Long id) {
        if (id == null) {
            throw exception(MESSAGE_ID_REQUIRED);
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
            throw exception(MESSAGE_IDS_REQUIRED);
        }

        List<Long> validIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(validIds)) {
            throw exception(MESSAGE_IDS_REQUIRED);
        }

        return validIds;
    }

    /**
     * 校验分页参数
     *
     * @param pageReqVO 分页参数
     */
    private void validatePageParam(MessagePageReqVO pageReqVO) {
        if (pageReqVO == null) {
            throw exception(MESSAGE_PARAM_REQUIRED);
        }
        if (pageReqVO.getPageNo() == null || pageReqVO.getPageNo() <= 0) {
            throw exception(MESSAGE_PAGE_NO_INVALID);
        }
        if (pageReqVO.getPageSize() == null || pageReqVO.getPageSize() <= 0) {
            throw exception(MESSAGE_PAGE_SIZE_INVALID);
        }
    }

    /**
     * 判断字符串是否有文本内容
     *
     * @param str 字符串
     * @return 是否有值
     */
    private boolean hasText(String str) {
        return str != null && !str.trim().isEmpty();
    }
}