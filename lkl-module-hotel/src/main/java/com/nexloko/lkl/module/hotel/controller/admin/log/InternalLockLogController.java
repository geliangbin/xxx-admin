package com.nexloko.lkl.module.hotel.controller.admin.log;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommRcuOpenAckService;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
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
    private BeancommRcuOpenAckService beancommRcuOpenAckService;

    /**
     * 内部调用令牌。为空时兼容旧环境不校验；生产建议配置相同值到 profileapi 和 lkl-admin。
     */
    @Value("${lkl.internal.profileapi-token:}")
    private String profileApiToken;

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
                                                   @RequestHeader(value = "X-Internal-Token", required = false) String token) {
        if (!checkToken(token)) {
            log.warn("[createFromProfileApi][内部令牌校验失败 storeId={} room={} cmd={} messageId={} deviceMac={}]",
                    reqVO == null ? null : reqVO.getStoreId(),
                    reqVO == null ? null : reqVO.getRoom(),
                    reqVO == null ? null : reqVO.getCmd(),
                    reqVO == null ? null : reqVO.getMessageId(),
                    reqVO == null ? null : reqVO.getDeviceMac());
            return CommonResult.error(401, "内部接口令牌错误");
        }
        normalizeProfileLog(reqVO);
        Long id = logService.createLog(reqVO);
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

    private boolean checkToken(String token) {
        if (StrUtil.isBlank(profileApiToken)) {
            return true;
        }
        return StrUtil.equals(profileApiToken, token);
    }
}
