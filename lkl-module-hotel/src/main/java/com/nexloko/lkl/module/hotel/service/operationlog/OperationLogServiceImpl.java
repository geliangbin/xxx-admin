package com.nexloko.lkl.module.hotel.service.operationlog;

import cn.hutool.core.date.DateUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.yulichang.toolkit.JoinWrappers;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.operationlog.OperationLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.operationlog.OperationLogMapper;
import com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

@Service
@Validated
public class OperationLogServiceImpl
        extends ServiceImpl<OperationLogMapper, OperationLogDO>
        implements OperationLogService {

    private static final DateTimeFormatter DATETIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private OperationLogMapper operationLogMapper;

    /**
     * 订单 Mapper
     *
     * 用于校验：
     * 当前操作日志关联的 orderId 是否属于当前 storeId。
     */
    @Resource
    private LiveOrderMapper liveOrderMapper;

    /**
     * 创建入住订单操作日志
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOperationLog(OperationLogSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_STORE_ID_REQUIRED);
        }

        Long orderId = reqVO.getOrderId();
        if (orderId == null) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_ORDER_ID_REQUIRED);
        }

        // 重点：操作日志关联的入住单，必须属于当前 storeId
        LiveOrderDO liveOrder = liveOrderMapper.selectByIdAndStoreId(orderId, storeId);
        if (liveOrder == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_NOT_EXISTS);
        }

        OperationLogDO logDO = new OperationLogDO();
        logDO.setStoreId(storeId);
        logDO.setOrderId(orderId);
        logDO.setCreator(SecurityFrameworkUtils.getLoginUsername());
        logDO.setOperatorName(SecurityFrameworkUtils.getLoginUserDisplayName());
        logDO.setOperationType(reqVO.getOperationType());
        logDO.setOperationDesc(reqVO.getOperationDesc());
        logDO.setBusinessData(reqVO.getBusinessData());

        operationLogMapper.insert(logDO);

        return logDO.getId();
    }

    /**
     * 更新入住订单操作日志
     */
    @Override
    public void updateOperationLog(OperationLogSaveReqVO updateReqVO) {
        // 校验日志存在，并且属于当前门店
        validateOperationLogExists(updateReqVO.getId(), updateReqVO.getStoreId());

        // 如果修改了 orderId，也需要校验新 orderId 是否属于当前门店
        validateOrderBelongsToStore(updateReqVO.getOrderId(), updateReqVO.getStoreId());

        OperationLogDO updateObj = BeanUtils.toBean(updateReqVO, OperationLogDO.class);
        operationLogMapper.updateById(updateObj);
    }

    /**
     * 删除入住订单操作日志
     */
    @Override
    public void deleteOperationLog(Long id, Long storeId) {
        validateOperationLogExists(id, storeId);
        operationLogMapper.deleteById(id);
    }

    /**
     * 批量删除入住订单操作日志
     */
    @Override
    public void deleteOperationLogListByIds(List<Long> ids, Long storeId) {
        validateOperationLogListExists(ids, storeId);
        operationLogMapper.deleteByIds(ids);
    }

    /**
     * 获得入住订单操作日志
     */
    @Override
    public OperationLogDO getOperationLog(Long id, Long storeId) {
        return validateOperationLogExists(id, storeId);
    }

//    @Override
//    public PageResult<OperationLogPageRespVO> getOperationLogPage(OperationLogPageReqVO reqVO) {
//        if (reqVO == null) {
//            throw exception(OPERATION_LOG_PAGE_REQ_REQUIRED);
//        }
//
//        Long storeId = reqVO.getStoreId();
//        if (storeId == null) {
//            throw exception(OPERATION_LOG_STORE_ID_REQUIRED);
//        }
//
//        MPJLambdaWrapper<OperationLogDO> wrapper = JoinWrappers.lambda(OperationLogDO.class)
//                // =========================
//                // 主表字段：h_operation_log t
//                // =========================
//                .selectAs(OperationLogDO::getId, OperationLogPageRespVO::getId)
//                .selectAs(OperationLogDO::getStoreId, OperationLogPageRespVO::getStoreId)
//                .selectAs(OperationLogDO::getOrderId, OperationLogPageRespVO::getOrderId)
//                .selectAs(OperationLogDO::getOperatorId, OperationLogPageRespVO::getOperatorId)
//                .selectAs(OperationLogDO::getOperatorName, OperationLogPageRespVO::getOperatorName)
//                .selectAs(OperationLogDO::getOperationType, OperationLogPageRespVO::getOperationType)
//                .selectAs(OperationLogDO::getOperationDesc, OperationLogPageRespVO::getOperationDesc)
//                .selectAs(OperationLogDO::getBusinessData, OperationLogPageRespVO::getBusinessData)
//                .selectAs(OperationLogDO::getCreateTime, OperationLogPageRespVO::getCreateTime)
//                .selectAs(OperationLogDO::getRequestId, OperationLogPageRespVO::getRequestId)
//                .selectAs(OperationLogDO::getApprovalStatus, OperationLogPageRespVO::getApprovalStatus)
//
//                // =========================
//                // 订单表字段：h_live_order t1
//                // =========================
//                .selectAs(LiveOrderDO::getCode, OperationLogPageRespVO::getOrderCode)
//
//                // =========================
//                // 房间表字段：h_room t2
//                // =========================
//                .selectAs(RoomDO::getId, OperationLogPageRespVO::getRoomId)
//                .selectAs(RoomDO::getNickNum, OperationLogPageRespVO::getNickNum)
//
//                // =========================
//                // 联表
//                //
//                // t  = h_operation_log
//                // t1 = h_live_order
//                // t2 = h_room
//                //
//                // 基础关联：
//                // t.order_id = t1.id
//                // t1.room_id = t2.id
//                // =========================
//                .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, OperationLogDO::getOrderId)
//                .leftJoin(RoomDO.class, RoomDO::getId, LiveOrderDO::getRoomId)
//
//                // =========================
//                // 当前门店强制隔离
//                //
//                // 重点：
//                // 每一张表都必须属于当前门店。
//                //
//                // 最终 SQL 必须出现：
//                // t.store_id = ?
//                // t1.store_id = ?
//                // t2.store_id = ?
//                // =========================
//                .eq(OperationLogDO::getStoreId, storeId)
//                .eq(LiveOrderDO::getStoreId, storeId)
//                .eq(RoomDO::getStoreId, storeId)
//
//                // =========================
//                // 三张表之间 store_id 必须一致
//                //
//                // 重点：
//                // 防止这种脏数据被查出来：
//                //
//                // operation_log.store_id = 35
//                // live_order.store_id = 35
//                // room.store_id = 2
//                //
//                // 或者：
//                //
//                // operation_log.store_id = 35
//                // live_order.store_id = 2
//                // room.store_id = 2
//                // =========================
//                .apply("t.store_id = t1.store_id")
//                .apply("t1.store_id = t2.store_id")
//                .apply("t.store_id = t2.store_id")
//
//                // =========================
//                // 主表查询条件：h_operation_log t
//                // =========================
//                .eq(reqVO.getOrderId() != null,
//                        OperationLogDO::getOrderId,
//                        reqVO.getOrderId())
//
//                .eq(reqVO.getOperatorId() != null,
//                        OperationLogDO::getOperatorId,
//                        reqVO.getOperatorId())
//
//                .like(reqVO.getOperatorName() != null && !reqVO.getOperatorName().trim().isEmpty(),
//                        OperationLogDO::getOperatorName,
//                        reqVO.getOperatorName().trim())
//
//                .eq(reqVO.getOperationType() != null && !reqVO.getOperationType().trim().isEmpty(),
//                        OperationLogDO::getOperationType,
//                        reqVO.getOperationType().trim())
//
//                .like(reqVO.getOperationDesc() != null && !reqVO.getOperationDesc().trim().isEmpty(),
//                        OperationLogDO::getOperationDesc,
//                        reqVO.getOperationDesc().trim())
//
//                .eq(reqVO.getBusinessData() != null && !reqVO.getBusinessData().trim().isEmpty(),
//                        OperationLogDO::getBusinessData,
//                        reqVO.getBusinessData().trim())
//
//                .eq(reqVO.getRequestId() != null,
//                        OperationLogDO::getRequestId,
//                        reqVO.getRequestId())
//
//                .eq(reqVO.getApprovalStatus() != null,
//                        OperationLogDO::getApprovalStatus,
//                        reqVO.getApprovalStatus())
//
//                // =========================
//                // 订单表查询条件：h_live_order t1
//                // =========================
//                .like(reqVO.getOrderCode() != null && !reqVO.getOrderCode().trim().isEmpty(),
//                        LiveOrderDO::getCode,
//                        reqVO.getOrderCode().trim())
//
//                // =========================
//                // 房间表查询条件：h_room t2
//                // =========================
//                .eq(reqVO.getRoomId() != null,
//                        RoomDO::getId,
//                        reqVO.getRoomId())
//
//                .like(reqVO.getNickNum() != null && !reqVO.getNickNum().trim().isEmpty(),
//                        RoomDO::getNickNum,
//                        reqVO.getNickNum().trim())
//
//                // =========================
//                // 时间范围：操作日志创建时间
//                // =========================
//                .ge(reqVO.getBeginTime() != null,
//                        OperationLogDO::getCreateTime,
//                        reqVO.getBeginTime())
//
//                .le(reqVO.getEndTime() != null,
//                        OperationLogDO::getCreateTime,
//                        reqVO.getEndTime())
//
//                .orderByDesc(OperationLogDO::getCreateTime);
//
//        Page<OperationLogPageRespVO> mpPage = operationLogMapper.selectJoinPage(
//                new Page<>(reqVO.getPageNo(), reqVO.getPageSize()),
//                OperationLogPageRespVO.class,
//                wrapper
//        );
//
//        mpPage.getRecords().forEach(item -> {
//            if (item.getStoreName() == null) {
//                item.setStoreName("");
//            }
//        });
//
//        return new PageResult<>(mpPage.getRecords(), mpPage.getTotal());
//    }


    @Override
    public PageResult<OperationLogPageRespVO> getOperationLogPage(OperationLogPageReqVO reqVO) {
        if (reqVO == null) {
            throw exception(OPERATION_LOG_PAGE_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(OPERATION_LOG_STORE_ID_REQUIRED);
        }

        MPJLambdaWrapper<OperationLogDO> wrapper = JoinWrappers.lambda(OperationLogDO.class)
                // =========================
                // 主表字段：h_operation_log t
                // =========================
                .selectAs(OperationLogDO::getId, OperationLogPageRespVO::getId)
                .selectAs(OperationLogDO::getStoreId, OperationLogPageRespVO::getStoreId)
                .selectAs(OperationLogDO::getOrderId, OperationLogPageRespVO::getOrderId)
                .selectAs(OperationLogDO::getOperatorId, OperationLogPageRespVO::getOperatorId)
                .selectAs(OperationLogDO::getOperatorName, OperationLogPageRespVO::getOperatorName)
                .selectAs(OperationLogDO::getOperationType, OperationLogPageRespVO::getOperationType)
                .selectAs(OperationLogDO::getOperationDesc, OperationLogPageRespVO::getOperationDesc)
                .selectAs(OperationLogDO::getBusinessData, OperationLogPageRespVO::getBusinessData)
                .selectAs(OperationLogDO::getCreateTime, OperationLogPageRespVO::getCreateTime)
                .selectAs(OperationLogDO::getRequestId, OperationLogPageRespVO::getRequestId)
                .selectAs(OperationLogDO::getApprovalStatus, OperationLogPageRespVO::getApprovalStatus)

                // 补充：通用字段
                .selectAs(OperationLogDO::getCreator, OperationLogPageRespVO::getCreator)
                .selectAs(OperationLogDO::getUpdater, OperationLogPageRespVO::getUpdater)

                // =========================
                // 订单表字段：h_live_order t1
                // =========================
                .selectAs(LiveOrderDO::getCode, OperationLogPageRespVO::getOrderCode)

                // 注意：
                // roomId 建议从订单表取，因为订单表 h_live_order 本身就有 room_id。
                // 如果从 h_room.id 取，一旦房间表没关联上，roomId 会变成 null。
                .selectAs(LiveOrderDO::getRoomId, OperationLogPageRespVO::getRoomId)

                // =========================
                // 房间表字段：h_room t2
                // =========================
                .selectAs(RoomDO::getNickNum, OperationLogPageRespVO::getNickNum)

                // =========================
                // 联表：h_live_order t1
                //
                // 重点修改：
                // 1. t1.id = t.order_id
                // 2. t1.store_id = t.store_id
                //
                // 不再把 t1.store_id = ? 放到 WHERE 里面，
                // 否则 LEFT JOIN 会被强制变成类似 INNER JOIN。
                // =========================
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getId, OperationLogDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, OperationLogDO::getStoreId)
                )

                // =========================
                // 联表：h_room t2
                //
                // 重点修改：
                // 1. t2.id = t1.room_id
                // 2. t2.store_id = t.store_id
                //
                // 这样可以保证房间和操作日志属于同一个门店。
                // =========================
                .leftJoin(RoomDO.class, on -> on
                        .eq(RoomDO::getId, LiveOrderDO::getRoomId)
                        .eq(RoomDO::getStoreId, OperationLogDO::getStoreId)
                )

                // =========================
                // 当前门店强制隔离
                //
                // 这里只过滤主表 h_operation_log.store_id。
                // 关联表的 store_id 一致性已经放到 JOIN ON 里面了。
                // =========================
                .eq(OperationLogDO::getStoreId, storeId)

                // =========================
                // 主表查询条件：h_operation_log t
                //
                // 说明：
                // 这里只判断 null，不判断空字符串。
                // 前端如果传 ""，后端就按 "" 查。
                // 前端如果传 " abc "，后端就按 " abc " 查，不 trim。
                // =========================
                .eq(reqVO.getOrderId() != null,
                        OperationLogDO::getOrderId,
                        reqVO.getOrderId())

                .eq(reqVO.getOperatorId() != null,
                        OperationLogDO::getOperatorId,
                        reqVO.getOperatorId())

                .like(reqVO.getOperatorName() != null,
                        OperationLogDO::getOperatorName,
                        reqVO.getOperatorName())

                .eq(reqVO.getOperationType() != null,
                        OperationLogDO::getOperationType,
                        reqVO.getOperationType())

                .like(reqVO.getOperationDesc() != null,
                        OperationLogDO::getOperationDesc,
                        reqVO.getOperationDesc())

                .eq(reqVO.getBusinessData() != null,
                        OperationLogDO::getBusinessData,
                        reqVO.getBusinessData())

                .eq(reqVO.getRequestId() != null,
                        OperationLogDO::getRequestId,
                        reqVO.getRequestId())

                .eq(reqVO.getApprovalStatus() != null,
                        OperationLogDO::getApprovalStatus,
                        reqVO.getApprovalStatus())

                // =========================
                // 订单表查询条件：h_live_order t1
                //
                // 如果前端传了 orderCode，说明必须匹配订单编号。
                // 这种情况下 WHERE 里面使用 t1.code 是正常的。
                // =========================
                .like(reqVO.getOrderCode() != null,
                        LiveOrderDO::getCode,
                        reqVO.getOrderCode())

                // =========================
                // 房间查询条件
                //
                // roomId 建议使用 LiveOrderDO::getRoomId 过滤。
                // 因为 h_live_order.room_id 是订单真实绑定的房间ID。
                // =========================
                .eq(reqVO.getRoomId() != null,
                        LiveOrderDO::getRoomId,
                        reqVO.getRoomId())

                .like(reqVO.getNickNum() != null,
                        RoomDO::getNickNum,
                        reqVO.getNickNum())

                // =========================
                // 时间范围：操作日志创建时间
                // =========================
                .ge(reqVO.getBeginTime() != null,
                        OperationLogDO::getCreateTime,
                        reqVO.getBeginTime())

                .le(reqVO.getEndTime() != null,
                        OperationLogDO::getCreateTime,
                        reqVO.getEndTime())

                .orderByDesc(OperationLogDO::getCreateTime);

        Page<OperationLogPageRespVO> mpPage = operationLogMapper.selectJoinPage(
                new Page<>(reqVO.getPageNo(), reqVO.getPageSize()),
                OperationLogPageRespVO.class,
                wrapper
        );

        List<OperationLogPageRespVO> records = mpPage.getRecords();

        if (records != null) {
            records.forEach(item -> {
                if (item.getStoreName() == null) {
                    item.setStoreName("");
                }
                if (item.getOrderCode() == null) {
                    item.setOrderCode("");
                }
                if (item.getNickNum() == null) {
                    item.setNickNum("");
                }
            });
        }

        return new PageResult<>(records, mpPage.getTotal());
    }


    /**
     * 保存退房日志
     *
     * 这里不直接保存 storeId。
     * 因为操作日志通过 orderId 关联订单，而订单 h_live_order 上有 store_id。
     * 后续分页查询时，通过订单表 store_id 过滤即可。
     */
    @Override
    public void saveCheckOutLog(Long orderId,
                                Long storeId,
                                Long operatorId,
                                String operatorName,
                                LocalDateTime checkoutTime) {
        OperationLogDO log = new OperationLogDO();
        log.setStoreId(storeId);
        log.setOrderId(orderId);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setOperationType("CHECKOUT");
        log.setOperationDesc("退房时间为：" + DateUtil.format(checkoutTime, "yyyy-MM-dd HH:mm:ss"));
        log.setCreator(operatorName);
        log.setUpdater(operatorName);
        log.setCreateTime(LocalDateTime.now());
        log.setUpdateTime(LocalDateTime.now());

        operationLogMapper.insert(log);
    }

    /**
     * 校验操作日志是否存在，并且是否属于当前门店
     *
     * 注意：
     * h_operation_log 本身如果没有 store_id，
     * 就必须通过 h_live_order.store_id 校验。
     */
    private OperationLogDO validateOperationLogExists(Long id, Long storeId) {
        if (id == null) {
            throw exception(OPERATION_LOG_NOT_EXISTS);
        }

        OperationLogDO operationLog = operationLogMapper.selectById(id);
        if (operationLog == null) {
            throw exception(OPERATION_LOG_NOT_EXISTS);
        }

        if (storeId != null) {
            Long count = operationLogMapper.selectJoinCount(
                    JoinWrappers.lambda(OperationLogDO.class)
                            .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, OperationLogDO::getOrderId)
                            .eq(OperationLogDO::getId, id)
                            .eq(LiveOrderDO::getStoreId, storeId)
            );

            if (count == null || count <= 0) {
                throw exception(OPERATION_LOG_NOT_EXISTS);
            }
        }

        return operationLog;
    }

    /**
     * 批量校验操作日志是否都属于当前门店
     */
    private void validateOperationLogListExists(List<Long> ids, Long storeId) {
        if (ids == null || ids.isEmpty()) {
            return;
        }

        if (storeId == null) {
            return;
        }

        Long count = operationLogMapper.selectJoinCount(
                JoinWrappers.lambda(OperationLogDO.class)
                        .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, OperationLogDO::getOrderId)
                        .in(OperationLogDO::getId, ids)
                        .eq(LiveOrderDO::getStoreId, storeId)
        );

        if (count == null || count != ids.size()) {
            throw exception(OPERATION_LOG_NOT_EXISTS);
        }
    }

    /**
     * 校验订单是否属于当前门店
     *
     * 创建/修改操作日志时，如果前端传了 storeId，
     * 就要确认 orderId 属于这个门店。
     */
    private void validateOrderBelongsToStore(Long orderId, Long storeId) {
        if (orderId == null || storeId == null) {
            return;
        }

        Long count = liveOrderMapper.selectCount(
                new LambdaQueryWrapper<LiveOrderDO>()
                        .eq(LiveOrderDO::getId, orderId)
                        .eq(LiveOrderDO::getStoreId, storeId)
        );

        if (count == null || count <= 0) {
            throw exception(OPERATION_LOG_NOT_EXISTS);
        }
    }

}