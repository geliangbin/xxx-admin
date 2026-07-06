package com.nexloko.lkl.module.system.controller.admin.helpdoc;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocRespVO;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.helpdoc.HelpDocDO;
import com.nexloko.lkl.module.system.service.helpdoc.HelpDocService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 帮助中心")
@RestController
@RequestMapping("/system/help-doc")
@Validated
public class HelpDocController {

    @Resource
    private HelpDocService helpDocService;

    @GetMapping("/list")
    @Operation(summary = "获得启用的帮助中心文档列表")
    public CommonResult<List<HelpDocRespVO>> getEnabledHelpDocList() {
        List<HelpDocDO> list = helpDocService.getEnabledHelpDocList();
        return success(BeanUtils.toBean(list, HelpDocRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得帮助中心文档分页")
    @PreAuthorize("@ss.hasPermission('system:help-doc:query')")
    public CommonResult<PageResult<HelpDocRespVO>> getHelpDocPage(@Valid HelpDocPageReqVO pageReqVO) {
        PageResult<HelpDocDO> pageResult = helpDocService.getHelpDocPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, HelpDocRespVO.class));
    }

    @GetMapping("/get")
    @Operation(summary = "获得帮助中心文档")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('system:help-doc:query')")
    public CommonResult<HelpDocRespVO> getHelpDoc(@RequestParam("id") Long id) {
        HelpDocDO helpDoc = helpDocService.getHelpDoc(id);
        return success(BeanUtils.toBean(helpDoc, HelpDocRespVO.class));
    }

    @PostMapping("/create")
    @Operation(summary = "创建帮助中心文档")
    @PreAuthorize("@ss.hasPermission('system:help-doc:create')")
    public CommonResult<Long> createHelpDoc(@Valid @RequestBody HelpDocSaveReqVO createReqVO) {
        return success(helpDocService.createHelpDoc(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新帮助中心文档")
    @PreAuthorize("@ss.hasPermission('system:help-doc:update')")
    public CommonResult<Boolean> updateHelpDoc(@Valid @RequestBody HelpDocSaveReqVO updateReqVO) {
        helpDocService.updateHelpDoc(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除帮助中心文档")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('system:help-doc:delete')")
    public CommonResult<Boolean> deleteHelpDoc(@RequestParam("id") Long id) {
        helpDocService.deleteHelpDoc(id);
        return success(true);
    }
}
