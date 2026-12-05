package com.nexloko.lkl.module.hotel.controller.admin.testrecord;

import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.TestRecordDO;
import com.nexloko.lkl.module.hotel.service.testrecord.TestRecordService;

@Tag(name = "管理后台 - 门锁测试记录")
@RestController
@RequestMapping("/hotel/test-record")
@Validated
public class TestRecordController {

    @Resource
    private TestRecordService testRecordService;

    @PostMapping("/create")
    @Operation(summary = "创建门锁测试记录")
    @PreAuthorize("@ss.hasPermission('hotel:test-record:create')")
    public CommonResult<Long> createTestRecord(@Valid @RequestBody TestRecordSaveReqVO createReqVO) {
        return success(testRecordService.createTestRecord(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新门锁测试记录")
    @PreAuthorize("@ss.hasPermission('hotel:test-record:update')")
    public CommonResult<Boolean> updateTestRecord(@Valid @RequestBody TestRecordSaveReqVO updateReqVO) {
        testRecordService.updateTestRecord(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除门锁测试记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:test-record:delete')")
    public CommonResult<Boolean> deleteTestRecord(@RequestParam("id") Long id) {
        testRecordService.deleteTestRecord(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除门锁测试记录")
                @PreAuthorize("@ss.hasPermission('hotel:test-record:delete')")
    public CommonResult<Boolean> deleteTestRecordList(@RequestParam("ids") List<Long> ids) {
        testRecordService.deleteTestRecordListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得门锁测试记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:test-record:query')")
    public CommonResult<TestRecordRespVO> getTestRecord(@RequestParam("id") Long id) {
        TestRecordDO testRecord = testRecordService.getTestRecord(id);
        return success(BeanUtils.toBean(testRecord, TestRecordRespVO.class));
    }

    @GetMapping("/list")
    @Operation(summary = "获得门锁测试记录列表")
    public CommonResult<List<TestRecordRespVO>> getTestRecordList() {
        List<TestRecordDO> list = testRecordService.getTestRecordList();
        return success(BeanUtils.toBean(list, TestRecordRespVO.class));
    }



    @GetMapping("/page")
    @Operation(summary = "获得门锁测试记录分页")
    @PreAuthorize("@ss.hasPermission('hotel:test-record:query')")
    public CommonResult<PageResult<TestRecordRespVO>> getTestRecordPage(@Valid TestRecordPageReqVO pageReqVO) {
        PageResult<TestRecordDO> pageResult = testRecordService.getTestRecordPage(pageReqVO);

        PageResult<TestRecordRespVO> respVOPageResult = BeanUtils.toBean(pageResult, TestRecordRespVO.class);

        System.out.println("原始DO第一页第一条 = " + (pageResult.getList().isEmpty() ? "空" : pageResult.getList().get(0)));
        System.out.println("转换后VO第一页第一条 = " + (respVOPageResult.getList().isEmpty() ? "空" : respVOPageResult.getList().get(0)));

        return success(respVOPageResult);
    }
    @GetMapping("/export-excel")
    @Operation(summary = "导出门锁测试记录 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:test-record:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportTestRecordExcel(@Valid TestRecordPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<TestRecordDO> list = testRecordService.getTestRecordPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "门锁测试记录.xls", "数据", TestRecordRespVO.class,
                        BeanUtils.toBean(list, TestRecordRespVO.class));
    }

}