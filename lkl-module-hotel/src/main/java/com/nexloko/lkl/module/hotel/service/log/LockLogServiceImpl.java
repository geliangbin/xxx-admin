package com.nexloko.lkl.module.hotel.service.log;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.WRITE_CARD_HAS_RELATED_DATA;

/**
 * 兼容旧命名的门锁日志 Service。
 *
 * <p>重要：门锁日志已迁移到 MongoDB，后台日志相关查询不再走 MySQL lock_log。</p>
 */
@Service
@Validated
public class LockLogServiceImpl implements LockLogService {

    @Resource
    private LogMongoRepository logMongoRepository;

    @Override
    public Long createLog(LogSaveReqVO createReqVO) {
        return logMongoRepository.insert(createReqVO);
    }

    @Override
    public void updateLog(LogSaveReqVO updateReqVO) {
        validateLogExists(updateReqVO.getId());
        boolean success = logMongoRepository.updateByBusinessId(updateReqVO);
        if (!success) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public void deleteLog(Long id) {
        validateLogExists(id);
        boolean success = logMongoRepository.softDeleteByBusinessId(id);
        if (!success) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public void deleteLogListByIds(List<Long> ids) {
        logMongoRepository.softDeleteByBusinessIds(ids);
    }

    private void validateLogExists(Long id) {
        if (id == null || logMongoRepository.selectByBusinessId(id) == null) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public LogDO getLog(Long id) {
        return logMongoRepository.selectByBusinessId(id);
    }

    @Override
    public PageResult<LogDO> getLogPage(LogPageReqVO pageReqVO) {
        return logMongoRepository.selectPage(pageReqVO);
    }

}
