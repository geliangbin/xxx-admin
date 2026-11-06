package com.nexloko.lkl.module.hotel.service.testrecord;

import cn.hutool.core.collection.CollUtil;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.FactoryTestRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;

import com.nexloko.lkl.module.hotel.dal.mysql.testrecord.FactoryTestRecordMapper;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.diffList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 工厂测试记录 Service 实现类
 *
 * @author 耐客斯
 */
@Service
@Validated
public class FactoryTestRecordServiceImpl implements FactoryTestRecordService {

    @Resource
    private FactoryTestRecordMapper factoryTestRecordMapper;

    @Override
    public Long createFactoryTestRecord(FactoryTestRecordSaveReqVO createReqVO) {
        // 插入
        FactoryTestRecordDO factoryTestRecord = BeanUtils.toBean(createReqVO, FactoryTestRecordDO.class);
        factoryTestRecordMapper.insert(factoryTestRecord);

        // 返回
        return factoryTestRecord.getId();
    }

    @Override
    public void updateFactoryTestRecord(FactoryTestRecordSaveReqVO updateReqVO) {
        // 校验存在
        validateFactoryTestRecordExists(updateReqVO.getId());
        // 更新
        FactoryTestRecordDO updateObj = BeanUtils.toBean(updateReqVO, FactoryTestRecordDO.class);
        factoryTestRecordMapper.updateById(updateObj);
    }

    @Override
    public void deleteFactoryTestRecord(Long id) {
        // 校验存在
        validateFactoryTestRecordExists(id);
        // 删除
        factoryTestRecordMapper.deleteById(id);
    }

    @Override
        public void deleteFactoryTestRecordListByIds(List<Long> ids) {
        // 删除
        factoryTestRecordMapper.deleteByIds(ids);
        }


    private void validateFactoryTestRecordExists(Long id) {
        if (factoryTestRecordMapper.selectById(id) == null) {
            throw exception(FACTORY_TEST_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public FactoryTestRecordDO getFactoryTestRecord(Long id) {
        return factoryTestRecordMapper.selectById(id);
    }

    @Override
    public PageResult<FactoryTestRecordDO> getFactoryTestRecordPage(FactoryTestRecordPageReqVO pageReqVO) {
        return factoryTestRecordMapper.selectPage(pageReqVO);
    }

}