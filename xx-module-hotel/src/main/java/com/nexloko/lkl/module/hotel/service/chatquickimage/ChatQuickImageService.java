package com.nexloko.lkl.module.hotel.service.chatquickimage;

import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatquickimage.ChatQuickImageDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 酒店客服快捷图片 Service
 */
public interface ChatQuickImageService {

    Long createQuickImage(@Valid ChatQuickImageSaveReqVO reqVO);

    void updateQuickImage(@Valid ChatQuickImageSaveReqVO reqVO);

    void deleteQuickImage(Long id, Long storeId);

    ChatQuickImageDO getQuickImage(Long id, Long storeId);

    List<ChatQuickImageDO> getQuickImageList(@Valid ChatQuickImageListReqVO reqVO);
}
