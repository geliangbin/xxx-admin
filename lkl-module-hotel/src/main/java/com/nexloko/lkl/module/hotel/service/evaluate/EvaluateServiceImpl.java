package com.nexloko.lkl.module.hotel.service.evaluate;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;
import com.nexloko.lkl.module.hotel.dal.mysql.evaluate.EvaluateMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.EVALUATE_BATCH_DELETE_FAILED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.EVALUATE_CREATE_FAILED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.EVALUATE_DELETE_FAILED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.EVALUATE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.EVALUATE_UPDATE_FAILED;

/**
 * 酒店评价 Service 实现类
 *
 * 说明：
 * 1. 数据库表结构保持不变
 * 2. 酒店评价允许重复，不做 room_id / order_id / content 唯一校验
 * 3. 只补充必要的业务校验，防止无效数据写入
 *
 * @author 耐克斯
 */
@Service
@Validated
public class EvaluateServiceImpl implements EvaluateService {

    @Resource
    private EvaluateMapper evaluateMapper;

    /**
     * 新增评价
     *
     * 业务说明：
     * 1. 允许重复评价，不校验“同房间唯一”“同订单唯一”“内容唯一”
     * 2. 只校验基础字段合法性
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createEvaluate(EvaluateSaveReqVO createReqVO) {
        // 1. 参数校验
        validateCreateReqVO(createReqVO);

        // 2. 转换对象
        EvaluateDO evaluate = BeanUtils.toBean(createReqVO, EvaluateDO.class);

        // 3. 补齐时间字段（数据库不改，就在代码层补）
        LocalDateTime now = LocalDateTime.now();
        if (evaluate.getCreateTime() == null) {
            evaluate.setCreateTime(now);
        }
        evaluate.setUpdateTime(now);

        // 4. 插入
        int insertRows = evaluateMapper.insert(evaluate);
        if (insertRows <= 0) {
            throw exception(EVALUATE_CREATE_FAILED);
        }

        // 5. 返回主键
        return evaluate.getId();
    }

    /**
     * 修改评价
     *
     * 说明：
     * 1. 修改时不做唯一性校验
     * 2. 只校验主键、存在性、以及传入字段本身是否合法
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEvaluate(EvaluateSaveReqVO updateReqVO) {
        // 1. 主键判空
        if (updateReqVO == null || updateReqVO.getId() == null) {
            throw exception(EVALUATE_NOT_EXISTS);
        }

        // 2. 校验数据是否存在
        validateEvaluateExists(updateReqVO.getId());

        // 3. 校验更新参数
        validateUpdateReqVO(updateReqVO);

        // 4. 转换对象
        EvaluateDO updateObj = BeanUtils.toBean(updateReqVO, EvaluateDO.class);

        // 5. 更新时间
        updateObj.setUpdateTime(LocalDateTime.now());

        // 6. 更新
        int updateRows = evaluateMapper.updateById(updateObj);
        if (updateRows <= 0) {
            throw exception(EVALUATE_UPDATE_FAILED);
        }
    }

    /**
     * 删除单条评价
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEvaluate(Long id) {
        // 1. 校验存在
        validateEvaluateExists(id);

        // 2. 删除
        int deleteRows = evaluateMapper.deleteById(id);
        if (deleteRows <= 0) {
            throw exception(EVALUATE_DELETE_FAILED);
        }
    }

    /**
     * 批量删除评价
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteEvaluateListByIds(List<Long> ids) {
        // 1. 判空
        if (CollUtil.isEmpty(ids)) {
            throw exception(EVALUATE_BATCH_DELETE_FAILED);
        }

        // 2. 去重 + 去空，避免重复 ID 导致 size 校验误判
        List<Long> distinctIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(distinctIds)) {
            throw exception(EVALUATE_BATCH_DELETE_FAILED);
        }

        // 3. 校验是否都存在
        List<EvaluateDO> evaluateList = evaluateMapper.selectBatchIds(distinctIds);
        if (CollUtil.isEmpty(evaluateList) || evaluateList.size() != distinctIds.size()) {
            throw exception(EVALUATE_NOT_EXISTS);
        }

        // 4. 批量删除
        int deleteRows = evaluateMapper.deleteByIds(distinctIds);
        if (deleteRows <= 0) {
            throw exception(EVALUATE_BATCH_DELETE_FAILED);
        }
    }

    /**
     * 根据 ID 查询评价
     */
    @Override
    public EvaluateDO getEvaluate(Long id) {
        return evaluateMapper.selectById(id);
    }

    /**
     * 分页查询评价
     */
    @Override
    public PageResult<EvaluateDO> getEvaluatePage(EvaluatePageReqVO pageReqVO) {
        return evaluateMapper.selectPage(pageReqVO);
    }

    /**
     * 校验评价是否存在
     *
     * @param id 评价 ID
     */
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
     * 新增时校验
     */
    private void validateCreateReqVO(EvaluateSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(EVALUATE_CREATE_FAILED);
        }

        // 这些字段从业务上建议必填
        if (reqVO.getStoreId() == null) {
            throw exception(EVALUATE_CREATE_FAILED);
        }
        if (reqVO.getOrderId() == null) {
            throw exception(EVALUATE_CREATE_FAILED);
        }
        if (reqVO.getRoomId() == null) {
            throw exception(EVALUATE_CREATE_FAILED);
        }

        // 评分校验（1-5）
        validateScore(reqVO.getScore(), true);

        // 字段长度校验
        validateTextFields(reqVO, true);
    }

    /**
     * 更新时校验
     *
     * 更新场景不强制 hotelId/orderId/roomId 必传，
     * 因为很多时候只是改内容、评分、状态等字段。
     */
    private void validateUpdateReqVO(EvaluateSaveReqVO reqVO) {
        if (reqVO == null || reqVO.getId() == null) {
            throw exception(EVALUATE_NOT_EXISTS);
        }

        // 只校验传入字段是否合法，不做唯一性判断
        validateScore(reqVO.getScore(), false);
        validateTextFields(reqVO, false);
    }

    /**
     * 评分校验
     *
     * @param score    评分
     * @param isCreate 是否新增场景
     */
    private void validateScore(Integer score, boolean isCreate) {
        // 新增时建议必填
        if (isCreate && score == null) {
            throw exception(EVALUATE_CREATE_FAILED);
        }

        // 更新时如果没传，则不校验
        if (score == null) {
            return;
        }

        if (score < 1 || score > 5) {
            throw exception(isCreate ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }
    }

    /**
     * 文本字段校验
     *
     * 保持数据库原样，所以在代码层做长度约束，避免 SQL 截断或异常。
     */
    private void validateTextFields(EvaluateSaveReqVO reqVO, boolean isCreate) {
        // submitPhone varchar(50)
        if (StrUtil.isNotBlank(reqVO.getSubmitPhone()) && reqVO.getSubmitPhone().length() > 50) {
            throw exception(isCreate ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }

        // name varchar(50)
        if (StrUtil.isNotBlank(reqVO.getName()) && reqVO.getName().length() > 50) {
            throw exception(isCreate ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }

        // content varchar(255)
        if (StrUtil.isNotBlank(reqVO.getContent()) && reqVO.getContent().length() > 255) {
            throw exception(isCreate ? EVALUATE_CREATE_FAILED : EVALUATE_UPDATE_FAILED);
        }

    }

}