package com.nexloko.lkl.module.hotel.service.operationlog;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.operationlog.OperationLogDO;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入住订单操作日志 Service 接口
 *
 * @author 耐克斯
 */
public interface OperationLogService {

    /**
     * 创建入住订单操作日志
     *
     * @param createReqVO 创建信息，里面需要带 storeId
     * @return 编号
     */
    Long createOperationLog(@Valid OperationLogSaveReqVO createReqVO);

    /**
     * 更新入住订单操作日志
     *
     * @param updateReqVO 更新信息，里面需要带 storeId
     */
    void updateOperationLog(@Valid OperationLogSaveReqVO updateReqVO);

    /**
     * 删除入住订单操作日志
     *
     * @param id      编号
     * @param storeId 当前门店 ID
     */
    void deleteOperationLog(Long id, Long storeId);

    /**
     * 批量删除入住订单操作日志
     *
     * @param ids     编号集合
     * @param storeId 当前门店 ID
     */
    void deleteOperationLogListByIds(List<Long> ids, Long storeId);

    /**
     * 获得入住订单操作日志
     *
     * @param id      编号
     * @param storeId 当前门店 ID
     * @return 入住订单操作日志
     */
    OperationLogDO getOperationLog(Long id, Long storeId);

    /**
     * 获得入住订单操作日志分页
     *
     * @param pageReqVO 分页查询，需要带 storeId
     * @return 入住订单操作日志分页
     */
    PageResult<OperationLogPageRespVO> getOperationLogPage(OperationLogPageReqVO pageReqVO);

    /**
     * 保存退房日志
     *
     * 说明：
     * 这里不用单独传 storeId，因为 orderId 可以关联到 h_live_order.store_id。
     *
     * @param orderId      订单ID
     * @param operatorId   操作人ID
     * @param operatorName 操作人名称
     * @param checkoutTime 退房时间
     */
    void saveCheckOutLog(Long orderId,
                         Long storeId,
                         Long operatorId,
                         String operatorName,
                         LocalDateTime checkoutTime);

}