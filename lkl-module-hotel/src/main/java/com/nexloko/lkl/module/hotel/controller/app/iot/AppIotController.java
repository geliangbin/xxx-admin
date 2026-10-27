package com.nexloko.lkl.module.hotel.controller.app.iot;

import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.SelfRemoteUnlockReqVO;
import com.nexloko.lkl.module.hotel.service.evaluate.EvaluateService;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockAvailability;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockSubmitResp;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockView;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockService;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Tag(name = "B端小程序 - 网关控制")
@RestController
@RequestMapping("/hotel/iot")
@Validated
@Slf4j
public class AppIotController {

    @Resource
    private SelfRemoteLockService selfRemoteLockService;

    /** 房态页批量查询自有/翼数可用设备入口；只返回拥有门店权限的房间。 */
    @GetMapping("/remote-lock/room-availability")
    @Operation(summary = "房态查询：远程控制入口可用性")
    public CommonResult<Map<Long, SelfRemoteLockAvailability>> roomRemoteLockAvailability(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam(value = "roomIds", required = false) List<Long> roomIds) {
        return remoteUnlockApi("room-availability", REMOTE_UNLOCK_QUERY_FAILED,
                () -> success(selfRemoteLockService.listRoomAvailability(storeId, roomIds)));
    }

    /** 当前房间仅查询自有网关与已确认且在线的BLE门锁。 */
    @GetMapping("/remote-lock/room-devices")
    @Operation(summary = "房态查询：自有Wi-Fi网关与门锁")
    public CommonResult<List<SelfRemoteLockView>> roomRemoteLockDevices(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam(value = "roomId", required = false) Long roomId) {
        return remoteUnlockApi("room-devices", REMOTE_UNLOCK_QUERY_FAILED,
                () -> success(selfRemoteLockService.listRoomDevices(storeId, roomId)));
    }

    /** 正式普通开门：仅后台合法操作者可调用，Service重查实时拓扑和网关连接。 */
    @PostMapping("/remote-lock/open")
    @Operation(summary = "正式业务：F3/01自有门锁普通开门")
    public CommonResult<SelfRemoteLockSubmitResp> remoteLockOpen(
            @Valid @RequestBody SelfRemoteUnlockReqVO req) {
        return remoteUnlockApi("open", REMOTE_UNLOCK_INTERNAL_ERROR,
                () -> success(
                        selfRemoteLockService.unlock(req.getStoreId(), req.getRoomId(), req.getLockDeviceId(), false)));
    }

    /** 应急权限需单独授权，不得复用普通设备修改权限。 */
    @PostMapping("/remote-lock/emergency-open")
    @Operation(summary = "正式业务：F3/01自有门锁应急开门（特殊权限）")
    public CommonResult<SelfRemoteLockSubmitResp> remoteLockEmergencyOpen(
            @Valid @RequestBody SelfRemoteUnlockReqVO req) {
        return remoteUnlockApi("emergency-open", REMOTE_UNLOCK_INTERNAL_ERROR,
                () -> success(
                        selfRemoteLockService.unlock(req.getStoreId(), req.getRoomId(), req.getLockDeviceId(), true)));
    }

    /** B0可靠性优先：按业务命令 + 门锁MAC + BLE序号 + 时间窗查询，不用B1伪造成功。 */
    @GetMapping("/remote-lock/status")
    @Operation(summary = "正式业务：查询远程开锁本轮门锁B0执行反馈")
    public CommonResult<SelfRemoteLockStatus> remoteLockStatus(
            @RequestParam(value = "commandNo", required = false) String commandNo) {
        return remoteUnlockApi("status", REMOTE_UNLOCK_QUERY_FAILED,
                () -> success(selfRemoteLockService.status(commandNo)));
    }

    /**
     * 远程开锁API局部兜底：业务异常照原code返回；不可预期异常只记录到后端日志。
     * 不影响其它MQTT调试/绑定/OTA接口的异常处理，也不更改统一 CommonResult 契约。
     */
    private <T> T remoteUnlockApi(String action, ErrorCode fallback, Supplier<T> operation) {
        try {
            return operation.get();
        } catch (ServiceException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("[remoteUnlockApi][unexpected exception][action={}]", action, ex);
            throw exception(fallback);
        }
    }

}
