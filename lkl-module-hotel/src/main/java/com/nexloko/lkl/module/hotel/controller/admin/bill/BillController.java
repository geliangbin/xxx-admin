package com.nexloko.lkl.module.hotel.controller.admin.bill;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillProcessReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillSaveReqVO;
import com.nexloko.lkl.module.hotel.service.bill.BillService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 酒店发票管理")
@RestController
@RequestMapping("/hotel/bill")
@Validated
@Slf4j
public class BillController {

    @Resource
    private BillService billService;

    @GetMapping("/get")
    @Operation(summary = "获取发票详情")
    @PreAuthorize("@ss.hasPermission('hotel:bill:query')")
    public CommonResult<BillRespVO> getBill(@RequestParam("id") Long id,
                                            @RequestParam("storeId") Long storeId) {
        return success(billService.getBill(id, storeId));
    }

    @GetMapping("/page")
    @Operation(summary = "获取发票分页")
    @PreAuthorize("@ss.hasPermission('hotel:bill:query')")
    public CommonResult<PageResult<BillRespVO>> getBillPage(@Valid BillPageReqVO pageReqVO) {
        return success(billService.getBillPage(pageReqVO));
    }


    @PostMapping("/create")
    @Operation(summary = "新增发票记录")
    @PreAuthorize("@ss.hasPermission('hotel:bill:process')")
    public CommonResult<Long> createBill(@Valid @RequestBody BillSaveReqVO createReqVO) {
        Long id = billService.createBill(createReqVO);
        if (Boolean.TRUE.equals(createReqVO.getSendEmail()) && Integer.valueOf(1).equals(createReqVO.getStatus())) {
            billService.sendBillEmail(id, createReqVO.getStoreId());
        }
        return success(id);
    }

    @PutMapping("/update")
    @Operation(summary = "修改发票记录", description = "待处理发票改为已开发票/已拒绝/已取消时，会同步发票工单、聊天工单和小程序通知")
    @PreAuthorize("@ss.hasPermission('hotel:bill:process')")
    public CommonResult<Boolean> updateBill(@Valid @RequestBody BillSaveReqVO updateReqVO) {
        billService.updateBill(updateReqVO);
        if (Boolean.TRUE.equals(updateReqVO.getSendEmail()) && Integer.valueOf(1).equals(updateReqVO.getStatus())) {
            try {
                billService.sendBillEmail(updateReqVO.getId(), updateReqVO.getStoreId());
            } catch (Exception ex) {
                log.warn("发票已保存/开具，但邮件发送失败，可在列表中点击重新发送。billId={}, storeId={}",
                        updateReqVO.getId(), updateReqVO.getStoreId(), ex);
            }
        }
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除发票记录")
    @PreAuthorize("@ss.hasPermission('hotel:bill:process')")
    public CommonResult<Boolean> deleteBill(@RequestParam("id") Long id,
                                            @RequestParam("storeId") Long storeId) {
        billService.deleteBill(id, storeId);
        return success(true);
    }

    @PostMapping("/process")
    @Operation(summary = "完成或拒绝发票申请", description = "开票通过时必须先上传发票文件")
    @PreAuthorize("@ss.hasPermission('hotel:bill:process')")
    public CommonResult<Boolean> processBill(@Valid @RequestBody BillProcessReqVO processReqVO) {
        billService.processBill(processReqVO);
        // 事务已在 processBill 返回前提交，再尝试发送邮件。
        // 邮件失败只记录 emailStatus=2，不能把已经成功的开票结果返回成“处理失败”，
        // 否则前端重试会得到“已处理”并造成用户误判。
        if (Boolean.TRUE.equals(processReqVO.getSendEmail()) && Integer.valueOf(1).equals(processReqVO.getStatus())) {
            try {
                billService.sendBillEmail(processReqVO.getId(), processReqVO.getStoreId());
            } catch (Exception ex) {
                log.warn("发票已开具，但邮件发送失败，可在列表中点击重新发送。billId={}, storeId={}",
                        processReqVO.getId(), processReqVO.getStoreId(), ex);
            }
        }
        return success(true);
    }

    @PostMapping("/send-email")
    @Operation(summary = "重新发送发票邮件")
    @PreAuthorize("@ss.hasPermission('hotel:bill:send-email')")
    public CommonResult<Boolean> sendBillEmail(@RequestParam("id") Long id,
                                               @RequestParam("storeId") Long storeId) {
        billService.sendBillEmail(id, storeId);
        return success(true);
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出发票 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:bill:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportBillExcel(@Valid BillPageReqVO pageReqVO,
                                HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<BillRespVO> list = billService.getBillPage(pageReqVO).getList();
        ExcelUtils.write(response, "酒店发票管理.xls", "发票数据", BillRespVO.class, list);
    }
}
