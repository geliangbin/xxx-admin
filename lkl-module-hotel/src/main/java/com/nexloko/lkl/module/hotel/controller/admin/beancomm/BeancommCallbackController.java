package com.nexloko.lkl.module.hotel.controller.admin.beancomm;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;
import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommNotifyService;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommCallbackResponseDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommDeviceNotifyDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 翼数开放平台通知回调接口。
 *
 * <p>注意：</p>
 * <ul>
 *     <li>对方推送的是 JSON 字符串，Controller 入口直接打印原始 body。</li>
 *     <li>不再通过 Filter 缓存 request body，Controller 读取一次 rawBody 后直接解析为 BeancommDeviceNotifyDTO。</li>
 *     <li>外部完整地址通常是：/admin-api/hotel/beancomm/callback/device-notify。</li>
 * </ul>
 */
@Tag(name = "管理后台 - 翼数开放平台通知回调")
@Slf4j
@RestController
@RequestMapping("/hotel/beancomm/callback")
public class BeancommCallbackController {

    private static final String HEADER_TIMESTAMP = "X-Beancomm-Timestamp";
    private static final String HEADER_APP_ID = "X-Beancomm-AppId";
    private static final String HEADER_SIGNATURE = "X-Beancomm-Signature";
    private static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String HEADER_X_REAL_IP = "X-Real-IP";

    @Resource
    private BeancommNotifyService beancommNotifyService;

//    /**
//     * RCU网关设备状态 / 透传回包通知。
//     *
//     * <p>给翼数配置的地址：</p>
//     * <pre>
//     * POST https://你的域名/admin-api/hotel/beancomm/callback/device-notify
//     * Content-Type: application/json
//     * </pre>
//     */
//    @PostMapping("/device-notify")
//    @PermitAll
//    @Operation(summary = "RCU网关设备状态/透传回包通知", description = "由RCU网关主动推送；入口直接接收 rawBody，打印日志后解析为 BeancommDeviceNotifyDTO。")
//    public BeancommCallbackResponseDTO deviceNotify(@RequestBody(required = false) String rawBody,
//                                                    HttpServletRequest request) {
//        String timestamp = request.getHeader(HEADER_TIMESTAMP);
//        String appId = request.getHeader(HEADER_APP_ID);
//        String signature = request.getHeader(HEADER_SIGNATURE);
//
//        log.info("[BeancommCallbackController][deviceNotify][入口收到翼数通知][uri={}, method={}, remoteIp={}, contentType={}, timestamp={}, appId={}, signaturePresent={}, rawBody={}]",
//                request.getRequestURI(),
//                request.getMethod(),
//                getClientIp(request),
//                request.getContentType(),
//                timestamp,
//                appId,
//                StrUtil.isNotBlank(signature),
//                rawBody);
//
//        BeancommDeviceNotifyDTO notifyDTO;
//        try {
//            notifyDTO = parseDeviceNotify(rawBody);
//        } catch (Exception ex) {
//            return BeancommCallbackResponseDTO.fail(ex.getMessage());
//        }
//
//        log.info("[BeancommCallbackController][deviceNotify][入口解析完成][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, nickName={}, type={}, mac={}, subIndex={}, change={}]",
//                notifyDTO == null ? null : notifyDTO.getHotelId(),
//                notifyDTO == null ? null : notifyDTO.getRoomUuid(),
//                notifyDTO == null ? null : notifyDTO.getRoomNo(),
//                notifyDTO == null ? null : notifyDTO.getDeviceName(),
//                notifyDTO == null ? null : notifyDTO.getNickName(),
//                notifyDTO == null ? null : notifyDTO.getType(),
//                notifyDTO == null ? null : notifyDTO.getMac(),
//                notifyDTO == null ? null : notifyDTO.getSubIndex(),
//                notifyDTO == null ? null : JsonUtils.toJsonString(notifyDTO.getChange()));
//
//        BeancommCallbackResponseDTO response = beancommNotifyService.handleDeviceNotify(notifyDTO, rawBody, request);
//        return response == null ? BeancommCallbackResponseDTO.success() : response;
//    }


