package com.nexloko.lkl.module.hotel.service.log;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.WRITE_CARD_HAS_RELATED_DATA;

/**
 * 日志记录 Service 实现类。
 *
 * <p>重要：门锁日志已迁移到 MongoDB，后台日志相关查询不再走 MySQL lock_log。</p>
 */
@Service
@Validated
@Slf4j
public class LogServiceImpl implements LogService {

    @Resource
    private LogMongoRepository logMongoRepository;

    @Resource
    private AlertEventService alertEventService;

    @Override
    public Long createLog(LogSaveReqVO createReqVO) {
        Long id = logMongoRepository.insert(createReqVO);
        triggerFlyRoomAlert(id);
        return id;
    }

    @Override
    public boolean existsByCmdAndMessageIdAndDeviceMac(String cmd, String messageId, String deviceMac) {
        return logMongoRepository.existsByCmdAndMessageIdAndDeviceMac(cmd, messageId, deviceMac);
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


    /**
     * 门锁日志入库后，异步/容错地触发飞房和异常告警识别。
     *
     * <p>注意：这里不能反向影响日志写入主链路，哪怕规则配置、微信配置、Mongo 查询异常，
     * 也只能记录日志并放过，避免开锁/回调上报被告警系统拖垮。</p>
     */
    private void triggerFlyRoomAlert(Long id) {
        if (id == null) {
            return;
        }
        try {
            LogDO logDO = logMongoRepository.selectByBusinessId(id);
            alertEventService.detectByLockLog(logDO);
        } catch (Exception ex) {
            log.warn("[triggerFlyRoomAlert][飞房/异常告警识别失败 logId={}, reason={}]", id, ex.getMessage(), ex);
        }
    }
}