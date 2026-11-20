package com.nexloko.lkl.module.hotel.controller.app.lock;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.*;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.service.app.lock.AppLockService;
import com.nexloko.lkl.module.hotel.service.bluetoothtestlog.BluetoothTestLogService;
import com.nexloko.lkl.module.hotel.service.lockinstalllog.LockInstallLogService;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.format.DateTimeFormatter;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

@Tag(name = "企业端-门锁")
@RestController
@RequestMapping("/api/lock")
@Validated
@Slf4j
public class AppLockController {

    @Resource
    private AppLockService appLockService;
    @Resource
    private AdminUserApi adminUserApi;
    @Resource
    private LogMongoRepository logMongoRepository;
    @Resource
    private BluetoothTestLogService bluetoothTestLogService;
    @Resource
    private LockInstallLogService lockInstallLogService;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @PostMapping("/cmd")
    @Operation(summary = "门锁指令", description = "指令码生成对应的门锁指令，支持A0对时、A2激活、A4开锁，可选返回密码和二维码")
    public CommonResult<LockCmdRespVO> getLockCommand(@Validated @RequestBody LockCmdReqVO reqVO) {
        log.info("【门锁指令】请求参数: reqVO={}", reqVO);

        if (StrUtil.isBlank(reqVO.getCode())) {
            throw exception(LOCK_CMD_EMPTY);
        }
        if (StrUtil.isBlank(reqVO.getMacValue())) {
            throw exception(LOCK_MAC_EMPTY);
        }
        if (reqVO.getStoreId() == null || reqVO.getStoreId() <= 0) {
            throw exception(LOCK_STORE_ID_EMPTY);
        }
        if (StrUtil.isBlank(reqVO.getStoreCode())) {
            throw exception(LOCK_STORE_CODE_EMPTY);
        }

        // 从 token 获取当前登录用户手机号，不依赖前端上传
        String phone = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                phone = user.getMobile();
                log.info("【门锁指令】从token获取用户手机号: userId={}, phone={}", userId, phone);
            }
        }

        try {
            LockCmdRespVO respVO = appLockService.getLockCommand(
                    reqVO.getCode(),
                    reqVO.getMacValue(),
                    reqVO.getStoreId(),
                    reqVO.getStoreCode(),
                    phone,
                    reqVO.getContent(),
                    reqVO.getFunctionMode(),
                    reqVO.getBuilding(),
                    reqVO.getFloor(),
                    reqVO.getBaseId(),
                    reqVO.getValidSeconds(),
                    Boolean.TRUE.equals(reqVO.getUnifiedLog())
            );
            return success(respVO);
        } catch (ServiceException e) {
            throw e;
        } catch (IllegalArgumentException e) {
            log.warn("【获取门锁指令】参数错误: {}", e.getMessage());
            throw exception(LOCK_PARAM_ERROR, e.getMessage());
        } catch (Exception e) {
            log.error("【获取门锁指令】生成指令异常: reqVO={}", reqVO, e);
            throw exception(LOCK_MAKE_CMD_ERROR, e.getMessage());
        }
    }


    @PostMapping("/reply")
    @Operation(summary = "上报门锁回包数据", description = "小程序蓝牙收到门锁回包后上报到服务器")
    public CommonResult<LockReplyRespVO> reportLockReply(@Validated @RequestBody LockReplyReqVO reqVO) {
        log.info("【上报门锁回包】请求参数: reqVO={}", reqVO);

        if (reqVO.getRoomId() == null || reqVO.getRoomId() <= 0) {
            throw exception(LOCK_ROOM_ID_EMPTY);
        }
        // B1/B2/B3 回包自身不携带真实门锁 MAC；只要 roomId 有效，后端会按房间当前绑定主门锁兜底。
        // 因此这里不再强制 deviceMac 必填，避免前端缓存异常时把伪 MAC 当成真实 MAC。
        if (StrUtil.isBlank(reqVO.getContent())) {
            throw exception(LOCK_REPLY_EMPTY);
        }

        // 从 token 获取当前登录用户手机号，不依赖前端上传
        String phone = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                phone = user.getMobile();
                log.info("【上报门锁回包】从token获取用户手机号: userId={}, phone={}", userId, phone);
            }
        }

        LockReplyRespVO respVO = appLockService.reportLockReply(
                reqVO.getRoomId(),
                reqVO.getStoreId(),
                reqVO.getStoreCode(),
                reqVO.getDeviceMac(),
                phone,
                reqVO.getContent(),
                Boolean.TRUE.equals(reqVO.getUnifiedLog())
        );
        return success(respVO);
    }


    @PostMapping("/broadcast")
    @Operation(summary = "上报门锁广播电量", description = "B端小程序扫描到门锁广播后，立即上报电量，后台写入房间/设备电量")
    public CommonResult<LockReplyRespVO> reportLockBroadcast(@Validated @RequestBody LockBroadcastReqVO reqVO) {
        log.info("【上报门锁广播】请求参数: reqVO={}", reqVO);
        if (StrUtil.isBlank(reqVO.getDeviceMac())) {
            throw exception(LOCK_MAC_EMPTY);
        }

        String phone = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                phone = user.getMobile();
            }
        }
        return success(appLockService.reportLockBroadcast(reqVO, phone));
    }


    @PostMapping("/bleData")
    @Operation(summary = "获取门锁指令参数", description = "B端小程序获取门锁指令参数，用于全量下发")
    public CommonResult<LockBleRespVO> getBleData(@Validated @RequestBody LockBleReqVO reqVO) {
        log.info("【获取门锁指令参数】请求参数: reqVO={}", reqVO);
        return success(appLockService.getBleData(reqVO));
    }


    @PostMapping("/bluetoothTest")
    @Operation(summary = "上报蓝牙测试结果", description = "小程序蓝牙测试完成后，批量上报测试结果到MongoDB")
    public CommonResult<Boolean> reportBluetoothTest(@Validated @RequestBody BluetoothTestLogReqVO reqVO) {
        log.info("【上报蓝牙测试结果】请求参数: reqVO={}", reqVO);

        if (StrUtil.isBlank(reqVO.getStoreCode())) {
            throw exception(LOCK_STORE_CODE_EMPTY);
        }
        if (reqVO.getStoreId() == null || reqVO.getStoreId() <= 0) {
            throw exception(LOCK_STORE_ID_EMPTY);
        }
        if (StrUtil.isBlank(reqVO.getDeviceMac())) {
            throw exception(LOCK_MAC_EMPTY);
        }
        if (reqVO.getTestItems() == null || reqVO.getTestItems().isEmpty()) {
            log.warn("【上报蓝牙测试结果】测试项列表为空");
            throw exception(LOCK_PARAM_ERROR, "测试项列表不能为空");
        }

        try {
            bluetoothTestLogService.reportBluetoothTest(reqVO);
            return success(true);
        } catch (Exception e) {
            log.error("【上报蓝牙测试结果】写入日志异常: reqVO={}", reqVO, e);
            throw exception(LOCK_PARAM_ERROR, "写入测试日志失败: " + e.getMessage());
        }
    }

    @PostMapping("/lockInstallLog")
    @Operation(summary = "上报门锁安装日志", description = "小程序门锁安装调试完成后，批量上报测试结果到MongoDB")
    public CommonResult<Boolean> reportLockInstallLog(@Validated @RequestBody LockInstallLogReqVO reqVO) {
        log.info("【上报门锁安装日志】请求参数: reqVO={}", reqVO);

        if (StrUtil.isBlank(reqVO.getStoreCode())) {
            throw exception(LOCK_STORE_CODE_EMPTY);
        }
        if (reqVO.getStoreId() == null || reqVO.getStoreId() <= 0) {
            throw exception(LOCK_STORE_ID_EMPTY);
        }
        if (StrUtil.isBlank(reqVO.getDeviceMac())) {
            throw exception(LOCK_MAC_EMPTY);
        }
        if (reqVO.getTestItems() == null || reqVO.getTestItems().isEmpty()) {
            log.warn("【上报门锁安装日志】测试项列表为空");
            throw exception(LOCK_PARAM_ERROR, "测试项列表不能为空");
        }

        try {
            lockInstallLogService.reportLockInstallLog(reqVO);
            return success(true);
        } catch (Exception e) {
            log.error("【上报门锁安装日志】写入日志异常: reqVO={}", reqVO, e);
            throw exception(LOCK_PARAM_ERROR, "写入安装日志失败: " + e.getMessage());
        }
    }

    @GetMapping("/lockInstallSummary")
    @Operation(summary = "获取门锁安装调试汇总", description = "按安装绑定/物理安装检验/门锁蓝牙测试/综合信息验证四个维度统计已完成与未完成数量，并返回当前页房间的逐房间完成状态")
    public CommonResult<LockInstallSummaryRespVO> getLockInstallSummary(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "pageNo", defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "5") Integer pageSize) {
        return success(lockInstallLogService.getInstallSummary(storeId, keyword, pageNo, pageSize));
    }

    @GetMapping("/lockInstallLatest")
    @Operation(summary = "获取最近一次门锁安装调试记录", description = "按门店+房间+门锁MAC查询最近一次提交的安装调试结果，用于小程序进入页面时回显，允许修改后再次提交")
    public CommonResult<LockInstallLatestRespVO> getLatestLockInstallLog(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "roomNickNum", required = false) String roomNickNum,
            @RequestParam(value = "deviceMac", required = false) String deviceMac) {
        if (storeId == null || storeId <= 0) {
            throw exception(LOCK_STORE_ID_EMPTY);
        }
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(LOCK_MAC_EMPTY);
        }
        return success(lockInstallLogService.getLatestInstallLog(storeId, roomNickNum, deviceMac));
    }
}