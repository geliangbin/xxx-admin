package com.nexloko.lkl.module.hotel.service.chatquickimage;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatquickimage.ChatQuickImageDO;
import com.nexloko.lkl.module.hotel.dal.mysql.chatquickimage.ChatQuickImageMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 酒店客服快捷图片 Service 实现类
 */
@Service
@Validated
public class ChatQuickImageServiceImpl implements ChatQuickImageService {

    /** 启用 */
    private static final int STATUS_ENABLE = 0;

    @Resource
    private ChatQuickImageMapper chatQuickImageMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createQuickImage(ChatQuickImageSaveReqVO reqVO) {
        validateSaveReqVO(reqVO, false);
        validateNameUnique(reqVO.getStoreId(), reqVO.getName(), null);

        ChatQuickImageDO image = BeanUtils.toBean(reqVO, ChatQuickImageDO.class);
        image.setName(reqVO.getName().trim());
        image.setImageType(reqVO.getImageType().trim());
        image.setImageUrl(reqVO.getImageUrl().trim());
        image.setStatus(reqVO.getStatus() == null ? STATUS_ENABLE : reqVO.getStatus());
        image.setSort(reqVO.getSort() == null ? 0 : reqVO.getSort());

        chatQuickImageMapper.insert(image);
        return image.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateQuickImage(ChatQuickImageSaveReqVO reqVO) {
        validateSaveReqVO(reqVO, true);
        validateExists(reqVO.getId(), reqVO.getStoreId());
        validateNameUnique(reqVO.getStoreId(), reqVO.getName(), reqVO.getId());

        ChatQuickImageDO image = BeanUtils.toBean(reqVO, ChatQuickImageDO.class);
        image.setName(reqVO.getName().trim());
        image.setImageType(reqVO.getImageType().trim());
        image.setImageUrl(reqVO.getImageUrl().trim());
        image.setStatus(reqVO.getStatus() == null ? STATUS_ENABLE : reqVO.getStatus());
        image.setSort(reqVO.getSort() == null ? 0 : reqVO.getSort());

        int updated = chatQuickImageMapper.update(image,
                new LambdaUpdateWrapper<ChatQuickImageDO>()
                        .eq(ChatQuickImageDO::getId, reqVO.getId())
                        .eq(ChatQuickImageDO::getStoreId, reqVO.getStoreId()));
        if (updated <= 0) {
            throw exception(CHAT_QUICK_IMAGE_NOT_EXISTS);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteQuickImage(Long id, Long storeId) {
        validateIdAndStoreId(id, storeId);
        validateExists(id, storeId);

        int deleted = chatQuickImageMapper.delete(
                new LambdaQueryWrapper<ChatQuickImageDO>()
                        .eq(ChatQuickImageDO::getId, id)
                        .eq(ChatQuickImageDO::getStoreId, storeId));
        if (deleted <= 0) {
            throw exception(CHAT_QUICK_IMAGE_NOT_EXISTS);
        }
    }

    @Override
    public ChatQuickImageDO getQuickImage(Long id, Long storeId) {
        validateIdAndStoreId(id, storeId);
        ChatQuickImageDO image = chatQuickImageMapper.selectOne(
                new LambdaQueryWrapper<ChatQuickImageDO>()
                        .eq(ChatQuickImageDO::getId, id)
                        .eq(ChatQuickImageDO::getStoreId, storeId));
        if (image == null) {
            throw exception(CHAT_QUICK_IMAGE_NOT_EXISTS);
        }
        return image;
    }

    @Override
    public List<ChatQuickImageDO> getQuickImageList(ChatQuickImageListReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            throw exception(CHAT_RECORD_HOTEL_ID_REQUIRED);
        }
        return chatQuickImageMapper.selectListByReqVO(reqVO);
    }

    private void validateSaveReqVO(ChatQuickImageSaveReqVO reqVO, boolean requireId) {
        if (reqVO == null) {
            throw exception(CHAT_RECORD_PARAM_REQUIRED);
        }
        if (requireId && reqVO.getId() == null) {
            throw exception(CHAT_QUICK_IMAGE_ID_REQUIRED);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(CHAT_RECORD_HOTEL_ID_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getName())) {
            throw exception(CHAT_QUICK_IMAGE_NAME_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getImageType())) {
            throw exception(CHAT_QUICK_IMAGE_TYPE_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getImageUrl())) {
            throw exception(CHAT_QUICK_IMAGE_URL_REQUIRED);
        }
    }

    private void validateIdAndStoreId(Long id, Long storeId) {
        if (id == null) {
            throw exception(CHAT_QUICK_IMAGE_ID_REQUIRED);
        }
        if (storeId == null) {
            throw exception(CHAT_RECORD_HOTEL_ID_REQUIRED);
        }
    }

    private ChatQuickImageDO validateExists(Long id, Long storeId) {
        ChatQuickImageDO image = chatQuickImageMapper.selectOne(
                new LambdaQueryWrapper<ChatQuickImageDO>()
                        .eq(ChatQuickImageDO::getId, id)
                        .eq(ChatQuickImageDO::getStoreId, storeId));
        if (image == null) {
            throw exception(CHAT_QUICK_IMAGE_NOT_EXISTS);
        }
        return image;
    }

    private void validateNameUnique(Long storeId, String name, Long excludeId) {
        if (storeId == null || StrUtil.isBlank(name)) {
            return;
        }

        ChatQuickImageDO image = chatQuickImageMapper.selectOne(
                new LambdaQueryWrapper<ChatQuickImageDO>()
                        .eq(ChatQuickImageDO::getStoreId, storeId)
                        .eq(ChatQuickImageDO::getName, name.trim())
                        .ne(excludeId != null, ChatQuickImageDO::getId, excludeId)
                        .last("limit 1"));
        if (image != null) {
            throw exception(CHAT_QUICK_IMAGE_NAME_EXISTS);
        }
    }
}
