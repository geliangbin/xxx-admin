package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxUserBindPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface WxUserBindMapper extends BaseMapperX<WxUserBindDO> {

    default PageResult<WxUserBindDO> selectPage(WxUserBindPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<WxUserBindDO>()
                .eqIfPresent(WxUserBindDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(WxUserBindDO::getUserId, reqVO.getUserId())
                .eqIfPresent(WxUserBindDO::getPhone, reqVO.getPhone())
                .eqIfPresent(WxUserBindDO::getOpenid, reqVO.getOpenid())
                .eqIfPresent(WxUserBindDO::getSubscribeStatus, reqVO.getSubscribeStatus())
                .eqIfPresent(WxUserBindDO::getBindStatus, reqVO.getBindStatus())
                .betweenIfPresent(WxUserBindDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(WxUserBindDO::getId));
    }

    default WxUserBindDO selectByOpenidAndStoreId(String openid, Long storeId) {
        if (openid == null || openid.trim().isEmpty() || storeId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getOpenid, openid.trim())
                .eq(WxUserBindDO::getStoreId, storeId)
                .eq(WxUserBindDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default List<WxUserBindDO> selectActiveByStoreAndPhone(Long storeId, String phone) {
        return selectList(new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getStoreId, storeId)
                .eq(phone != null && !phone.trim().isEmpty(), WxUserBindDO::getPhone, phone == null ? null : phone.trim())
                .eq(WxUserBindDO::getSubscribeStatus, 1)
                .eq(WxUserBindDO::getBindStatus, 1)
                .eq(WxUserBindDO::getDeleted, false)
                .orderByDesc(WxUserBindDO::getId));
    }
}
