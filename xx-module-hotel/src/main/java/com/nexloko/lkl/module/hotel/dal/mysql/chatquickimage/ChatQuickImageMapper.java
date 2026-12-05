package com.nexloko.lkl.module.hotel.dal.mysql.chatquickimage;

import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.chatquickimage.vo.ChatQuickImageListReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatquickimage.ChatQuickImageDO;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 酒店客服快捷图片 Mapper
 */
@Mapper
public interface ChatQuickImageMapper extends BaseMapperX<ChatQuickImageDO> {

    default List<ChatQuickImageDO> selectListByReqVO(ChatQuickImageListReqVO reqVO) {
        LambdaQueryWrapperX<ChatQuickImageDO> wrapper = new LambdaQueryWrapperX<ChatQuickImageDO>()
                .eq(ChatQuickImageDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ChatQuickImageDO::getImageType, reqVO.getImageType())
                .eqIfPresent(ChatQuickImageDO::getStatus, reqVO.getStatus());

        if (StringUtils.hasText(reqVO.getKeyword())) {
            String keyword = reqVO.getKeyword().trim();
            wrapper.and(w -> w
                    .like(ChatQuickImageDO::getName, keyword)
                    .or()
                    .like(ChatQuickImageDO::getFileName, keyword)
                    .or()
                    .like(ChatQuickImageDO::getRemark, keyword)
            );
        }

        wrapper.orderByAsc(ChatQuickImageDO::getSort)
                .orderByDesc(ChatQuickImageDO::getId);
        return selectList(wrapper);
    }
}
