package com.nexloko.lkl.module.erp.service.sign;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.sign.ErpSignDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 签收记录 Service 接口
 *
 * @author lkl
 */
public interface ErpSignService {

    /**
     * 创建签收记录
     */
    Long createSign(@Valid ErpSignSaveReqVO createReqVO);

    /**
     * 更新签收记录
     */
    void updateSign(@Valid ErpSignSaveReqVO updateReqVO);

    /**
     * 删除签收记录
     */
    void deleteSign(Long id);

    /**
     * 获得签收记录
     */
    ErpSignDO getSign(Long id);

    /**
     * 获得签收记录分页
     */
    PageResult<ErpSignDO> getSignPage(ErpSignPageReqVO pageReqVO);

    /**
     * 获得签收记录列表
     */
    List<ErpSignDO> getSignList();

    /**
     * 按门店（酒店）获得签收记录列表
     *
     * @param storeId 门店编号，对应 h_store.id
     * @return 该门店下的签收记录列表
     */
    List<ErpSignDO> getSignListByStoreId(Long storeId);

    /**
     * 更新签收记录状态
     *
     * @param signId 签收记录编号
     * @param status 新状态
     */
    void updateSignStatus(Long signId, Integer status);

}