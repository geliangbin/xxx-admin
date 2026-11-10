package com.nexloko.lkl.module.hotel.service.operationlog;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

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
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

@Service
@Validated
public class OperationLogServiceImpl
        extends ServiceImpl<OperationLogMapper, OperationLogDO>
        implements OperationLogService {

    private static final DateTimeFormatter BUSINESS_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 标准业务时间格式：时间标签：yyyy-MM-dd HH:mm:ss。
     *
     * 注意：这里必须尽量覆盖所有订单操作类型，否则前端“业务时间”列会出现 --。
     */
    private static final Pattern BUSINESS_TIME_PATTERN = Pattern.compile(
            "(原入住时间|新入住时间|原离店时间|新离店时间|原退房时间|新退房时间|预计离店时间|预计退房时间|退房时间|离店时间|入住时间|续住时间|换房时间|新增时间|恢复时间|办理时间|创建时间|修改时间|删除时间|审批时间|拒绝时间|通过时间|申请时间)\\s*(?:为)?\\s*[:：]\\s*(\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}(?::\\d{2})?)");

    /**
     * 兼容“入住时间：旧值 → 新值”“离店时间：旧值 -> 新值”这类历史描述。
     */
    private static final Pattern BUSINESS_TIME_CHANGE_PATTERN = Pattern.compile(
            "(入住时间|离店时间|退房时间|预计离店时间|预计退房时间)\\s*[:：]\\s*(\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}(?::\\d{2})?)\\s*(?:→|->|至|到)\\s*(\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}(?::\\d{2})?)");

    private static final Pattern JSON_TIME_PATTERN = Pattern.compile(
            "\"([^\"]*(?:time|Time|At|Date|date)[^\"]*)\"\\s*:\\s*\"(\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}(?::\\d{2})?)\"");

    @Resource
    private OperationLogMapper operationLogMapper;

    @Resource
    private UserStoreService userStoreService;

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

        boolean autoOperation = operationType == OperationType.AUTO_CHECK_OUT;
        String operatorName = autoOperation
                ? "系统自动任务"
                : firstNotBlank(
                        reqVO.getOperatorName(),
                        loginDisplayName,
                        loginUsername,
                        "system"
                );
        String operatorAccount = autoOperation
                ? "system"
                : firstNotBlank(
                        loginUsername,
                        reqVO.getCreator(),
                        operatorName
                );

        OperationLogDO logDO = new OperationLogDO();
        logDO.setStoreId(storeId);
        logDO.setOrderId(orderId);
        logDO.setOperatorId(autoOperation ? null : (loginUserId != null ? loginUserId : reqVO.getOperatorId()));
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
        // 页面查询和 Excel 导出必须同样校验真实门店授权，不能信任请求中的 storeId。
        if (!userStoreService.hasStorePermission(storeId)) {
            throw exception(HOTEL_OPERATION_LOG_140);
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

                .orderByDesc(OperationLogDO::getCreateTime)
                .orderByDesc(OperationLogDO::getId);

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
                decorateBusinessTimes(item);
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
        List<OperationTypeRespVO> list = new ArrayList<OperationTypeRespVO>();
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

    private void decorateBusinessTimes(OperationLogPageRespVO item) {
        if (item == null) {
            return;
        }
        LinkedHashMap<String, String> result = new LinkedHashMap<>();
        collectBusinessTimesFromText(result, item.getOperationDesc());
        collectBusinessTimesFromJsonText(result, item.getBusinessData());
        collectDefaultBusinessTime(result, item);

        if (result.isEmpty()) {
            item.setBusinessTimeItems(java.util.Collections.emptyList());
            return;
        }

        List<OperationLogPageRespVO.BusinessTimeItemRespVO> list = new ArrayList<>();
        for (Map.Entry<String, String> entry : result.entrySet()) {
            OperationLogPageRespVO.BusinessTimeItemRespVO vo = new OperationLogPageRespVO.BusinessTimeItemRespVO();
            vo.setLabel(entry.getKey());
            vo.setValue(entry.getValue());
            list.add(vo);
        }
        item.setBusinessTimeItems(list);
    }

    private void collectBusinessTimesFromText(LinkedHashMap<String, String> result, String text) {
        if (StrUtil.isBlank(text)) {
            return;
        }

        Matcher changeMatcher = BUSINESS_TIME_CHANGE_PATTERN.matcher(text);
        while (changeMatcher.find()) {
            String baseLabel = normalizeBusinessTimeLabel(changeMatcher.group(1));
            putTimeIfAbsent(result, "原" + baseLabel, changeMatcher.group(2));
            putTimeIfAbsent(result, "新" + baseLabel, changeMatcher.group(3));
        }

        Matcher matcher = BUSINESS_TIME_PATTERN.matcher(text);
        while (matcher.find()) {
            putTimeIfAbsent(result, matcher.group(1), matcher.group(2));
        }
    }

    private void collectBusinessTimesFromJsonText(LinkedHashMap<String, String> result, String jsonText) {
        if (StrUtil.isBlank(jsonText)) {
            return;
        }
        Matcher matcher = JSON_TIME_PATTERN.matcher(jsonText);
        while (matcher.find()) {
            String label = normalizeBusinessTimeLabel(matcher.group(1));
            putTimeIfAbsent(result, label, matcher.group(2));
        }
    }

    /**
     * 兜底补齐业务发生时间。
     *
     * 旧数据里很多操作描述只有“办理入住成功”“新增同住人”这类文字，没有业务时间。
     * 这些历史数据不能重写数据库，所以分页返回时根据操作类型 + createTime 计算出一个兜底时间，
     * 确保每一种操作类型在前端都不会显示 --。
     */
    private void collectDefaultBusinessTime(LinkedHashMap<String, String> result, OperationLogPageRespVO item) {
        if (item == null || item.getCreateTime() == null) {
            return;
        }

        OperationType operationType = OperationType.resolveForLog(
                item.getOperationType(),
                item.getOperationDesc(),
                item.getOperatorName(),
                item.getCreator()
        );
        String label = getDefaultBusinessTimeLabel(operationType);
        if (StrUtil.isBlank(label)) {
            label = "发生时间";
        }

        // 如果已经从描述/业务快照中解析到了同类时间，不再重复追加。
        for (String existingLabel : result.keySet()) {
            if (isSameBusinessTimeKind(existingLabel, label)) {
                return;
            }
        }

        putTimeIfAbsent(result, label, formatBusinessTime(item.getCreateTime()));
    }

    private String getDefaultBusinessTimeLabel(OperationType operationType) {
        if (operationType == null) {
            return "发生时间";
        }
        switch (operationType) {
            case CREATE_ORDER:
                return "创建时间";
            case CHECK_IN:
                return "办理时间";
            case UPDATE_ORDER:
            case UPDATE_STAY_TIME:
                return "修改时间";
            case ADD_GUEST:
                return "新增时间";
            case REACTIVATE_GUEST:
                return "恢复时间";
            case GUEST_CHECK_OUT:
                return "离店时间";
            case CHANGE_ROOM:
            case CHANGE_ROOM_OUT:
            case CHANGE_ROOM_IN:
                return "换房时间";
            case EXTEND_STAY:
                return "续住时间";
            case CHECK_OUT:
            case MANUAL_CHECK_OUT:
            case AUTO_CHECK_OUT:
            case ALL_GUESTS_CHECK_OUT:
                return "退房时间";
            case DELETE_ORDER:
                return "删除时间";
            default:
                return "发生时间";
        }
    }

    private boolean isSameBusinessTimeKind(String existingLabel, String targetLabel) {
        String existing = StrUtil.blankToDefault(existingLabel, "");
        String target = StrUtil.blankToDefault(targetLabel, "");
        if (existing.equals(target)) {
            return true;
        }
        String normalizedExisting = existing.replace("原", "").replace("新", "");
        String normalizedTarget = target.replace("原", "").replace("新", "");
        return normalizedExisting.equals(normalizedTarget);
    }

    private String formatBusinessTime(LocalDateTime time) {
        return time == null ? null : time.format(BUSINESS_TIME_FORMATTER);
    }

    private void putTimeIfAbsent(LinkedHashMap<String, String> result, String label, String value) {
        if (result == null || StrUtil.isBlank(label) || StrUtil.isBlank(value)) {
            return;
        }
        String normalizedLabel = normalizeBusinessTimeLabel(label);
        String normalizedValue = value.trim().replace('T', ' ');
        if (StrUtil.isBlank(normalizedLabel) || StrUtil.isBlank(normalizedValue)) {
            return;
        }
        result.putIfAbsent(normalizedLabel, normalizedValue);
    }

    private String normalizeBusinessTimeLabel(String rawLabel) {
        String label = StrUtil.blankToDefault(rawLabel, "业务时间").trim();
        label = label.replace("为", "");
        String lower = label.toLowerCase();
        if ((lower.contains("old") || lower.contains("origin") || lower.contains("original"))
                && (lower.contains("out") || lower.contains("checkout"))) {
            return "原退房时间";
        }
        if (lower.contains("new") && (lower.contains("out") || lower.contains("checkout"))) {
            return "新退房时间";
        }
        if (lower.contains("checkout")) {
            return "退房时间";
        }
        if (lower.contains("liveout") || lower.contains("leave")) {
            return "离店时间";
        }
        if (lower.contains("livein") || lower.contains("checkin")) {
            return "入住时间";
        }
        if (lower.contains("extend") || lower.contains("continue")) {
            return "续住时间";
        }
        if (lower.contains("change") && lower.contains("room")) {
            return "换房时间";
        }
        if (lower.contains("create")) {
            return "创建时间";
        }
        if (lower.contains("update") || lower.contains("modify")) {
            return "修改时间";
        }
        if (lower.contains("delete") || lower.contains("remove")) {
            return "删除时间";
        }
        if (lower.contains("approve")) {
            return "审批时间";
        }
        if (lower.contains("apply")) {
            return "申请时间";
        }
        return label;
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
