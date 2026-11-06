package com.nexloko.lkl.module.hotel.service.testrecord;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.FactoryTestRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 工厂测试记录 Service 接口
 *
 * @author 耐客斯
 */
public interface FactoryTestRecordService {

    /**
     * 创建工厂测试记录
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createFactoryTestRecord(@Valid FactoryTestRecordSaveReqVO createReqVO);

    /**
     * 更新工厂测试记录
     *
     * @param updateReqVO 更新信息
     */
    void updateFactoryTestRecord(@Valid FactoryTestRecordSaveReqVO updateReqVO);

    /**
     * 删除工厂测试记录
     *
     * @param id 编号
     */
    void deleteFactoryTestRecord(Long id);

    /**
    * 批量删除工厂测试记录
    *
    * @param ids 编号
    */
    void deleteFactoryTestRecordListByIds(List<Long> ids);

    /**
     * 获得工厂测试记录
     *
     * @param id 编号
     * @return 工厂测试记录
     */
    FactoryTestRecordDO getFactoryTestRecord(Long id);

    /**
     * 获得工厂测试记录分页
     *
     * @param pageReqVO 分页查询
     * @return 工厂测试记录分页
     */
    PageResult<FactoryTestRecordDO> getFactoryTestRecordPage(FactoryTestRecordPageReqVO pageReqVO);

}