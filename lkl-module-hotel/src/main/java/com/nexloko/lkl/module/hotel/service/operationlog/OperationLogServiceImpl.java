package com.nexloko.lkl.module.hotel.service.operationlog;

import cn.hutool.core.util.StrUtil;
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
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationTypeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.operationlog.OperationLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.operationlog.OperationLogMapper;
import com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.hotel.enums.OperationType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

@Service
@Validated
public class OperationLogServiceImpl
        extends ServiceImpl<OperationLogMapper, OperationLogDO>
        implements OperationLogService {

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
     * 创建入住订单操作日志。
     *
     * <p>所有入口统一在这里完成：</p>
     * <ul>
     *     <li>门店与订单归属校验；</li>
     *     <li>操作类型合法性校验及历史编码标准化；</li>
     *     <li>操作人账号、姓名统一填充；</li>
     *     <li>requestId、approvalStatus、businessData 等扩展字段完整保存。</li>
     * </ul>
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

        OperationType operationType = requireOperationType(reqVO.getOperationType());

        // 操作日志关联的入住单必须属于当前 storeId，禁止跨门店写日志。
        LiveOrderDO liveOrder = liveOrderMapper.selectByIdAndStoreId(orderId, storeId);
        if (liveOrder == null) {
            throw exception(ErrorCodeConstants.LIVE_ORDER_NOT_EXISTS);
        }

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        String loginUsername = StrUtil.trim(SecurityFrameworkUtils.getLoginUsername());
        String loginDisplayName = StrUtil.trim(SecurityFrameworkUtils.getLoginUserDisplayName());

        String operatorName = firstNotBlank(
                reqVO.getOperatorName(),
                loginDisplayName,
                loginUsername,
                operationType == OperationType.AUTO_CHECK_OUT ? "系统自动任务" : "system"
        );
        String operatorAccount = firstNotBlank(
                loginUsername,
                reqVO.getCreator(),
                operationType == OperationType.AUTO_CHECK_OUT ? "system" : operatorName
        );

        OperationLogDO logDO = new OperationLogDO();
        logDO.setStoreId(storeId);
        logDO.setOrderId(orderId);
        logDO.setOperatorId(loginUserId != null ? loginUserId : reqVO.getOperatorId());
        logDO.setOperatorName(operatorName);
        logDO.setOperationType(operationType.getCode());
        logDO.setOperationDesc(reqVO.getOperationDesc());
        logDO.setBusinessData(reqVO.getBusinessData());
        logDO.setRequestId(reqVO.getRequestId());
        logDO.setApprovalStatus(reqVO.getApprovalStatus());
        logDO.setCreator(operatorAccount);
        logDO.setUpdater(operatorAccount);

        int rows = operationLogMapper.insert(logDO);
        if (rows <= 0 || logDO.getId() == null) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_CREATE_FAILED);
        }

        return logDO.getId();
    }

    @Override
    public Long createOperationLog(Long storeId,
                                   Long orderId,
                                   OperationType operationType,
                                   String operationDesc) {
        if (operationType == null) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_TYPE_REQUIRED);
        }

        OperationLogSaveReqVO reqVO = new OperationLogSaveReqVO();
        reqVO.setStoreId(storeId);
        reqVO.setOrderId(orderId);
        reqVO.setOperationType(operationType.getCode());
        reqVO.setOperationDesc(operationDesc);
        return createOperationLog(reqVO);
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

        OperationType operationType = requireOperationType(updateReqVO.getOperationType());
        OperationLogDO updateObj = BeanUtils.toBean(updateReqVO, OperationLogDO.class);
        updateObj.setOperationType(operationType.getCode());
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

    @Override
    public PageResult<OperationLogPageRespVO> getOperationLogPage(OperationLogPageReqVO reqVO) {
        if (reqVO == null) {
            throw exception(OPERATION_LOG_PAGE_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(OPERATION_LOG_STORE_ID_REQUIRED);
        }

        List<String> queryOperationTypeCodes = resolveQueryOperationTypeCodes(reqVO.getOperationType());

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

                .in(!queryOperationTypeCodes.isEmpty(),
                        OperationLogDO::getOperationType,
                        queryOperationTypeCodes)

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
                decorateOperationType(item);
            });
        }

        return new PageResult<>(records, mpPage.getTotal());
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

    @Override
    public List<OperationTypeRespVO> getOperationTypeList() {
        List<OperationTypeRespVO> list = new java.util.ArrayList<OperationTypeRespVO>();
        for (OperationType type : OperationType.sortedValues()) {
            list.add(new OperationTypeRespVO(
                    type.getCode(),
                    type.getName(),
                    type.getCategory(),
                    type.getTagType(),
                    type.getSort()
            ));
        }
        return list;
    }

    private OperationType requireOperationType(String operationTypeCode) {
        if (StrUtil.isBlank(operationTypeCode)) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_TYPE_REQUIRED);
        }
        OperationType operationType = OperationType.fromCode(operationTypeCode);
        if (operationType == null) {
            throw exception(ErrorCodeConstants.OPERATION_LOG_TYPE_INVALID, operationTypeCode);
        }
        return operationType;
    }

    private List<String> resolveQueryOperationTypeCodes(String operationTypeCode) {
        if (StrUtil.isBlank(operationTypeCode)) {
            return java.util.Collections.emptyList();
        }
        return requireOperationType(operationTypeCode).getCompatibleCodes();
    }

    private void decorateOperationType(OperationLogPageRespVO item) {
        if (item == null) {
            return;
        }
        OperationType operationType = OperationType.resolveForLog(
                item.getOperationType(), item.getOperationDesc(), item.getOperatorName(), item.getCreator());
        if (operationType == null) {
            item.setOperationTypeName("未知操作（" + StrUtil.blankToDefault(item.getOperationType(), "空") + "）");
            item.setOperationTypeCategory("其他");
            item.setOperationTypeTagType("info");
            return;
        }

        // 对历史 CREATE、EXTEND、CHECKOUT 等编码统一返回当前标准编码。
        item.setOperationType(operationType.getCode());
        item.setOperationTypeName(operationType.getName());
        item.setOperationTypeCategory(operationType.getCategory());
        item.setOperationTypeTagType(operationType.getTagType());
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return StrUtil.trim(value);
            }
        }
        return null;
    }

}