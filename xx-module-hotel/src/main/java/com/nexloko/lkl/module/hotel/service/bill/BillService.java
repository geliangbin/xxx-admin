package com.nexloko.lkl.module.hotel.service.bill;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillProcessReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillSaveReqVO;

import javax.validation.Valid;

/** 酒店发票管理 Service 接口。 */
public interface BillService {

    BillRespVO getBill(Long id, Long storeId);

    PageResult<BillRespVO> getBillPage(BillPageReqVO pageReqVO);

    /** 新增后台发票记录。小程序链路仍以 C 端 api/bill/add 创建的工单为准。 */
    Long createBill(@Valid BillSaveReqVO createReqVO);

    /** 修改后台发票记录；待处理记录改为已开发票/已拒绝/已取消时同步关联工单。 */
    void updateBill(@Valid BillSaveReqVO updateReqVO);

    /** 删除后台发票记录；待处理记录会同步取消关联工单。 */
    void deleteBill(Long id, Long storeId);

    /** 上传发票文件并完成开票，或拒绝开票申请。 */
    void processBill(@Valid BillProcessReqVO processReqVO);

    /** 将已开具的发票发送到申请邮箱。 */
    void sendBillEmail(Long id, Long storeId);
}
