package com.nexloko.lkl.module.hotel.controller.admin.open;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.service.alert.FlyRoomProperties.Environment;
import com.nexloko.lkl.module.hotel.service.alert.WxMpCallbackRelay;
import com.nexloko.lkl.module.hotel.service.alert.WxMpCallbackRelay.RelayEvent;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;

@Tag(name = "微信服务号 - 消息推送回调")
@RestController
@RequestMapping("/mp/open/portal")
@PermitAll
@TenantIgnore
@Validated
@Slf4j
public class WxMpPortalController {

    @Resource
    private WxMpService wxMpService;
    @Resource
    private WxOfficialAccountService wxOfficialAccountService;
    @Resource
    private WxMpCallbackRelay wxMpCallbackRelay;

    /** 微信验签结果必须是原始 echostr，不允许包装为 CommonResult。 */
    private static final String PLAIN = "text/plain;charset=utf-8";
    /** 仅用于确认线上真实部署版本；不包含任何微信密钥信息。 */
    private static final String CALLBACK_REVISION = "20261127-callback-v3";
    private static final String REVISION_HEADER = "X-Nexloko-Wx-Callback-Revision";

    private ResponseEntity.BodyBuilder plainResponse(HttpStatus status) {
        return ResponseEntity.status(status)
                .header(REVISION_HEADER, CALLBACK_REVISION)
                .header("Cache-Control", "no-store");
    }

    /**
     * 启动日志用于确认运行的 Profile、公众号配置加载状态和代码版本。
     * 严禁输出 AppSecret、Token、AESKey 等敏感值。
     */
    @javax.annotation.PostConstruct
    public void logCallbackStartup() {
        me.chanjar.weixin.mp.config.WxMpConfigStorage config = wxMpService.getWxMpConfigStorage();
        if (config == null) {
            log.error("[wx-mp-callback][STARTUP] revision={} configStorage=MISSING", CALLBACK_REVISION);
            return;
        }
        log.info("[wx-mp-callback][STARTUP] revision={} profile={} appIdConfigured={} tokenConfigured={} aesKeyLengthValid={}",
                CALLBACK_REVISION, activeProfile, StrUtil.isNotBlank(config.getAppId()),
                StrUtil.isNotBlank(config.getToken()),
                config.getAesKey() != null && config.getAesKey().length() == 43);
        log.info("[wx-mp-callback][STARTUP] environment={} primary={} routeConfigured={}",
                wxMpCallbackRelay.getEnvironment(), wxMpCallbackRelay.isPrimary(), wxMpCallbackRelay.isReady());
    }

    @org.springframework.beans.factory.annotation.Value("${spring.profiles.active:unknown}")
    private String activeProfile;


    /**
     * 微信公众平台「配置消息推送」首次保存时，会通过 GET 请求校验 URL。
     * 外部访问地址：/admin-api/mp/open/portal
     */
    @GetMapping(produces = PLAIN)
    public ResponseEntity<String> authGet(@RequestParam(value = "signature", required = false) String signature,
                                          @RequestParam(value = "timestamp", required = false) String timestamp,
                                          @RequestParam(value = "nonce", required = false) String nonce,
                                          @RequestParam(value = "echostr", required = false) String echostr) {
        if (!wxMpCallbackRelay.isPrimary()) {
            return plainResponse(HttpStatus.FORBIDDEN).body("use primary callback endpoint");
        }
        long startedAt = System.nanoTime();
        // 缺少参数时，Spring MVC 原先直接抛出 MissingServletRequestParameterException，
        // 返回通用 JSON 异常体，且不会进入 Controller 日志。改为纯文本错误并记录参数到达情况。
        // 请勿打印 signature / echostr 原文，更不可打印 Token、AESKey。
        if (StrUtil.isBlank(signature) || StrUtil.isBlank(timestamp)
                || StrUtil.isBlank(nonce) || StrUtil.isBlank(echostr)) {
            log.warn("[wx-mp-callback][GET][缺少参数 signature={} timestamp={} nonce={} echostr={}]",
                    StrUtil.isNotBlank(signature), StrUtil.isNotBlank(timestamp),
                    StrUtil.isNotBlank(nonce), StrUtil.isNotBlank(echostr));
            return plainResponse(HttpStatus.BAD_REQUEST).body("missing required parameters");
        }
        boolean valid;
        try {
            valid = wxMpService.checkSignature(timestamp, nonce, signature);
        } catch (RuntimeException ex) {
            log.error("[wx-mp-callback][GET][配置/验签服务异常]", ex);
            return plainResponse(HttpStatus.INTERNAL_SERVER_ERROR).body("signature service error");
        }
        if (!valid) {
            log.warn("[wx-mp-callback][GET][验签失败 timestamp={} costMs={}]",
                    timestamp, elapsedMs(startedAt));
            return plainResponse(HttpStatus.FORBIDDEN).body("invalid signature");
        }
        log.info("[wx-mp-callback][GET][验签通过 timestamp={} costMs={}]", timestamp, elapsedMs(startedAt));
        // 必须返回精确原始 echostr。禁止 JSON CommonResult 包装、添加引号/换行。
        return plainResponse(HttpStatus.OK).body(echostr);
    }

