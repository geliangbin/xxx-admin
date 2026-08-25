package com.nexloko.lkl.module.hotel.controller.admin.log;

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

import com.nexloko.lkl.module.hotel.controller.admin.log.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.RoomLockLogPageRespVO;
import com.nexloko.lkl.module.hotel.service.liveorder.convert.LockLogViewConverter;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import cn.hutool.core.util.StrUtil;

@Tag(name = "管理后台 - 日志记录")
@RestController
@RequestMapping("/lock/log")
@Validated
public class LogController {

    @Resource
    private LogService logService;

    @Resource
    private RoomMapper roomMapper;

    @PostMapping("/create")
    @Operation(summary = "创建日志记录")
    @PreAuthorize("@ss.hasPermission('lock:log:create')")
    public CommonResult<Long> createLog(@Valid @RequestBody LogSaveReqVO createReqVO) {
        return success(logService.createLog(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新日志记录")
    @PreAuthorize("@ss.hasPermission('lock:log:update')")
    public CommonResult<Boolean> updateLog(@Valid @RequestBody LogSaveReqVO updateReqVO) {
        logService.updateLog(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除日志记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('lock:log:delete')")
    public CommonResult<Boolean> deleteLog(@RequestParam("id") Long id) {
        logService.deleteLog(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除日志记录")
                @PreAuthorize("@ss.hasPermission('lock:log:delete')")
    public CommonResult<Boolean> deleteLogList(@RequestParam("ids") List<Long> ids) {
        logService.deleteLogListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得日志记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<LogRespVO> getLog(@RequestParam("id") Long id) {
        LogDO log = logService.getLog(id);
        return success(toRespVO(log, loadRoomsByStore(Collections.singletonList(log))));
    }

    @GetMapping("/page")
    @Operation(summary = "获得日志记录分页")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<PageResult<LogRespVO>> getLogPage(@Valid LogPageReqVO pageReqVO) {
        return success(queryLogPage(pageReqVO));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出日志记录 Excel")
    @PreAuthorize("@ss.hasPermission('lock:log:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportLogExcel(@Valid LogPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        PageResult<LogRespVO> pageResult = queryLogPage(pageReqVO);
        List<LogRespVO> responseList = pageResult == null || pageResult.getList() == null
                ? Collections.emptyList() : pageResult.getList();
        ExcelUtils.write(response, "日志记录.xls", "数据", LogRespVO.class, responseList);
    }

    /**
     * 查询并统一转换门锁日志。
     *
     * <p>dataChannel 是由 {@link LockLogViewConverter} 根据平台、类型、协议头和日志内容动态计算的展示字段，
     * MongoDB 历史数据中没有可直接查询的数据通道列。因此，仅在指定 dataChannel 时先读取其它条件命中的日志，
     * 使用和页面展示完全相同的转换器精确筛选，再重新计算分页总数；导出也复用此方法，保证列表与 Excel 一致。</p>
     */
    private PageResult<LogRespVO> queryLogPage(LogPageReqVO pageReqVO) {
        String dataChannel = StrUtil.trimToNull(pageReqVO == null ? null : pageReqVO.getDataChannel());
        if (StrUtil.isBlank(dataChannel)) {
            return toRespPage(logService.getLogPage(pageReqVO));
        }

        LogPageReqVO unpagedReqVO = BeanUtils.toBean(pageReqVO, LogPageReqVO.class);
        unpagedReqVO.setPageNo(1);
        unpagedReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);

        PageResult<LogDO> allPageResult = logService.getLogPage(unpagedReqVO);
        List<LogDO> allLogs = allPageResult == null || allPageResult.getList() == null
                ? Collections.emptyList() : allPageResult.getList();
        List<LogDO> matchedLogs = new ArrayList<>();
        for (LogDO log : allLogs) {
            RoomLockLogPageRespVO view = LockLogViewConverter.convert(log, null, null);
            if (StrUtil.equalsIgnoreCase(dataChannel, view.getDataChannel())) {
                matchedLogs.add(log);
            }
        }

        List<LogDO> currentPageLogs = paginate(matchedLogs,
                pageReqVO == null ? null : pageReqVO.getPageNo(),
                pageReqVO == null ? null : pageReqVO.getPageSize());
        return toRespPage(currentPageLogs, (long) matchedLogs.size());
    }

    private List<LogDO> paginate(List<LogDO> logs, Integer pageNo, Integer pageSize) {
        if (logs == null || logs.isEmpty()) {
            return Collections.emptyList();
        }
        if (pageSize == null || PageParam.PAGE_SIZE_NONE.equals(pageSize)) {
            return logs;
        }

        int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize < 1 ? 10 : pageSize;
        long from = (long) (safePageNo - 1) * safePageSize;
        if (from >= logs.size()) {
            return Collections.emptyList();
        }
        int fromIndex = (int) from;
        int toIndex = Math.min(fromIndex + safePageSize, logs.size());
        return new ArrayList<>(logs.subList(fromIndex, toIndex));
    }

    private PageResult<LogRespVO> toRespPage(PageResult<LogDO> pageResult) {
        List<LogDO> logs = pageResult == null || pageResult.getList() == null
                ? Collections.emptyList() : pageResult.getList();
        return toRespPage(logs, pageResult == null ? 0L : pageResult.getTotal());
    }

    private PageResult<LogRespVO> toRespPage(List<LogDO> logs, Long total) {
        List<LogRespVO> responseList = new ArrayList<>();
        Map<Long, List<RoomDO>> roomsByStore = loadRoomsByStore(logs);
        for (LogDO log : logs) {
            responseList.add(toRespVO(log, roomsByStore));
        }
        return new PageResult<>(responseList, total == null ? 0L : total);
    }

    /**
     * 基础日志字段与协议解析字段统一转换。
     * 页面与 Excel 共用同一套解码结果，避免列表正确、导出又按旧逻辑展示。
     */
    private LogRespVO toRespVO(LogDO log, Map<Long, List<RoomDO>> roomsByStore) {
        if (log == null) {
            return null;
        }
        LogRespVO resp = BeanUtils.toBean(log, LogRespVO.class);
        RoomDO room = resolveRoom(log, roomsByStore);
        String roomNo = room == null ? log.getRoom() : room.getNum();
        String roomAlias = room == null ? null : room.getNickNum();
        RoomLockLogPageRespVO view = LockLogViewConverter.convert(log, roomNo, roomAlias);
        resp.setRoom(view.getRoomNo());
        resp.setCmd(view.getCmd());
        resp.setCmdName(view.getCmdName());
        resp.setSendCmd(view.getSendCmd());
        resp.setPlatformSource(view.getPlatformSource());
        resp.setPlatformSourceName(view.getPlatformSourceName());
        resp.setPhysicalActionMode(view.getPhysicalActionMode());
        resp.setPhysicalActionCode(view.getPhysicalActionCode());
        resp.setPhysicalActionModeName(view.getPhysicalActionModeName());
        resp.setOperationMode(view.getOperationMode());
        resp.setOperationModeCode(view.getOperationModeCode());
        resp.setOperationModeName(view.getOperationModeName());
        resp.setDataSourceCode(view.getDataSourceCode());
        resp.setDataSourceName(view.getDataSourceName());
        resp.setExecuteResultCode(view.getExecuteResultCode());
        resp.setExecuteResultName(view.getExecuteResultName());
        resp.setResultStatus(view.getResultStatus());
        resp.setResultStatusName(view.getResultStatusName());
        resp.setResultTagType(view.getResultTagType());
        resp.setDataChannel(view.getDataChannel());
        resp.setDataChannelName(view.getDataChannelName());
        resp.setRawData(view.getRawData());
        resp.setLockEventTime(view.getLockEventTime());
        return resp;
    }

    private Map<Long, List<RoomDO>> loadRoomsByStore(List<LogDO> logs) {
        Map<Long, List<RoomDO>> result = new HashMap<>();
        if (logs == null) {
            return result;
        }
        for (LogDO log : logs) {
            if (log != null && log.getStoreId() != null && !result.containsKey(log.getStoreId())) {
                result.put(log.getStoreId(), roomMapper.selectListByStoreId(log.getStoreId()));
            }
        }
        return result;
    }

    private RoomDO resolveRoom(LogDO log, Map<Long, List<RoomDO>> roomsByStore) {
        if (log == null || log.getStoreId() == null || roomsByStore == null) {
            return null;
        }
        String logRoom = StrUtil.trimToNull(log.getRoom());
        for (RoomDO room : roomsByStore.getOrDefault(log.getStoreId(), Collections.emptyList())) {
            if (room == null) {
                continue;
            }
            if (log.getDeviceId() != null && Objects.equals(log.getDeviceId(), room.getId())) {
                return room;
            }
            if (logRoom != null && (StrUtil.equals(logRoom, StrUtil.trim(room.getNum()))
                    || StrUtil.equals(logRoom, StrUtil.trim(room.getNickNum()))
                    || StrUtil.equals(logRoom, StrUtil.trim(room.getName())))) {
                return room;
            }
        }
        return null;
    }

    @GetMapping("/bluetooth-test/page")
    @Operation(summary = "获得蓝牙测试日志分页")
    @PreAuthorize("@ss.hasPermission('lock:bluetooth-test-log:query')")
    public CommonResult<PageResult<LogRespVO>> getBluetoothTestLogPage(@Valid LogPageReqVO pageReqVO) {
        pageReqVO.setLogScene("BLUETOOTH_TEST"); // 固定查询蓝牙测试日志
        return success(queryLogPage(pageReqVO));
    }

}
