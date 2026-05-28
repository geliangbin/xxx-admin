package com.nexloko.lkl.module.hotel.service.log;

import cn.hutool.core.collection.CollUtil;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;

import com.nexloko.lkl.module.hotel.dal.mysql.log.LogMapper;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.diffList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 日志记录 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
public class LogServiceImpl implements LogService {

    @Resource
    private LogMapper logMapper;

    @Override
    public Long createLog(LogSaveReqVO createReqVO) {
        // 插入
        LogDO log = BeanUtils.toBean(createReqVO, LogDO.class);
        logMapper.insert(log);

        // 返回
        return log.getId();
    }

    @Override
    public void updateLog(LogSaveReqVO updateReqVO) {
        // 校验存在
        validateLogExists(updateReqVO.getId());
        // 更新
        LogDO updateObj = BeanUtils.toBean(updateReqVO, LogDO.class);
        logMapper.updateById(updateObj);
    }

    @Override
    public void deleteLog(Long id) {
        // 校验存在
        validateLogExists(id);
        // 删除
        logMapper.deleteById(id);
    }

    @Override
        public void deleteLogListByIds(List<Long> ids) {
        // 删除
        logMapper.deleteByIds(ids);
        }


    private void validateLogExists(Long id) {
        if (logMapper.selectById(id) == null) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public LogDO getLog(Long id) {
        return logMapper.selectById(id);
    }

    @Override
    public PageResult<LogDO> getLogPage(LogPageReqVO pageReqVO) {
        return logMapper.selectPage(pageReqVO);
    }

}