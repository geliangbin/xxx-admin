package com.nexloko.lkl.module.hotel.controller.admin.bluetoothtestlog;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.bluetoothtestlog.vo.BluetoothTestLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bluetoothtestlog.vo.BluetoothTestLogRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bluetoothtestlog.BluetoothTestLogDO;
import com.nexloko.lkl.module.hotel.dal.mongo.bluetoothtestlog.BluetoothTestLogMongoRepository;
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

@Tag(name = "管理后台 - 蓝牙测试日志")
@RestController
@RequestMapping("/lock/bluetooth-test-log")
@Validated
@Slf4j
public class BluetoothTestLogController {

    @Resource
    private BluetoothTestLogMongoRepository bluetoothTestLogMongoRepository;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @GetMapping("/page")
    @Operation(summary = "获得蓝牙测试日志分页")
    @PreAuthorize("@ss.hasPermission('lock:bluetooth-test-log:query')")
    public CommonResult<PageResult<BluetoothTestLogRespVO>> getBluetoothTestLogPage(
            @Validated BluetoothTestLogPageReqVO pageReqVO) {
        
        LocalDateTime[] createTime = null;
        if (pageReqVO.getCreateTime() != null && pageReqVO.getCreateTime().length == 2) {
            createTime = pageReqVO.getCreateTime();
        }

        PageResult<BluetoothTestLogDO> pageResult = bluetoothTestLogMongoRepository.selectPage(
                pageReqVO.getStoreId(),
                pageReqVO.getDeviceMac(),
                pageReqVO.getContentStr(),
                pageReqVO.getExecuteResult(),
                pageReqVO.getPhone(),
                createTime
        );

        List<BluetoothTestLogRespVO> respList = new ArrayList<>();
        for (BluetoothTestLogDO logDO : pageResult.getList()) {
            BluetoothTestLogRespVO respVO = new BluetoothTestLogRespVO();
            respVO.setId(logDO.getId());
            respVO.setStoreId(logDO.getStoreId());
            respVO.setStoreCode(logDO.getStoreCode());
            respVO.setStoreName(logDO.getStoreName());
            respVO.setDeviceMac(logDO.getDeviceMac());
            respVO.setContentStr(logDO.getTestItem());
            respVO.setExecuteResult(logDO.getTestResult());
            respVO.setPhone(logDO.getOperatorNickname());
            respVO.setOperatorPhone(logDO.getOperatorPhone());
            respVO.setSendTime(logDO.getTestTime() != null ? 
                    logDO.getTestTime().format(DATE_TIME_FORMATTER) : null);
            respVO.setCreateTime(logDO.getCreateTime() != null ? 
                    logDO.getCreateTime().format(DATE_TIME_FORMATTER) : null);
            respList.add(respVO);
        }

        return CommonResult.success(new PageResult<>(respList, pageResult.getTotal()));
    }
}