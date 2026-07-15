package com.nexloko.lkl.module.hotel.service.operationlog;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationTypeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.operationlog.OperationLogDO;
import com.nexloko.lkl.module.hotel.enums.OperationType;

import javax.validation.Valid;
import java.util.List;

/**
 * 入住订单操作日志 Service 接口。
 */
public interface OperationLogService {

    /**
     * 根据请求对象创建操作日志。
     *
     * <p>operationType 支持当前标准编码，也兼容历史编码；写入数据库前会统一转换为当前标准编码。</p>
     */
    Long createOperationLog(@Valid OperationLogSaveReqVO createReqVO);

    /**
     * 业务代码内部使用的强类型日志接口。
     */
    Long createOperationLog(Long storeId,
                            Long orderId,
                            OperationType operationType,
                            String operationDesc);

    /**
     * 更新入住订单操作日志。
     */
    void updateOperationLog(@Valid OperationLogSaveReqVO updateReqVO);

    /**
     * 删除入住订单操作日志。
     */
    void deleteOperationLog(Long id, Long storeId);

    /**
     * 批量删除入住订单操作日志。
     */
    void deleteOperationLogListByIds(List<Long> ids, Long storeId);

    /**
     * 获得入住订单操作日志。
     */
    OperationLogDO getOperationLog(Long id, Long storeId);

    /**
     * 获得入住订单操作日志分页。
     */
    PageResult<OperationLogPageRespVO> getOperationLogPage(OperationLogPageReqVO pageReqVO);

    /**
     * 获得全部可用操作类型，供前端搜索下拉框和标签展示使用。
     */
    List<OperationTypeRespVO> getOperationTypeList();
}