    /**
     * RCU网关设备状态 / 透传回包通知。
     *
     * <p>给翼数配置的地址：</p>
     * <pre>
     * POST https://你的域名/admin-api/hotel/beancomm/callback/device-notify
     * Content-Type: application/json
     * </pre>
     */
    @PostMapping("/device-notify")
    @PermitAll
    @Operation(summary = "RCU网关设备状态/透传回包通知", description = "由RCU网关主动推送；入口先记录 rawBody，再解析为 BeancommDeviceNotifyDTO 并写入门锁日志。")
    public BeancommCallbackResponseDTO deviceNotify(@RequestBody(required = false) String rawBody,
                                                    HttpServletRequest request) {
        String timestamp = request.getHeader(HEADER_TIMESTAMP);
        String appId = request.getHeader(HEADER_APP_ID);
        String signature = request.getHeader(HEADER_SIGNATURE);

        log.info("[BeancommCallbackController][deviceNotify][入口收到翼数通知][uri={}, method={}, remoteIp={}, contentType={}, timestamp={}, appId={}, signaturePresent={}, rawBody={}]",
                request.getRequestURI(),
                request.getMethod(),
                getClientIp(request),
                request.getContentType(),
                timestamp,
                appId,
                StrUtil.isNotBlank(signature),
                rawBody);

        BeancommDeviceNotifyDTO notifyDTO;
        try {
            notifyDTO = parseDeviceNotify(rawBody);
        } catch (Exception ex) {
            return BeancommCallbackResponseDTO.fail(ex.getMessage());
        }

        log.info("[BeancommCallbackController][deviceNotify][入口解析完成][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, nickName={}, type={}, mac={}, subIndex={}, change={}]",
                notifyDTO == null ? null : notifyDTO.getHotelId(),
                notifyDTO == null ? null : notifyDTO.getRoomUuid(),
                notifyDTO == null ? null : notifyDTO.getRoomNo(),
                notifyDTO == null ? null : notifyDTO.getDeviceName(),
                notifyDTO == null ? null : notifyDTO.getNickName(),
                notifyDTO == null ? null : notifyDTO.getType(),
                notifyDTO == null ? null : notifyDTO.getMac(),
                notifyDTO == null ? null : notifyDTO.getSubIndex(),
                notifyDTO == null ? null : JsonUtils.toJsonString(notifyDTO.getChange()));

        BeancommCallbackResponseDTO response = beancommNotifyService.handleDeviceNotify(notifyDTO, rawBody, request);
        return response == null ? BeancommCallbackResponseDTO.success() : response;
    }

    /**
     * 直接解析翼数推送 body。
     *
     * <p>这里不再依赖 BeancommCallbackRawBodyFilter 缓存 request body。</p>
     */
    private BeancommDeviceNotifyDTO parseDeviceNotify(String rawBody) {
        if (StrUtil.isBlank(rawBody)) {
            log.warn("[BeancommCallbackController][parseDeviceNotify][rawBody为空]");
            return null;
        }
        try {
            return JsonUtils.parseObject(rawBody, BeancommDeviceNotifyDTO.class);
        } catch (Exception ex) {
            log.error("[BeancommCallbackController][parseDeviceNotify][JSON解析失败][rawBody={}, error={}]", rawBody, ex.getMessage(), ex);
            throw exceptionWithCause(HOTEL_BEANCOMM_CALLBACK_034, ex);
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String xForwardedFor = request.getHeader(HEADER_X_FORWARDED_FOR);
        if (StrUtil.isNotBlank(xForwardedFor)) {
            return xForwardedFor.split(",")[0].trim();
        }
        String xRealIp = request.getHeader(HEADER_X_REAL_IP);
        if (StrUtil.isNotBlank(xRealIp)) {
            return xRealIp;
        }
        return request.getRemoteAddr();
    }

    /**
     * 回调接口连通性测试。
     *
     * <p>部署后可以先访问：</p>
     * <pre>
     * GET /admin-api/hotel/beancomm/callback/ping
     * </pre>
     */
    @GetMapping("/ping")
    @PermitAll
    @Operation(summary = "翼数 callback 连通性测试")
    public BeancommCallbackResponseDTO ping() {
        log.info("[BeancommCallbackController][ping][callback接口可访问]");
        return BeancommCallbackResponseDTO.success();
    }
}
