package com.nexloko.lkl.module.hotel.controller.admin.floor;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.service.floor.FloorService;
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
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 楼层")
@RestController
@RequestMapping("/hotel/floor")
@Validated
public class FloorController {

    @Resource
    private FloorService floorService;

    @Resource
    private BuildMapper buildMapper;

    @PostMapping("/create")
    @Operation(summary = "新增酒店楼层")
    @PreAuthorize("@ss.hasPermission('hotel:floor:create')")
    public CommonResult<Long> createFloor(@Valid @RequestBody FloorCreateReqVO reqVO) {
        return success(floorService.createFloor(reqVO));
    }

    @PostMapping("/batchAdd")
    @Operation(summary = "批量添加酒店楼层")
    @PreAuthorize("@ss.hasPermission('hotel:floor:create')")
    public CommonResult<FloorBatchAddRespVO> batchAddFloors(@Valid @RequestBody FloorBatchAddReqVO reqVO) {
        return success(floorService.batchAddFloors(reqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "修改酒店楼层")
    @PreAuthorize("@ss.hasPermission('hotel:floor:update')")
    public CommonResult<Boolean> updateFloor(@Valid @RequestBody FloorUpdateReqVO reqVO) {
        floorService.updateFloor(reqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除酒店楼层")
    @Parameter(name = "id", description = "楼层 ID", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:floor:delete')")
    public CommonResult<Boolean> deleteFloor(
            @RequestParam("id") Long id,
            @RequestParam("storeId") Long storeId) {
        floorService.deleteFloor(id, storeId);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除酒店楼层")
    @Parameter(name = "ids", description = "楼层 ID 集合", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:floor:delete')")
    public CommonResult<Boolean> deleteFloorList(
            @RequestParam("ids") Collection<Long> ids,
            @RequestParam("storeId") Long storeId) {
        floorService.deleteFloorList(ids, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得酒店楼层详情")
    @Parameter(name = "id", description = "楼层 ID", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:floor:query')")
    public CommonResult<FloorRespVO> getFloor(
            @RequestParam("id") Long id,
            @RequestParam("storeId") Long storeId) {
        FloorDO floor = floorService.getFloor(id, storeId);
        FloorRespVO respVO = BeanUtils.toBean(floor, FloorRespVO.class);

        BuildDO build = buildMapper.selectByIdAndStoreId(floor.getBuildId(), floor.getStoreId());
        if (build != null) {
            respVO.setBuildName(build.getName());
        }

        return success(respVO);
    }

    @GetMapping("/page")
    @Operation(summary = "获得酒店楼层分页")
    @PreAuthorize("@ss.hasPermission('hotel:floor:query')")
    public CommonResult<PageResult<FloorRespVO>> getFloorPage(@Valid FloorPageReqVO pageReqVO) {
        PageResult<FloorDO> pageResult = floorService.getFloorPage(pageReqVO);

        List<FloorRespVO> respList = buildFloorRespList(pageResult.getList(), pageReqVO.getStoreId());

        return success(new PageResult<>(respList, pageResult.getTotal()));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出酒店楼层 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:floor:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportFloorExcel(@Valid FloorPageReqVO pageReqVO, HttpServletResponse response) throws IOException {
        List<FloorDO> list = floorService.getFloorList(pageReqVO);

        List<FloorRespVO> respList = buildFloorRespList(list, pageReqVO.getStoreId());
        List<FloorExcelVO> excelList = BeanUtils.toBean(respList, FloorExcelVO.class);

        ExcelUtils.write(response, "酒店楼层.xls", "楼层数据", FloorExcelVO.class, excelList);
    }

    /**
     * 构建楼层返回列表，并补充楼栋名称
     */
    private List<FloorRespVO> buildFloorRespList(List<FloorDO> floorList, Long storeId) {
        if (floorList == null || floorList.isEmpty()) {
            return Collections.emptyList();
        }

        List<BuildDO> buildList = buildMapper.selectListByStoreId(storeId);
        Map<Long, BuildDO> buildMap = buildList.stream()
                .collect(Collectors.toMap(BuildDO::getId, Function.identity(), (a, b) -> a));

        return floorList.stream().map(floor -> {
            FloorRespVO respVO = BeanUtils.toBean(floor, FloorRespVO.class);

            BuildDO build = buildMap.get(floor.getBuildId());
            if (build != null) {
                respVO.setBuildName(build.getName());
            }

            return respVO;
        }).collect(Collectors.toList());
    }
}