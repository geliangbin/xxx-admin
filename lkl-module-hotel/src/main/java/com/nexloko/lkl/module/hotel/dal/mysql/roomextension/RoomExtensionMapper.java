package com.nexloko.lkl.module.hotel.dal.mysql.roomextension;

import java.time.LocalDateTime;
import java.util.*;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderContinueStayContextRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.*;
import org.springframework.util.StringUtils;

/**
 * 续房 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface RoomExtensionMapper extends BaseMapperX<RoomExtensionDO> {


    default int approveContinueStayWorkOrder(Long storeId,
                                             Long workOrderId,
                                             Long orderId,
                                             Long roomId,
                                             LocalDateTime extendStayTime,
                                             String remark,
                                             String operator,
                                             LocalDateTime now) {

        return update(null, new LambdaUpdateWrapper<RoomExtensionDO>()
                .set(RoomExtensionDO::getStatus, 1)
                // endTime 是申请时的原离店时间，不能在审核时覆盖；目标时间只写 extendStayTime。
                .set(RoomExtensionDO::getExtendStayTime, extendStayTime)
                .set(RoomExtensionDO::getRemark, remark)
                // updateBy 是页面展示的“处理人”，updater 是通用审计字段，两者同时维护。
                .set(RoomExtensionDO::getUpdateBy, operator)
                .set(RoomExtensionDO::getUpdater, operator)
                .set(RoomExtensionDO::getUpdateTime, now)
                .eq(RoomExtensionDO::getId, workOrderId)
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getOrderId, orderId)
                .eq(RoomExtensionDO::getRoomId, roomId)
                .eq(RoomExtensionDO::getType, 1)
                .eq(RoomExtensionDO::getDeleted, false));
    }


    default PageResult<RoomExtensionDO> selectPage(RoomExtensionPageReqVO reqVO) {

        LambdaQueryWrapperX<RoomExtensionDO> wrapper =
                new LambdaQueryWrapperX<RoomExtensionDO>()
                        .eqIfPresent(RoomExtensionDO::getType,
                                Boolean.TRUE.equals(reqVO.getOtherOnly())
                                        ? null : reqVO.getType())
                        .eqIfPresent(RoomExtensionDO::getStoreId, reqVO.getStoreId())
                        .eqIfPresent(RoomExtensionDO::getOrderId, reqVO.getOrderId())
                        .eqIfPresent(RoomExtensionDO::getRoomId, reqVO.getRoomId())
                        .eqIfPresent(RoomExtensionDO::getSubmitPhone, reqVO.getSubmitPhone())
                        .betweenIfPresent(RoomExtensionDO::getBeginTime, reqVO.getBeginTime())
                        .betweenIfPresent(RoomExtensionDO::getEndTime, reqVO.getEndTime())
                        .betweenIfPresent(RoomExtensionDO::getExtendStayTime, reqVO.getExtendStayTime())
                        .eqIfPresent(RoomExtensionDO::getRemark, reqVO.getRemark())
                        .betweenIfPresent(RoomExtensionDO::getCreateTime, reqVO.getCreateTime())
                        .eqIfPresent(RoomExtensionDO::getStatus, reqVO.getStatus())
                        .eqIfPresent(RoomExtensionDO::getUpdateBy, reqVO.getUpdateBy())
                        .eqIfPresent(RoomExtensionDO::getReason, reqVO.getReason())
                        .eqIfPresent(RoomExtensionDO::getArguments, reqVO.getArguments())
                        .eqIfPresent(RoomExtensionDO::getBillId, reqVO.getBillId());

        // 仅查询其他类型
        if (Boolean.TRUE.equals(reqVO.getOtherOnly())) {
            wrapper.and(w -> w
                    .isNull(RoomExtensionDO::getType)
                    .or()
                    .notIn(RoomExtensionDO::getType, 1, 2, 3, 4, 5, 6));
        }

        // 按 ID 倒序排列
        wrapper.orderByDesc(RoomExtensionDO::getId);

        return selectPage(reqVO, wrapper);
    }
    /**
     * 查询续住工单上下文（MPJ 联表）
     */
    default LiveOrderContinueStayContextRespVO selectContinueStayWorkOrderContext(Long workOrderId) {
        MPJLambdaWrapper<RoomExtensionDO> wrapper = new MPJLambdaWrapper<RoomExtensionDO>()
                .selectAs(RoomExtensionDO::getId, LiveOrderContinueStayContextRespVO::getWorkOrderId)
                .selectAs(RoomExtensionDO::getOrderId, LiveOrderContinueStayContextRespVO::getWorkOrderOrderId)
                .selectAs(RoomExtensionDO::getRoomId, LiveOrderContinueStayContextRespVO::getWorkOrderRoomId)
                .selectAs(RoomExtensionDO::getStoreId, LiveOrderContinueStayContextRespVO::getStoreId)
                .selectAs(RoomExtensionDO::getStatus, LiveOrderContinueStayContextRespVO::getWorkOrderStatus)
                .selectAs(RoomExtensionDO::getSubmitPhone, LiveOrderContinueStayContextRespVO::getSubmitPhone)

                .selectAs(LiveOrderDO::getId, LiveOrderContinueStayContextRespVO::getOrderId)
                .selectAs(LiveOrderDO::getStoreId, LiveOrderContinueStayContextRespVO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, LiveOrderContinueStayContextRespVO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, LiveOrderContinueStayContextRespVO::getOrderStatus)
                .selectAs(LiveOrderDO::getLiveOutAt, LiveOrderContinueStayContextRespVO::getLiveOutAt)

                .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, RoomExtensionDO::getOrderId)
                .eq(RoomExtensionDO::getId, workOrderId)
                .eq(RoomExtensionDO::getType, 1)
                .eq(RoomExtensionDO::getDeleted, false)
                .eq(LiveOrderDO::getDeleted, false);

        return this.selectJoinOne(LiveOrderContinueStayContextRespVO.class, wrapper);
    }

    /**
     * 审核通过续住工单
     */
    default int approveContinueStayWorkOrder(Long workOrderId,
                                             Long orderId,
                                             Long roomId,
                                             LocalDateTime extendStayTime,
                                             String remark,
                                             String updateBy,
                                             LocalDateTime updateTime) {

        LambdaUpdateWrapper<RoomExtensionDO> updateWrapper = Wrappers.lambdaUpdate(RoomExtensionDO.class)
                .set(RoomExtensionDO::getStatus, 1)
                .set(RoomExtensionDO::getExtendStayTime, extendStayTime)
                .set(RoomExtensionDO::getUpdateBy, updateBy)
                .set(RoomExtensionDO::getUpdateTime, updateTime)
                .eq(RoomExtensionDO::getId, workOrderId)
                .eq(RoomExtensionDO::getOrderId, orderId)
                .eq(RoomExtensionDO::getRoomId, roomId);

        if (StringUtils.hasText(remark)) {
            updateWrapper.set(RoomExtensionDO::getRemark, remark.trim());
        }

        return this.update(null, updateWrapper);
    }

    /**
     * 查询续住工单上下文
     *
     * 注意：
     * h_room_extension.hotel_id 在当前业务里等价于 storeId。
     */
    default LiveOrderContinueStayContextRespVO selectContinueStayWorkOrderContext(Long storeId,
                                                                                  Long workOrderId,
                                                                                  Long orderId,
                                                                                  Long roomId) {
        return selectJoinOne(LiveOrderContinueStayContextRespVO.class,
                new MPJLambdaWrapper<RoomExtensionDO>()
                        .selectAs(RoomExtensionDO::getId, LiveOrderContinueStayContextRespVO::getWorkOrderId)
                        .selectAs(RoomExtensionDO::getStoreId, LiveOrderContinueStayContextRespVO::getStoreId)
                        .selectAs(RoomExtensionDO::getOrderId, LiveOrderContinueStayContextRespVO::getOrderId)
                        .selectAs(RoomExtensionDO::getRoomId, LiveOrderContinueStayContextRespVO::getRoomId)

//                        // 如果 RoomExtensionDO 有 phone / requestId / deptId 等字段，可以继续映射
//                        .selectAs(RoomExtensionDO::getPhone, LiveOrderContinueStayContextRespVO::getPhone)
//                        .selectAs(RoomExtensionDO::getRequestId, LiveOrderContinueStayContextRespVO::getRequestId)
//                        .selectAs(RoomExtensionDO::getDeptId, LiveOrderContinueStayContextRespVO::getDeptId)

                        .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, RoomExtensionDO::getOrderId)

                        .eq(RoomExtensionDO::getId, workOrderId)
                        .eq(RoomExtensionDO::getStoreId, storeId)
                        .eq(RoomExtensionDO::getOrderId, orderId)
                        .eq(RoomExtensionDO::getRoomId, roomId)
                        .eq(RoomExtensionDO::getType, 1)
                        .eq(RoomExtensionDO::getDeleted, false)

                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getRoomId, roomId)
                        .eq(LiveOrderDO::getDeleted, false)

                        .last("LIMIT 1"));
    }

}