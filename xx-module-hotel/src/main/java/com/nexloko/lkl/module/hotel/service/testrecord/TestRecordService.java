package com.nexloko.lkl.module.hotel.service.testrecord;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.TestRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 门锁测试记录 Service 接口
 *
 * @author jack
 */
public interface TestRecordService {

    /**
     * 创建门锁测试记录
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createTestRecord(@Valid TestRecordSaveReqVO createReqVO);

    /**
     * 更新门锁测试记录
     *
     * @param updateReqVO 更新信息
     */
    void updateTestRecord(@Valid TestRecordSaveReqVO updateReqVO);

    /**
     * 删除门锁测试记录
     *
     * @param id 编号
     */
    void deleteTestRecord(Long id);

    /**
    * 批量删除门锁测试记录
    *
    * @param ids 编号
    */
    void deleteTestRecordListByIds(List<Long> ids);

    /**
     * 获得门锁测试记录
     *
     * @param id 编号
     * @return 门锁测试记录
     */
    TestRecordDO getTestRecord(Long id);

    /**
     * 获得门锁测试记录分页
     *
     * @param pageReqVO 分页查询
     * @return 门锁测试记录分页
     */
    PageResult<TestRecordDO> getTestRecordPage(TestRecordPageReqVO pageReqVO);


    /**
     * 查询门锁测试记录列表
     *
     * @return 测试记录列表
     */
    List<TestRecordDO> getTestRecordList();
}