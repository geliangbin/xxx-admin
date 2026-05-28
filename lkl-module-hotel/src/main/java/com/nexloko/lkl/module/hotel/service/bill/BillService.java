package com.nexloko.lkl.module.hotel.service.bill;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 酒店发票管理 Service 接口
 *
 * @author 耐克斯
 */
public interface BillService {

    /**
     * 创建酒店发票管理
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createBill(@Valid BillSaveReqVO createReqVO);

    /**
     * 更新酒店发票管理
     *
     * @param updateReqVO 更新信息
     */
    void updateBill(@Valid BillSaveReqVO updateReqVO);

    /**
     * 删除酒店发票管理
     *
     * @param id 编号
     */
    void deleteBill(Long id);

    /**
    * 批量删除酒店发票管理
    *
    * @param ids 编号
    */
    void deleteBillListByIds(List<Long> ids);

    /**
     * 获得酒店发票管理
     *
     * @param id 编号
     * @return 酒店发票管理
     */
    BillDO getBill(Long id);

    /**
     * 获得酒店发票管理分页
     *
     * @param pageReqVO 分页查询
     * @return 酒店发票管理分页
     */
    PageResult<BillDO> getBillPage(BillPageReqVO pageReqVO);

}