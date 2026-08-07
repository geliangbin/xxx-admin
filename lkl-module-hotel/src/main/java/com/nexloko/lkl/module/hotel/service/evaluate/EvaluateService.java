package com.nexloko.lkl.module.hotel.service.evaluate;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 酒店评价 Service 接口
 *
 * @author 耐克斯
 */
public interface EvaluateService {

    /**
     * 创建酒店评价
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createEvaluate(@Valid EvaluateSaveReqVO createReqVO);

    /**
     * 更新酒店评价
     *
     * @param updateReqVO 更新信息
     */
    void updateEvaluate(@Valid EvaluateSaveReqVO updateReqVO);

    /**
     * 删除酒店评价
     *
     * @param id 编号
     */
    void deleteEvaluate(Long id);

    /**
     * 批量删除酒店评价
     *
     * @param ids 编号
     */
    void deleteEvaluateListByIds(List<Long> ids);

    /**
     * 获得酒店评价原始对象
     *
     * @param id 编号
     * @return 酒店评价
     */
    EvaluateDO getEvaluate(Long id);

    /**
     * 获得酒店评价详情（带门店、房间、订单展示字段）
     *
     * @param id 编号
     * @return 酒店评价详情
     */
    EvaluateRespVO getEvaluateDetail(Long id);

    /**
     * 获得酒店评价分页（带门店、房间、订单展示字段）
     *
     * @param pageReqVO 分页查询
     * @return 酒店评价分页
     */
    PageResult<EvaluateRespVO> getEvaluatePage(EvaluatePageReqVO pageReqVO);

}
