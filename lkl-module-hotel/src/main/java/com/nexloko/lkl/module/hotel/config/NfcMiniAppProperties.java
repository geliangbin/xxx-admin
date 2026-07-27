package com.nexloko.lkl.module.hotel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * NFC 标签调起专用小程序配置。
 *
 * <p>注意：不要复用 wx.miniapp，原 wx.miniapp 已被企业小程序 / 三方微信能力占用。
 * NFC 调起使用独立配置前缀 wx.nfc-miniapp，避免覆盖原有小程序登录、支付、订阅消息等配置。</p>
 *
 * <p>AppSecret 只能放在服务端配置文件或环境变量中，不能写到小程序前端。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "wx.nfc-miniapp")
public class NfcMiniAppProperties {

    /**
     * NFC 调起小程序 AppID。
     *
     * <p>对应配置：wx.nfc-miniapp.appid</p>
     */
    private String appid;

    /**
     * NFC 调起小程序 AppSecret。
     *
     * <p>对应配置：wx.nfc-miniapp.secret</p>
     */
    private String secret;

    /**
     * 微信 NFC 调起能力 model_id。
     *
     * <p>对应配置：wx.nfc-miniapp.model-id</p>
     */
    private String modelId = "eA3yaIfCIXCFnACCp_ojUQ";

    /**
     * 默认编码模式：MODEL=一型一码，DEVICE=一机一码。
     *
     * <p>当前业务要求是“一型一码”：同一个 model_id 只生成一个 Scheme，所有同型号设备/标签都写同一个内容。</p>
     */
    private String defaultCodeMode = "MODEL";

    /**
     * NFC 标签默认进入的小程序页面。
     *
     * <p>一型一码不再进入中转页，默认直接打开 C 端控制入口首页。</p>
     * <p>微信要求 path 不能携带 query，query 要单独放到 jump_wxa.query。</p>
     */
    private String defaultPath = "pages/main/main";

    /**
     * NFC 标签默认目标功能。
     */
    private String defaultTarget = "main";

    /**
     * NFC 标签默认进入的小程序环境：release / trial / develop。
     */
    private String defaultEnvVersion = "release";

    /**
     * 调微信接口连接超时时间，单位毫秒。
     */
    private Integer connectTimeoutMillis = 10000;

    /**
     * 调微信接口读取超时时间，单位毫秒。
     */
    private Integer readTimeoutMillis = 20000;

    /**
     * 调微信接口写入超时时间，单位毫秒。
     */
    private Integer writeTimeoutMillis = 20000;
}
