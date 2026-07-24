package com.nexloko.lkl.module.hotel.controller.app.lock;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmd2ReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockReplyReqVO;
import com.nexloko.lkl.module.hotel.service.app.lock.AppLockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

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

    @PostMapping("/cmd")
    @Operation(summary = "获取门锁指令", description = "根据指令码生成对应的门锁指令，支持A0对时、A2激活、A4开锁，可选返回密码和二维码")
    public CommonResult<LockCmdRespVO> getLockCommand(@Validated @RequestBody LockCmdReqVO reqVO) {
        log.info("【获取门锁指令】请求参数: reqVO={}", reqVO);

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

        try {
            LockCmdRespVO respVO = appLockService.getLockCommandWithPasswordAndQrcode(
                    reqVO.getCode(),
                    reqVO.getMacValue(),
                    reqVO.getStoreId(),
                    reqVO.getStoreCode(),
                    reqVO.getPhone(),
                    reqVO.getContent(),
                    reqVO.getFunctionMode(),
                    reqVO.getNeedPassword(),
                    reqVO.getNeedQrcode(),
                    reqVO.getBuilding(),
                    reqVO.getFloor(),
                    reqVO.getBaseId(),
                    reqVO.getValidSeconds()
            );
            return success(respVO);
        } catch (IllegalArgumentException e) {
            log.warn("【获取门锁指令】参数错误: {}", e.getMessage());
            throw exception(LOCK_PARAM_ERROR, e.getMessage());
        } catch (Exception e) {
            log.error("【获取门锁指令】生成指令异常: reqVO={}", reqVO, e);
            throw exception(LOCK_MAKE_CMD_ERROR, e.getMessage());
        }
    }

    @PostMapping("/cmd2")
    @Operation(summary = "获取门锁写卡器指令", description = "生成用于写卡器的门锁指令第二部分(cmd2)，只支持A4指令")
    public CommonResult<String> getLockCommandForWriteCard(@Validated @RequestBody LockCmd2ReqVO reqVO) {
        log.info("【获取门锁写卡器指令】请求参数: reqVO={}", reqVO);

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

        try {
            String command = appLockService.getLockCommandForWriteCard(
                    reqVO.getCode(),
                    reqVO.getMacValue(),
                    reqVO.getStoreId(),
                    reqVO.getStoreCode(),
                    reqVO.getPhone(),
                    reqVO.getBuilding(),
                    reqVO.getFloor(),
                    reqVO.getBaseId(),
                    reqVO.getValidSeconds()
            );
            return success(command);
        } catch (IllegalArgumentException e) {
            log.warn("【获取门锁写卡器指令】参数错误: {}", e.getMessage());
            throw exception(LOCK_PARAM_ERROR, e.getMessage());
        } catch (Exception e) {
            log.error("【获取门锁写卡器指令】生成指令异常: reqVO={}", reqVO, e);
            throw exception(LOCK_MAKE_CMD_ERROR, e.getMessage());
        }
    }

    @PostMapping("/reply")
    @Operation(summary = "上报门锁回包数据", description = "小程序蓝牙收到门锁回包后上报到服务器")
    public CommonResult<Boolean> reportLockReply(@Validated @RequestBody LockReplyReqVO reqVO) {
        log.info("【上报门锁回包】请求参数: reqVO={}", reqVO);

        if (reqVO.getStoreId() == null || reqVO.getStoreId() <= 0) {
            throw exception(LOCK_STORE_ID_EMPTY);
        }
        if (StrUtil.isBlank(reqVO.getDeviceMac())) {
            throw exception(LOCK_MAC_EMPTY);
        }
        if (StrUtil.isBlank(reqVO.getContent())) {
            throw exception(LOCK_REPLY_EMPTY);
        }

        appLockService.reportLockReply(
                reqVO.getStoreId(),
                reqVO.getStoreCode(),
                reqVO.getDeviceMac(),
                reqVO.getPhone(),
                reqVO.getContent()
        );
        return success(true);
    }


}