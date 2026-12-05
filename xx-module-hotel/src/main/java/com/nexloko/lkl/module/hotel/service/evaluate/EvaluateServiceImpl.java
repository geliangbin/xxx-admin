package com.nexloko.lkl.module.hotel.service.evaluate;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.evaluate.EvaluateMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 酒店评价 Service 实现类
 *
 * <p>管理后台要求完整展示评价上下文，所以分页/详情不再只返回评价主表，
 * 而是由 Mapper 联表补齐门店、订单、房间等展示字段。</p>
 *
 * @author 耐克斯
 */
@Service
@Validated
public class EvaluateServiceImpl implements EvaluateService {

    private static final int DEFAULT_EVALUATED_STATUS = 1;

    @Resource
    private EvaluateMapper evaluateMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private BuildMapper buildMapper;


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createEvaluate(EvaluateSaveReqVO createReqVO) {
        validateSaveReqVO(createReqVO, true);

        EvaluateDO evaluate = BeanUtils.toBean(createReqVO, EvaluateDO.class);
        normalizeEvaluate(evaluate);

        LocalDateTime now = LocalDateTime.now();
        if (evaluate.getCreateTime() == null) {
            evaluate.setCreateTime(now);
        }
        evaluate.setUpdateTime(now);

        int insertRows = evaluateMapper.insert(evaluate);
        if (insertRows <= 0) {
            throw exception(EVALUATE_CREATE_FAILED);
        }
        return evaluate.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEvaluate(EvaluateSaveReqVO updateReqVO) {
        if (updateReqVO == null || updateReqVO.getId() == null) {
            throw exception(EVALUATE_NOT_EXISTS);
        }
        validateEvaluateExists(updateReqVO.getId());
        validateSaveReqVO(updateReqVO, false);

        EvaluateDO updateObj = BeanUtils.toBean(updateReqVO, EvaluateDO.class);
        normalizeEvaluate(updateObj);
        updateObj.setUpdateTime(LocalDateTime.now());

        int updateRows = evaluateMapper.updateById(updateObj);
        if (updateRows <= 0) {
            throw exception(EVALUATE_UPDATE_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEvaluate(Long id) {
        validateEvaluateExists(id);

        int deleteRows = evaluateMapper.deleteById(id);
        if (deleteRows <= 0) {
            throw exception(EVALUATE_DELETE_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEvaluateListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw exception(EVALUATE_BATCH_DELETE_FAILED);
        }

        List<Long> distinctIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(distinctIds)) {
            throw exception(EVALUATE_BATCH_DELETE_FAILED);
        }

        List<EvaluateDO> evaluateList = evaluateMapper.selectBatchIds(distinctIds);
        if (CollUtil.isEmpty(evaluateList) || evaluateList.size() != distinctIds.size()) {
            throw exception(EVALUATE_NOT_EXISTS);
        }

        int deleteRows = evaluateMapper.deleteByIds(distinctIds);
        if (deleteRows <= 0) {
            throw exception(EVALUATE_BATCH_DELETE_FAILED);
        }
    }

    @Override
    public EvaluateDO getEvaluate(Long id) {
        return evaluateMapper.selectById(id);
    }

    @Override
    public EvaluateRespVO getEvaluateDetail(Long id) {
        EvaluateRespVO detail = evaluateMapper.selectDetailById(id);
        if (detail == null) {
            throw exception(EVALUATE_NOT_EXISTS);
        }
        fillDisplayFields(detail);
        return detail;
    }

    @Override
    public PageResult<EvaluateRespVO> getEvaluatePage(EvaluatePageReqVO pageReqVO) {
        PageResult<EvaluateRespVO> pageResult = evaluateMapper.selectPage(pageReqVO);
        if (pageResult == null || CollUtil.isEmpty(pageResult.getList())) {
            return pageResult;
        }
        pageResult.getList().forEach(this::fillDisplayFields);
        return pageResult;
    }


    private void validateEvaluateExists(Long id) {
        if (id == null) {
            throw exception(EVALUATE_NOT_EXISTS);
        }
        EvaluateDO evaluateDO = evaluateMapper.selectById(id);
        if (evaluateDO == null) {
            throw exception(EVALUATE_NOT_EXISTS);
        }
    }

    /**
     * 保存参数校验。
     *
     * <p>注解已经覆盖了大部分字段，这里继续兜底是为了防止旧调用方绕过 Controller。</p>
     */
    private void validateSaveReqVO(EvaluateSaveReqVO reqVO, boolean create) {
        if (reqVO == null) {
            throw exception(create ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }
        if (reqVO.getStoreId() == null || reqVO.getOrderId() == null || reqVO.getRoomId() == null) {
            throw exception(create ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }
        if (StrUtil.isBlank(reqVO.getSubmitPhone()) || StrUtil.isBlank(reqVO.getContent())) {
            throw exception(create ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }
        if (reqVO.getScore() == null || reqVO.getScore() < 1 || reqVO.getScore() > 5) {
            throw exception(create ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }
        if (reqVO.getSubmitPhone().length() > 50
                || StrUtil.length(reqVO.getName()) > 50
                || StrUtil.length(reqVO.getContent()) > 255
                || StrUtil.length(reqVO.getImage()) > 255
                || StrUtil.length(reqVO.getUpdateBy()) > 50) {
            throw exception(create ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }
    }

    private void normalizeEvaluate(EvaluateDO evaluate) {
        if (evaluate == null) {
            return;
        }
        evaluate.setSubmitPhone(StrUtil.trim(evaluate.getSubmitPhone()));
        evaluate.setName(StrUtil.trim(evaluate.getName()));
        evaluate.setImage(StrUtil.trim(evaluate.getImage()));
        evaluate.setContent(StrUtil.trim(evaluate.getContent()));
        evaluate.setUpdateBy(StrUtil.trim(evaluate.getUpdateBy()));
        if (evaluate.getStatus() == null) {
            evaluate.setStatus(DEFAULT_EVALUATED_STATUS);
        }
    }

    private void fillDisplayFields(EvaluateRespVO respVO) {
        if (respVO == null) {
            return;
        }
        respVO.setBuildName((buildBuildName(respVO.getRoomId())));
        respVO.setStatusName(buildStatusName(respVO.getStatus()));
    }

    private String buildStatusName(Integer status) {
        if (status == null) {
            return "未知";
        }
        if (Objects.equals(status, DEFAULT_EVALUATED_STATUS)) {
            return "已评价";
        }
        if (Objects.equals(status, 0)) {
            return "未评价";
        }
        return "状态" + status;
    }

    private String buildBuildName(Long roomId) {
        if (roomId == null) {
            return null;
        }

        RoomDO room = roomMapper.selectById(roomId);
        if (room == null || room.getBuildId() == null) {
            return null;
        }
        BuildDO buildDO = buildMapper.selectById(room.getBuildId());
        if (buildDO == null) {
            return null;
        }
        return buildDO.getName();
    }
}