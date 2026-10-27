package com.nexloko.lkl.module.system.service.logger;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import com.nexloko.lkl.module.system.api.logger.dto.OperateLogPageReqDTO;
import com.nexloko.lkl.module.system.controller.admin.logger.vo.operatelog.OperateLogPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.logger.OperateLogDO;

/**
 * 操作日志 Service 接口
 *
 * @author jack
 */
public interface OperateLogService {

    /**
     * 记录操作日志
     *
     * @param createReqDTO 创建请求
     */
    void createOperateLog(OperateLogCreateReqDTO createReqDTO);

    /**
     * 获得操作日志
     *
     * @param id 编号
     * @return 操作日志
     */
    OperateLogDO getOperateLog(Long id);

    /** Public admin detail requests must pass the already-authorized selected store. */
    OperateLogDO getOperateLog(Long id, Long storeId);


    OperateLogDO getOperateLog(Long id, Long storeId, boolean global);

    /**
     * 获得操作日志分页列表
     *
     * @param pageReqVO 分页条件
     * @return 操作日志分页列表
     */
    PageResult<OperateLogDO> getOperateLogPage(OperateLogPageReqVO pageReqVO);

    /**
     * 获得操作日志分页列表
     *
     * @param pageReqVO 分页条件
     * @return 操作日志分页列表
     */
    PageResult<OperateLogDO> getOperateLogPage(OperateLogPageReqDTO pageReqVO);

}
