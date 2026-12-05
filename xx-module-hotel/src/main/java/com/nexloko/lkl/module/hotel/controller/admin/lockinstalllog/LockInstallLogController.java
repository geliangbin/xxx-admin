package com.nexloko.lkl.module.hotel.controller.admin.lockinstalllog;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.lockinstalllog.vo.LockInstallLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.lockinstalllog.vo.LockInstallLogRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.lockinstalllog.LockInstallLogDO;
import com.nexloko.lkl.module.hotel.dal.mongo.lockinstalllog.LockInstallLogMongoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Tag(name = "管理后台 - 门锁安装日志")
@RestController
@RequestMapping("/lock/lock-install-log")
@Validated
@Slf4j
public class LockInstallLogController {

    @Resource
    private LockInstallLogMongoRepository lockInstallLogMongoRepository;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @GetMapping("/page")
    @Operation(summary = "获得门锁安装日志分页")
    @PreAuthorize("@ss.hasPermission('lock:lock-install-log:query')")
    public CommonResult<PageResult<LockInstallLogRespVO>> getLockInstallLogPage(
            @Validated LockInstallLogPageReqVO pageReqVO) {
        
        PageResult<LockInstallLogDO> pageResult = lockInstallLogMongoRepository.selectPage(
                pageReqVO.getStoreId(),
                pageReqVO.getDeviceMac(),
                pageReqVO.getRoomNickNum(),
                pageReqVO.getPhone(),
                pageReqVO.getCreateTime()
        );

        List<LockInstallLogRespVO> respList = new ArrayList<>();
        for (LockInstallLogDO logDO : pageResult.getList()) {
            LockInstallLogRespVO respVO = new LockInstallLogRespVO();
            respVO.setId(logDO.getId());
            respVO.setStoreId(logDO.getStoreId());
            respVO.setStoreCode(logDO.getStoreCode());
            respVO.setStoreName(logDO.getStoreName());
            respVO.setRoomNickNum(logDO.getRoomNickNum());
            respVO.setDeviceMac(logDO.getDeviceMac());
            respVO.setTestItemsJson(logDO.getTestItemsJson());
            respVO.setPhone(logDO.getOperatorNickname());
            respVO.setOperatorPhone(logDO.getOperatorPhone());
            respVO.setCreateTime(logDO.getCreateTime() != null ? 
                    logDO.getCreateTime().format(DATE_TIME_FORMATTER) : null);
            respList.add(respVO);
        }

        return CommonResult.success(new PageResult<>(respList, pageResult.getTotal()));
    }
}