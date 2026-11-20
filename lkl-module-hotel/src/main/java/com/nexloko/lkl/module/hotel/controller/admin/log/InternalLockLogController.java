package com.nexloko.lkl.module.hotel.controller.admin.log;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.internal.LocalProfileApiBridgeAccess;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommRcuOpenAckService;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * profileapi -> lkl-admin 门锁日志内部桥接接口。
 *
 * <p>
 * 目的：让真实门锁日志统一从 lkl-admin 的 LogService.createLog() 入库，
 * 从而复用 lkl-admin 内部的飞房/异常判断链路：
 * LogServiceImpl.createLog -> triggerFlyRoomAlert -> AlertEventService.detectByLockLog -> 微信服务号推送。
 * </p>
 */
@Tag(name = "管理后台 - 内部门锁日志桥接")
@RestController
@PermitAll
@TenantIgnore
@Validated
@Slf4j
public class InternalLockLogController {

    @Resource
    private LogService logService;

    @Resource
    private UnifiedLockLogService unifiedLockLogService;

    @Resource
    private BeancommRcuOpenAckService beancommRcuOpenAckService;

    /** dev/test/prod 仅允许同机访问内部日志接口，免 Token。 */
    @Value("${lkl.internal.loopback-port:48080}")
    private int loopbackPort;

    /**
     * profileapi 提交门锁日志。
     *
     * <p>兼容两个路径：</p>
     * <ul>
     *   <li>POST /admin-api/hotel/log/create：按用户当前描述保留的路径</li>
     *   <li>POST /admin-api/internal/lock-log/create：推荐内部语义路径</li>
     * </ul>
     */
    @PostMapping({"/hotel/log/create", "/internal/lock-log/create"})
    @Operation(summary = "内部接口：profileapi提交门锁日志并触发飞房预警")
    public CommonResult<Long> createFromProfileApi(@Valid @RequestBody LogSaveReqVO reqVO,
                                                   HttpServletRequest request) {
        if (!LocalProfileApiBridgeAccess.isLocal(request, loopbackPort)) {
            log.warn("[createFromProfileApi][非本机请求已拒绝 port={} remoteAddr={}]",
                    request.getLocalPort(), request.getRemoteAddr());
            return CommonResult.error(403, "内部桥接仅允许本机访问");
        }
        normalizeProfileLog(reqVO);
        Long id = logService.createLog(reqVO);
        if (id != null && StrUtil.equalsIgnoreCase(reqVO.getCmd(), "broadcast")
                && !StrUtil.equalsIgnoreCase(reqVO.getLogScene(), LockLogPlatformConstants.LOG_SCENE_FACTORY_TEST)) {
            try {
                unifiedLockLogService.projectLegacyProfileBroadcast(logService.getLog(id));
            } catch (RuntimeException ex) {
                // 日志已入库，避免要求旧客户端重发并产生重复 Mongo 记录。
                log.warn("旧版 C 端门锁广播快照更新失败 logId={}, storeId={}, mac={}",
                        id, reqVO.getStoreId(), reqVO.getDeviceMac(), ex);
            }
        }
        log.info("[createFromProfileApi][门锁日志已由lkl-admin统一入库并触发预警 logId={} storeId={} room={} cmd={} messageId={} deviceMac={}]",
                id,
                reqVO == null ? null : reqVO.getStoreId(),
                reqVO == null ? null : reqVO.getRoom(),
                reqVO == null ? null : reqVO.getCmd(),
                reqVO == null ? null : reqVO.getMessageId(),
                reqVO == null ? null : reqVO.getDeviceMac());
        return success(id);
    }

    /**
     * profileapi 过来的日志默认是 C 端链路；但是 RCU A4 开锁后，真实门锁可能由 profileapi 转交 B1 物理记录。
     * 这类 B1 要先尝试按 A4 指令序号匹配最近的 RCU 下发，匹配成功后改成“RCU上报”，避免页面误显示为“C端蓝牙上传”。
     */
    private void normalizeProfileLog(LogSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        BeancommRcuOpenAckService.AckResult rcuAck = beancommRcuOpenAckService.enrichProfilePhysicalLog(reqVO);
        if (rcuAck != null) {
            return;
        }
        if (StrUtil.isBlank(reqVO.getLogScene())) {
            reqVO.setLogScene(LockLogPlatformConstants.LOG_SCENE_C_CLIENT);
        }
        if (StrUtil.isBlank(reqVO.getPlatformSource())) {
            reqVO.setPlatformSource(LockLogPlatformConstants.normalizePlatformSource(
                    null, reqVO.getLogScene(), reqVO.getCmd(), reqVO.getSource(), reqVO.getDescription()));
        }
    }

}
