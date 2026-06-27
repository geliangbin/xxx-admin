package com.nexloko.lkl.module.hotel.controller.admin.open;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.message.WxMpXmlMessage;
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

    /**
     * 微信公众平台「配置消息推送」首次保存时，会通过 GET 请求校验 URL。
     * 外部访问地址：/admin-api/mp/open/portal
     */
    @GetMapping(produces = "text/plain;charset=utf-8")
    public String authGet(@RequestParam("signature") String signature,
                          @RequestParam("timestamp") String timestamp,
                          @RequestParam("nonce") String nonce,
                          @RequestParam("echostr") String echostr) {
        log.info("[authGet][微信服务号URL校验 signature={} timestamp={} nonce={} echostrLength={}]",
                signature, timestamp, nonce, echostr == null ? 0 : echostr.length());
        if (wxMpService.checkSignature(timestamp, nonce, signature)) {
            log.info("[authGet][微信服务号URL校验成功]");
            return echostr;
        }
        log.warn("[authGet][微信服务号URL校验失败 verify token fail]");
        return "";
    }

    /**
     * 接收服务号关注、扫码、取消关注等事件。
     * 注意：微信要求尽快返回 success，业务异常只记录日志，避免微信重复推送。
     */
    @PostMapping(produces = "application/xml;charset=utf-8")
    public String post(@RequestBody String requestBody,
                       @RequestParam("signature") String signature,
                       @RequestParam("timestamp") String timestamp,
                       @RequestParam("nonce") String nonce,
                       @RequestParam(value = "encrypt_type", required = false) String encryptType,
                       @RequestParam(value = "msg_signature", required = false) String msgSignature) {
        if (!wxMpService.checkSignature(timestamp, nonce, signature)) {
            log.warn("[post][微信服务号回调签名校验失败]");
            return "非法请求";
        }
        try {
            WxMpXmlMessage inMessage = parseMessage(requestBody, timestamp, nonce, encryptType, msgSignature);
            handleEventMessage(inMessage);
        } catch (Exception ex) {
            // 微信回调必须尽快返回 success，避免微信重复推送；异常在日志中保留。
            log.warn("[post][微信服务号回调处理异常 reason={}]", ex.getMessage(), ex);
        }
        return "success";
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
        if (StrUtil.equalsIgnoreCase(event, "subscribe") || StrUtil.equalsIgnoreCase(event, "SCAN")) {
            wxOfficialAccountService.handleSubscribeOrScan(openid, message.getEventKey());
            return;
        }
        if (StrUtil.equalsIgnoreCase(event, "unsubscribe")) {
            wxOfficialAccountService.markUnsubscribe(openid);
        }
    }
}