    /**
     * 微信事件必须在业务持久化成功后 ACK；异常不可再吞掉并返回 success，
     * 否则微信不会重试，绑定将永久丢失。
     */
    @PostMapping(produces = PLAIN)
    public ResponseEntity<String> post(@RequestBody String requestBody,
                                       @RequestParam("signature") String signature,
                                       @RequestParam("timestamp") String timestamp,
                                       @RequestParam("nonce") String nonce,
                                       @RequestParam(value = "encrypt_type", required = false) String encryptType,
                                       @RequestParam(value = "msg_signature", required = false) String msgSignature) {
        if (!wxMpCallbackRelay.isPrimary()) {
            return plainResponse(HttpStatus.FORBIDDEN).body("use primary callback endpoint");
        }
        long startedAt = System.nanoTime();
        if (StrUtil.isBlank(requestBody)) {
            log.warn("[wx-mp-callback][POST][空消息体]");
            return plainResponse(HttpStatus.BAD_REQUEST).body("empty body");
        }
        if (!wxMpService.checkSignature(timestamp, nonce, signature)) {
            log.warn("[wx-mp-callback][POST][签名不合法 timestamp={}]", timestamp);
            return plainResponse(HttpStatus.FORBIDDEN).body("invalid signature");
        }
        // 不能把加密消息当普通 XML 解析并静默 ACK，导致订阅/扫码事件丢失。
        if ((StrUtil.equalsIgnoreCase(encryptType, "aes") && StrUtil.isBlank(msgSignature))
                || (StrUtil.isBlank(encryptType) && requestBody.contains("<Encrypt>"))) {
            log.warn("[wx-mp-callback][POST][加密参数不完整 encryptType={}]", encryptType);
            return plainResponse(HttpStatus.BAD_REQUEST).body("invalid encryption parameters");
        }
        try {
            WxMpXmlMessage inMessage = parseMessage(requestBody, timestamp, nonce, encryptType, msgSignature);
            if (inMessage == null) {
                return plainResponse(HttpStatus.BAD_REQUEST).body("invalid xml");
            }
            handleEventMessage(inMessage);
            log.info("[wx-mp-callback][POST][处理成功 event={} costMs={}]",
                    inMessage.getEvent(), elapsedMs(startedAt));
            return plainResponse(HttpStatus.OK).body("success");
        } catch (Exception ex) {
            // 业务写库/事务失败时返回 500 触发微信的有限次重试；数据库侧保持幂等。
            // 注意：不记录 XML 原文、OpenID、Token、AESKey，避免泄露敏感信息。
            log.error("[wx-mp-callback][POST][处理失败，等待平台重试 costMs={}]", elapsedMs(startedAt), ex);
            return plainResponse(HttpStatus.INTERNAL_SERVER_ERROR).body("processing failed");
        }
    }

    @ApiAccessLog(enable = false)
    @PostMapping(path = "/relay", consumes = MediaType.APPLICATION_JSON_VALUE, produces = PLAIN)
    public ResponseEntity<String> relay(
            @RequestHeader(value = WxMpCallbackRelay.RELAY_TOKEN_HEADER, required = false) String token,
            @RequestBody RelayEvent event) {
        if (!wxMpCallbackRelay.acceptsRelay(token, event)) {
            return plainResponse(HttpStatus.FORBIDDEN).body("relay not authorized");
        }
        if (!isBindingEvent(event.event()) || StrUtil.isBlank(event.openid())
                || !wxMpCallbackRelay.canReceive(WxMpCallbackRelay.environmentOf(event.eventKey()))) {
            return plainResponse(HttpStatus.BAD_REQUEST).body("invalid relay event");
        }
        try {
            wxOfficialAccountService.handleSubscribeOrScan(event.openid(), event.eventKey(), event.createTime());
            return plainResponse(HttpStatus.OK).body("success");
        } catch (Exception ex) {
            log.error("[wx-mp-callback][RELAY][绑定处理失败 event={} errorType={}]",
                    event.event(), ex.getClass().getSimpleName());
            return plainResponse(HttpStatus.INTERNAL_SERVER_ERROR).body("processing failed");
        }
    }

    private long elapsedMs(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private WxMpXmlMessage parseMessage(String requestBody,
                                        String timestamp,
                                        String nonce,
                                        String encryptType,
                                        String msgSignature) throws WxErrorException {
        if (StrUtil.equalsIgnoreCase(encryptType, "aes")) {
            return WxMpXmlMessage.fromEncryptedXml(requestBody, wxMpService.getWxMpConfigStorage(), timestamp, nonce, msgSignature);
        }
        return WxMpXmlMessage.fromXml(requestBody);
    }

    private void handleEventMessage(WxMpXmlMessage message) {
        if (message == null || !StrUtil.equalsIgnoreCase(message.getMsgType(), "event")) {
            return;
        }
        String event = message.getEvent();
        String openid = message.getFromUser();
        if (isBindingEvent(event)) {
            String eventKey = message.getEventKey();
            Environment target = WxMpCallbackRelay.environmentOf(eventKey);
            if (target != Environment.PROD) {
                wxMpCallbackRelay.forward(target, new RelayEvent(event, openid, eventKey, message.getCreateTime()));
                return;
            }
            wxOfficialAccountService.handleSubscribeOrScan(openid, eventKey, message.getCreateTime());
            return;
        }
        if (StrUtil.equalsIgnoreCase(event, "unsubscribe")) {
            wxOfficialAccountService.markUnsubscribe(openid);
        }
    }

    private boolean isBindingEvent(String event) {
        return StrUtil.equalsIgnoreCase(event, "subscribe") || StrUtil.equalsIgnoreCase(event, "SCAN");
    }
}
