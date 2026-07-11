package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxUserBindPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collections;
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

    /**
     * 一个微信用户在同一个门店只能存在一条有效业务绑定。
     */
    default WxUserBindDO selectByOpenidAndStoreId(String openid, Long storeId) {
        if (openid == null || openid.trim().isEmpty() || storeId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getOpenid, openid.trim())
                .eq(WxUserBindDO::getStoreId, storeId)
                .eq(WxUserBindDO::getDeleted, false)
                .orderByDesc(WxUserBindDO::getId)
                .last("LIMIT 1"));
    }

    /**
     * 查询同一个 OpenID 的全部门店绑定。
     *
     * <p>关注/取消关注是公众号用户级状态，不是门店级状态。因此收到关注或取消关注事件时，
     * 必须一次性更新该 OpenID 在所有门店下的记录。</p>
     */
    default List<WxUserBindDO> selectListByOpenid(String openid) {
        if (openid == null || openid.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getOpenid, openid.trim())
                .eq(WxUserBindDO::getDeleted, false)
                .orderByDesc(WxUserBindDO::getId));
    }

    default List<WxUserBindDO> selectListByUserId(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getUserId, userId)
                .eq(WxUserBindDO::getDeleted, false)
                .orderByDesc(WxUserBindDO::getId));
    }

    default List<WxUserBindDO> selectListByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getPhone, phone.trim())
                .eq(WxUserBindDO::getDeleted, false)
                .orderByDesc(WxUserBindDO::getId));
    }

    /**
     * 根据门店和接收人查找可推送的公众号绑定。
     *
     * <p>优先保留 userId 维度，同时兼容历史上只按手机号建立的记录。手机号变化后，
     * 只要 receiver.userId 与绑定 userId 一致，仍然不会漏发。</p>
     */
    default List<WxUserBindDO> selectActiveByStoreAndReceiver(Long storeId, Long userId, String phone) {
        if (storeId == null) {
            return Collections.emptyList();
        }
        String cleanedPhone = phone == null ? null : phone.trim();
        LambdaQueryWrapper<WxUserBindDO> wrapper = new LambdaQueryWrapper<WxUserBindDO>()
                .eq(WxUserBindDO::getStoreId, storeId)
                .eq(WxUserBindDO::getSubscribeStatus, 1)
                .eq(WxUserBindDO::getBindStatus, 1)
                .eq(WxUserBindDO::getDeleted, false);
        if (userId != null && cleanedPhone != null && !cleanedPhone.isEmpty()) {
            wrapper.and(item -> item.eq(WxUserBindDO::getUserId, userId)
                    .or()
                    .eq(WxUserBindDO::getPhone, cleanedPhone));
        } else if (userId != null) {
            wrapper.eq(WxUserBindDO::getUserId, userId);
        } else if (cleanedPhone != null && !cleanedPhone.isEmpty()) {
            wrapper.eq(WxUserBindDO::getPhone, cleanedPhone);
        } else {
            return Collections.emptyList();
        }
        return selectList(wrapper.orderByDesc(WxUserBindDO::getId));
    }

    /**
     * 兼容旧调用。
     */
    default List<WxUserBindDO> selectActiveByStoreAndPhone(Long storeId, String phone) {
        return selectActiveByStoreAndReceiver(storeId, null, phone);
    }

    default int updateSubscribeStatusByOpenid(String openid, Integer subscribeStatus, LocalDateTime unsubscribeTime) {
        if (openid == null || openid.trim().isEmpty()) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<WxUserBindDO>()
                .set(WxUserBindDO::getSubscribeStatus, subscribeStatus)
                .set(WxUserBindDO::getUnsubscribeTime, unsubscribeTime)
                .eq(WxUserBindDO::getOpenid, openid.trim())
                .eq(WxUserBindDO::getDeleted, false));
    }


    /**
     * 同一个后台人员/手机号只保留当前 OpenID 为有效绑定。
     *
     * <p>用户更换微信号或历史脏数据产生多个 OpenID 时，新扫码的微信成为当前接收账号，
     * 旧 OpenID 记录保留用于审计，但 bind_status 置为 0，防止同一人员收到多份通知。</p>
     */
    default int disableOtherOpenids(Long userId, String phone, String currentOpenid) {
        if ((userId == null && (phone == null || phone.trim().isEmpty()))
                || currentOpenid == null || currentOpenid.trim().isEmpty()) {
            return 0;
        }
        String cleanedPhone = phone == null ? null : phone.trim();
        LambdaUpdateWrapper<WxUserBindDO> wrapper = new LambdaUpdateWrapper<WxUserBindDO>()
                .set(WxUserBindDO::getBindStatus, 0)
                .ne(WxUserBindDO::getOpenid, currentOpenid.trim())
                .eq(WxUserBindDO::getBindStatus, 1)
                .eq(WxUserBindDO::getDeleted, false);
        wrapper.and(item -> {
            boolean hasUser = userId != null;
            if (hasUser) {
                item.eq(WxUserBindDO::getUserId, userId);
            }
            if (cleanedPhone != null && !cleanedPhone.isEmpty()) {
                if (hasUser) {
                    item.or();
                }
                item.eq(WxUserBindDO::getPhone, cleanedPhone);
            }
        });
        return update(null, wrapper);
    }

    /**
     * 用户门店权限被收回后，将该 OpenID 不再属于授权集合的门店绑定置为未绑定。
     * 按 OpenID 全量处理而不是按 userId 处理，避免手机号对应的后台账号发生迁移后遗留旧账号有效绑定。
     * 记录不物理删除，方便审计和以后重新授权时恢复。
     */
    default int disableOutsideStores(String openid, List<Long> validStoreIds) {
        if (openid == null || openid.trim().isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<WxUserBindDO> wrapper = new LambdaUpdateWrapper<WxUserBindDO>()
                .set(WxUserBindDO::getBindStatus, 0)
                .eq(WxUserBindDO::getOpenid, openid.trim())
                .eq(WxUserBindDO::getDeleted, false);
        if (validStoreIds != null && !validStoreIds.isEmpty()) {
            wrapper.notIn(WxUserBindDO::getStoreId, validStoreIds);
        }
        return update(null, wrapper);
    }
}
