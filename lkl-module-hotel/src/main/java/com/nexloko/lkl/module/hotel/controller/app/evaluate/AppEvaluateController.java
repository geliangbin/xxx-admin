package com.nexloko.lkl.module.hotel.controller.app.evaluate;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateRespVO;
import com.nexloko.lkl.module.hotel.service.evaluate.EvaluateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "B端小程序 - 酒店评价")
@RestController
@RequestMapping("/hotel/evaluate")
@Validated
public class AppEvaluateController {

    @Resource
    private EvaluateService evaluateService;

    @GetMapping("/page")
    @Operation(summary = "获得酒店评价分页")
    public CommonResult<PageResult<EvaluateRespVO>> getEvaluatePage(@Valid EvaluatePageReqVO pageReqVO) {
        return success(evaluateService.getEvaluatePage(pageReqVO));
    }


}
