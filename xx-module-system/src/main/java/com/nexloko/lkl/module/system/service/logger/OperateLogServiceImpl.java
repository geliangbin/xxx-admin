package com.nexloko.lkl.module.system.service.logger;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import com.nexloko.lkl.module.system.api.logger.dto.OperateLogPageReqDTO;
import com.nexloko.lkl.module.system.controller.admin.logger.vo.operatelog.OperateLogPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.logger.OperateLogDO;
import com.nexloko.lkl.module.system.dal.mongo.logger.OperateLogMongoRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;

/**
 * 操作日志 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
@Slf4j
public class OperateLogServiceImpl implements OperateLogService {

    /** HOTEL 送物聊天记录操作日志类型。 */
    private static final String HOTEL_CHAT_RECORD_LOG_TYPE = "HOTEL 送物聊天记录";

    /** HOTEL 送物聊天记录接口地址关键字。 */
    private static final String HOTEL_CHAT_RECORD_URI = "/hotel/chat-record";

    @Resource
    private OperateLogMongoRepository operateLogMongoRepository;

    @Override
    public void createOperateLog(OperateLogCreateReqDTO createReqDTO) {
        if (shouldSkipCreateOperateLog(createReqDTO)) {
            return;
        }
        try {
            Long createdId = operateLogMongoRepository.insert(createReqDTO);
            log.info("[operate-audit][persisted] id={} operationId={} method={} url={} scope={} storeId={} userId={}",
                    createdId, createReqDTO.getOperationId(), createReqDTO.getRequestMethod(),
                    createReqDTO.getRequestUrl(), createReqDTO.getScopeType(), createReqDTO.getStoreId(),
                    createReqDTO.getUserId());
        } catch (Exception ex) {
            // 操作日志属于审计流水，写入失败不能影响主业务请求。
            log.error("[createOperateLog][操作日志写入 MongoDB 失败，type({}) subType({}) bizId({})]",
                    createReqDTO.getType(), createReqDTO.getSubType(), createReqDTO.getBizId(), ex);
        }
    }

    /**
     * 判断是否跳过操作日志落库。
     *
     * <p>HOTEL 送物聊天记录属于高频聊天/轮询类业务，操作日志价值低且会污染 system_operate_log，
     * 所以无论来自 Controller 兜底日志还是后续可能新增的 @LogRecord，都在最终落库前兜底拦截。</p>
     */
    private boolean shouldSkipCreateOperateLog(OperateLogCreateReqDTO createReqDTO) {
        if (createReqDTO == null) {
            return false;
        }
        return StrUtil.equalsIgnoreCase(createReqDTO.getType(), HOTEL_CHAT_RECORD_LOG_TYPE)
                || StrUtil.containsIgnoreCase(createReqDTO.getRequestUrl(), HOTEL_CHAT_RECORD_URI);
    }

    @Override
    public OperateLogDO getOperateLog(Long id) {
        // Never return data through an unscoped user-facing detail method.
        throw new UnsupportedOperationException("操作日志详情查询必须指定并校验门店");
    }

    public OperateLogDO getOperateLog(Long id, Long authorizedStoreId) {
        return operateLogMongoRepository.selectById(id, authorizedStoreId);
    }

    @Override
    public OperateLogDO getOperateLog(Long id, Long storeId, boolean global) {
        return operateLogMongoRepository.selectById(id, storeId, global);
    }

    @Override
    public PageResult<OperateLogDO> getOperateLogPage(OperateLogPageReqVO pageReqVO) {
        return operateLogMongoRepository.selectPage(pageReqVO);
    }

    @Override
    public PageResult<OperateLogDO> getOperateLogPage(OperateLogPageReqDTO pageReqDTO) {
        return operateLogMongoRepository.selectPage(pageReqDTO);
    }

}
