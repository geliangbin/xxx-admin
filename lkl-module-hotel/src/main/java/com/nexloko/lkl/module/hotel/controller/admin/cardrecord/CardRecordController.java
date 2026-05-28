package com.nexloko.lkl.module.hotel.controller.admin.cardrecord;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 酒店制卡记录")
@RestController
@RequestMapping("/hotel/card-record")
@Validated
public class CardRecordController {

    @Resource
    private CardRecordService cardRecordService;

    @PostMapping("/create")
    @Operation(summary = "创建酒店制卡记录")
    @PreAuthorize("@ss.hasPermission('hotel:card-record:create')")
    public CommonResult<Long> createCardRecord(@Valid @RequestBody CardRecordSaveReqVO createReqVO) {
        return success(cardRecordService.createCardRecord(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新酒店制卡记录")
    @PreAuthorize("@ss.hasPermission('hotel:card-record:update')")
    public CommonResult<Boolean> updateCardRecord(@Valid @RequestBody CardRecordSaveReqVO updateReqVO) {
        cardRecordService.updateCardRecord(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除酒店制卡记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:card-record:delete')")
    public CommonResult<Boolean> deleteCardRecord(@RequestParam("id") Long id) {
        cardRecordService.deleteCardRecord(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除酒店制卡记录")
                @PreAuthorize("@ss.hasPermission('hotel:card-record:delete')")
    public CommonResult<Boolean> deleteCardRecordList(@RequestParam("ids") List<Long> ids) {
        cardRecordService.deleteCardRecordListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得酒店制卡记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:card-record:query')")
    public CommonResult<CardRecordRespVO> getCardRecord(@RequestParam("id") Long id) {
        CardRecordDO cardRecord = cardRecordService.getCardRecord(id);
        return success(BeanUtils.toBean(cardRecord, CardRecordRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得酒店制卡记录分页")
    @PreAuthorize("@ss.hasPermission('hotel:card-record:query')")
    public CommonResult<PageResult<CardRecordRespVO>> getCardRecordPage(@Valid CardRecordPageReqVO pageReqVO) {
        PageResult<CardRecordDO> pageResult = cardRecordService.getCardRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, CardRecordRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出酒店制卡记录 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:card-record:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportCardRecordExcel(@Valid CardRecordPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<CardRecordDO> list = cardRecordService.getCardRecordPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "酒店制卡记录.xls", "数据", CardRecordRespVO.class,
                        BeanUtils.toBean(list, CardRecordRespVO.class));
    }

}