package com.nexloko.lkl.module.hotel.service.testrecord;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.TestRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.TestRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.TestRecordDO;
import com.nexloko.lkl.module.hotel.dal.mysql.testrecord.TestRecordMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.TEST_RECORD_NOT_EXISTS;

/**
 * 门锁测试记录 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
public class TestRecordServiceImpl implements TestRecordService {

    @Resource
    private TestRecordMapper testRecordMapper;

    @Override
    public Long createTestRecord(TestRecordSaveReqVO createReqVO) {
        // 插入
        TestRecordDO testRecord = BeanUtils.toBean(createReqVO, TestRecordDO.class);
        testRecordMapper.insert(testRecord);

        // 返回
        return testRecord.getId();
    }

    @Override
    public void updateTestRecord(TestRecordSaveReqVO updateReqVO) {
        // 校验存在
        validateTestRecordExists(updateReqVO.getId());
        // 更新
        TestRecordDO updateObj = BeanUtils.toBean(updateReqVO, TestRecordDO.class);
        testRecordMapper.updateById(updateObj);
    }

    @Override
    public void deleteTestRecord(Long id) {
        // 校验存在
        validateTestRecordExists(id);
        // 删除
        testRecordMapper.deleteById(id);
    }

    @Override
        public void deleteTestRecordListByIds(List<Long> ids) {
        // 删除
        testRecordMapper.deleteByIds(ids);
        }


    private void validateTestRecordExists(Long id) {
        if (testRecordMapper.selectById(id) == null) {
            throw exception(TEST_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public TestRecordDO getTestRecord(Long id) {
        return testRecordMapper.selectById(id);
    }

    @Override
    public PageResult<TestRecordDO> getTestRecordPage(TestRecordPageReqVO pageReqVO) {
        return testRecordMapper.selectPage(pageReqVO);
    }

    @Override
    public List<TestRecordDO> getTestRecordList() {
        LambdaQueryWrapper<TestRecordDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByDesc(TestRecordDO::getCreateTime);
        return testRecordMapper.selectList(queryWrapper);
    }

}