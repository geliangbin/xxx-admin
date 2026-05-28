package com.nexloko.lkl.module.hotel.service.log;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 日志记录 Service 接口
 *
 * @author jack
 */
public interface LogService {

    /**
     * 创建日志记录
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createLog(@Valid LogSaveReqVO createReqVO);

    /**
     * 更新日志记录
     *
     * @param updateReqVO 更新信息
     */
    void updateLog(@Valid LogSaveReqVO updateReqVO);

    /**
     * 删除日志记录
     *
     * @param id 编号
     */
    void deleteLog(Long id);

    /**
    * 批量删除日志记录
    *
    * @param ids 编号
    */
    void deleteLogListByIds(List<Long> ids);

    /**
     * 获得日志记录
     *
     * @param id 编号
     * @return 日志记录
     */
    LogDO getLog(Long id);

    /**
     * 获得日志记录分页
     *
     * @param pageReqVO 分页查询
     * @return 日志记录分页
     */
    PageResult<LogDO> getLogPage(LogPageReqVO pageReqVO);

}