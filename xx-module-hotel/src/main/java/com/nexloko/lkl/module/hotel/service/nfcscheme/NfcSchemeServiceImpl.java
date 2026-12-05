package com.nexloko.lkl.module.hotel.service.nfcscheme;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.invalidParamException;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.nexloko.lkl.module.hotel.config.NfcMiniAppProperties;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateRespVO;
import lombok.extern.slf4j.Slf4j;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class NfcSchemeServiceImpl implements NfcSchemeService {

    /** 一型一码：同一个 model_id 只生成/写入一个 Scheme，所有同型号设备共用。 */
    private static final String CODE_MODE_MODEL = "MODEL";

    /** 一机一码：同一个 model_id 下按 sn 区分不同设备/标签。仅保留兼容，不作为当前默认。 */
    private static final String CODE_MODE_DEVICE = "DEVICE";

    private static final String DEFAULT_HOME_PATH = "pages/main/main";
    private static final String DEFAULT_TARGET = "main";
    private static final String DEFAULT_ENV_VERSION = "release";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    /** access_token 提前 5 分钟过期，避免临界点调用失败。 */
    private static final long ACCESS_TOKEN_EXPIRE_AHEAD_MILLIS = 5 * 60 * 1000L;

    @Resource
    private NfcMiniAppProperties nfcMiniAppProperties;

    private volatile String cachedAccessToken;
    private volatile long cachedAccessTokenExpireAtMillis;

    @Override
    public NfcSchemeGenerateRespVO generate(NfcSchemeGenerateReqVO reqVO) {
        reqVO = reqVO == null ? new NfcSchemeGenerateReqVO() : reqVO;

        String codeMode = normalizeCodeMode(firstNotBlank(reqVO.getCodeMode(), nfcMiniAppProperties.getDefaultCodeMode(), CODE_MODE_MODEL));
        String modelId = firstNotBlank(reqVO.getModelId(), nfcMiniAppProperties.getModelId());
        if (StrUtil.isBlank(modelId)) {
            throw invalidParamException("请提供 modelId 或配置 wx.nfc-miniapp.model-id");
        }
        String envVersion = normalizeEnvVersion(firstNotBlank(reqVO.getEnvVersion(), nfcMiniAppProperties.getDefaultEnvVersion(), DEFAULT_ENV_VERSION));

        String path;
        String query;
        String sn = null;
        String target;

        if (CODE_MODE_MODEL.equals(codeMode)) {
            // 当前业务为“一型一码”：所有同型号设备都写同一个 Scheme。
            // 因此这里强制忽略 sn、storeId、roomId、orderId、deviceId、tagId、自定义 query，避免生成成“一机一码/一房一码”。
            path = normalizePath(firstNotBlank(nfcMiniAppProperties.getDefaultPath(), DEFAULT_HOME_PATH));
            target = DEFAULT_TARGET;
            query = buildModelSharedQuery(modelId, target);
            if (StrUtil.isNotBlank(reqVO.getSn()) || hasBusinessParams(reqVO) || StrUtil.isNotBlank(reqVO.getQuery())) {
                log.info("[NFC Scheme] 一型一码模式已忽略前端传入的个性化参数 sn={}, query={}, storeId={}, roomId={}, orderId={}, deviceId={}, tagId={}",
                        reqVO.getSn(), reqVO.getQuery(), reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getOrderId(), reqVO.getDeviceId(), reqVO.getTagId());
            }
        } else {
            path = normalizePath(firstNotBlank(reqVO.getPath(), nfcMiniAppProperties.getDefaultPath(), DEFAULT_HOME_PATH));
            target = firstNotBlank(reqVO.getTarget(), nfcMiniAppProperties.getDefaultTarget(), DEFAULT_TARGET);
            sn = trimToNull(reqVO.getSn());
            query = firstNotBlank(reqVO.getQuery(), buildDeviceQuery(reqVO, modelId, target));
            if (StrUtil.isBlank(sn)) {
                throw exception(HOTEL_NFC_SCHEME_168);
            }
        }

        validateBaseConfig();
        validatePath(path);
        validateWxQuery(query);

        NfcSchemeGenerateRespVO respVO = new NfcSchemeGenerateRespVO();
        respVO.setModelId(modelId);
        respVO.setCodeMode(codeMode);
        respVO.setSn(sn);
        respVO.setPath(path);
        respVO.setQuery(query);
        respVO.setEnvVersion(envVersion);
        respVO.setBusinessScope(CODE_MODE_MODEL.equals(codeMode)
                ? "一型一码：同一个 model_id 下所有设备/标签共用同一个 NFC Scheme，打开C端控制入口首页。"
                : "一机一码：同一个 model_id 下按 sn 区分不同设备/标签。当前微信能力如果是“一型一码”，请不要使用该模式。");
        respVO.setWriteTip(CODE_MODE_MODEL.equals(codeMode)
                ? "把标签内容按 URI/URL 写入所有同型号 NFC 标签；不要再按房间、设备、SN分别生成。"
                : "把标签内容写入当前 SN 对应的 NFC 标签；不同 SN 需要分别生成。");

        OkHttpClient httpClient = buildHttpClient();
        String accessToken = getAccessToken(httpClient);
        if (StrUtil.isBlank(accessToken)) {
            throw exception(HOTEL_NFC_SCHEME_169);
        }

        JSONObject body = new JSONObject(true);
        JSONObject jumpWxa = new JSONObject(true);
        jumpWxa.put("path", path);
        jumpWxa.put("query", query);
        jumpWxa.put("env_version", envVersion);
        body.put("jump_wxa", jumpWxa);
        body.put("model_id", modelId);
        if (CODE_MODE_DEVICE.equals(codeMode) && StrUtil.isNotBlank(sn)) {
            body.put("sn", sn);
        }

        String url = "https://api.weixin.qq.com/wxa/generatenfcscheme?access_token=" + accessToken;
        log.info("[NFC Scheme] 请求微信生成NFC Scheme codeMode={}, modelId={}, hasSn={}, path={}, query={}, envVersion={}",
                codeMode, modelId, StrUtil.isNotBlank(sn), path, query, envVersion);

        Request request = new Request.Builder()
                .url(url)
                .post(RequestBody.create(JSON_MEDIA_TYPE, body.toJSONString()))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            String responseBody = response.body() == null ? "" : response.body().string();
            JSONObject result = parseJsonObject(responseBody);
            Integer errcode = result == null ? null : result.getInteger("errcode");
            String errmsg = result == null ? null : result.getString("errmsg");
            String openlink = result == null ? null : result.getString("openlink");

            respVO.setErrcode(errcode);
            respVO.setErrmsg(errmsg);
            respVO.setOpenlink(openlink);
            respVO.setTagContent(openlink);

            if (!Integer.valueOf(0).equals(errcode) || StrUtil.isBlank(openlink)) {
                log.warn("[NFC Scheme] 微信返回失败 httpCode={}, body={}", response.code(), responseBody);
                throw exception(HOTEL_NFC_SCHEME_170, buildWxErrorMessage(errcode, errmsg, codeMode));
            }

            log.info("[NFC Scheme] 生成成功 codeMode={}, modelId={}, path={}, envVersion={}", codeMode, modelId, path, envVersion);
            return respVO;
        } catch (com.nexloko.lkl.framework.common.exception.ServiceException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("[NFC Scheme] 调用微信生成NFC Scheme异常 codeMode={}, modelId={}", codeMode, modelId, e);
            throw exceptionWithCause(HOTEL_NFC_SCHEME_171, e);
        }
    }

    private OkHttpClient buildHttpClient() {
        int connectTimeoutMillis = positiveOrDefault(nfcMiniAppProperties.getConnectTimeoutMillis(), 10000);
        int readTimeoutMillis = positiveOrDefault(nfcMiniAppProperties.getReadTimeoutMillis(), 20000);
        int writeTimeoutMillis = positiveOrDefault(nfcMiniAppProperties.getWriteTimeoutMillis(), 20000);
        return new OkHttpClient.Builder()
                .connectTimeout(connectTimeoutMillis, TimeUnit.MILLISECONDS)
                .readTimeout(readTimeoutMillis, TimeUnit.MILLISECONDS)
                .writeTimeout(writeTimeoutMillis, TimeUnit.MILLISECONDS)
                .build();
    }

    private String getAccessToken(OkHttpClient httpClient) {
        long now = System.currentTimeMillis();
        if (StrUtil.isNotBlank(cachedAccessToken) && now < cachedAccessTokenExpireAtMillis) {
            return cachedAccessToken;
        }

        synchronized (this) {
            now = System.currentTimeMillis();
            if (StrUtil.isNotBlank(cachedAccessToken) && now < cachedAccessTokenExpireAtMillis) {
                return cachedAccessToken;
            }

            String url = String.format(
                    "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                    urlEncode(nfcMiniAppProperties.getAppid()),
                    urlEncode(nfcMiniAppProperties.getSecret())
            );

            Request request = new Request.Builder().url(url).get().build();
            try (Response response = httpClient.newCall(request).execute()) {
                String body = response.body() == null ? "" : response.body().string();
                JSONObject result = parseJsonObject(body);
                String accessToken = result == null ? null : result.getString("access_token");
                if (StrUtil.isNotBlank(accessToken)) {
                    Integer expiresIn = result.getInteger("expires_in");
                    long ttlMillis = (expiresIn == null || expiresIn <= 0 ? 7200L : expiresIn.longValue()) * 1000L;
                    cachedAccessToken = accessToken;
                    cachedAccessTokenExpireAtMillis = System.currentTimeMillis() + Math.max(60 * 1000L, ttlMillis - ACCESS_TOKEN_EXPIRE_AHEAD_MILLIS);
                    return accessToken;
                }
                Integer errcode = result == null ? null : result.getInteger("errcode");
                String errmsg = result == null ? null : result.getString("errmsg");
                log.warn("[NFC Scheme] 获取access_token失败 httpCode={}, errcode={}, errmsg={}", response.code(), errcode, errmsg);
            } catch (Exception e) {
                log.error("[NFC Scheme] 获取access_token异常", e);
            }
            cachedAccessToken = null;
            cachedAccessTokenExpireAtMillis = 0L;
            return null;
        }
    }

    private String buildModelSharedQuery(String modelId, String target) {
        Map<String, String> queryMap = new LinkedHashMap<>();
        queryMap.put("entry", "nfc");
        queryMap.put("target", firstNotBlank(target, DEFAULT_TARGET));
        queryMap.put("modelId", modelId);
        queryMap.put("codeMode", CODE_MODE_MODEL);
        return encodeQueryMap(queryMap);
    }

    private String buildDeviceQuery(NfcSchemeGenerateReqVO reqVO, String modelId, String target) {
        Map<String, String> queryMap = new LinkedHashMap<>();
        queryMap.put("entry", "nfc");
        queryMap.put("target", firstNotBlank(target, DEFAULT_TARGET));
        queryMap.put("modelId", modelId);
        queryMap.put("codeMode", CODE_MODE_DEVICE);
        putIfNotBlank(queryMap, "sn", reqVO.getSn());
        putIfNotBlank(queryMap, "tagId", reqVO.getTagId());
        putIfNotNull(queryMap, "storeId", reqVO.getStoreId());
        putIfNotNull(queryMap, "roomId", reqVO.getRoomId());
        putIfNotNull(queryMap, "orderId", reqVO.getOrderId());
        putIfNotBlank(queryMap, "deviceId", reqVO.getDeviceId());
        return encodeQueryMap(queryMap);
    }

    private String encodeQueryMap(Map<String, String> queryMap) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : queryMap.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(urlEncode(entry.getKey())).append('=').append(urlEncode(entry.getValue()));
        }
        return sb.toString();
    }

    private void validateBaseConfig() {
        if (StrUtil.isBlank(nfcMiniAppProperties.getAppid())) {
            throw exception(HOTEL_NFC_SCHEME_172);
        }
        if (StrUtil.isBlank(nfcMiniAppProperties.getSecret())) {
            throw exception(HOTEL_NFC_SCHEME_173);
        }
    }

    private void validatePath(String path) {
        if (StrUtil.isBlank(path)) {
            throw exception(HOTEL_NFC_SCHEME_174);
        }
        if (path.contains("?") || path.contains("&")) {
            throw exception(HOTEL_NFC_SCHEME_175);
        }
        if (path.startsWith("/")) {
            throw exception(HOTEL_NFC_SCHEME_176);
        }
    }

    private void validateWxQuery(String query) {
        if (query != null && query.length() > 1024) {
            throw exception(HOTEL_NFC_SCHEME_177);
        }
        if (query != null && query.startsWith("?")) {
            throw exception(HOTEL_NFC_SCHEME_178);
        }
    }

    private String buildWxErrorMessage(Integer errcode, String errmsg, String codeMode) {
        String prefix = "微信生成NFC Scheme失败";
        if (errcode == null) {
            return prefix + "：返回结果为空";
        }
        switch (errcode) {
            case 40002:
                return prefix + "：暂无生成权限，请确认小程序主体、NFC能力申请是否通过";
            case 40013:
                return prefix + "：AppID无效，请确认 wx.nfc-miniapp.appid 是否是申请NFC能力的小程序AppID";
            case 40001:
            case 40125:
                return prefix + "：AppSecret无效，请确认 wx.nfc-miniapp.secret 是否和当前小程序AppID匹配";
            case 85079:
                return prefix + "：小程序没有线上版本，请先发布正式版；如果你在测体验版，请把 env_version 设置为 trial 并确认页面已上传到体验版";
            case 40165:
                return prefix + "：小程序页面path错误，请确认页面已发布且path不携带query；当前一型一码默认页面为 pages/main/main";
            case 40212:
                return prefix + "：query格式错误，请使用 k1=v1&k2=v2 格式并控制长度";
            case 85402:
                return prefix + "：env_version错误，只能是 release/trial/develop";
            case 9800003:
                return prefix + "：model_id检查不通过，请核对微信后台的设备型号ID";
            case 9800007:
                return prefix + "：该model_id尚未获得NFC标签调起能力";
            case 9800008:
                return prefix + "：当前微信能力是“一机一码”，必须填写SN；如果要做一型一码，需要在微信后台确认该model_id能力类型";
            case 9800009:
                return CODE_MODE_MODEL.equals(codeMode)
                        ? prefix + "：当前微信能力是一型一码，不能传SN；后端已按一型一码处理，请确认是否仍有旧前端/旧接口在传sn"
                        : prefix + "：当前微信能力是一型一码，SN必须为空；请切换为“一型一码”模式生成";
            default:
                return prefix + "：errcode=" + errcode + "，errmsg=" + errmsg;
        }
    }

    private boolean hasBusinessParams(NfcSchemeGenerateReqVO reqVO) {
        return reqVO.getStoreId() != null
                || reqVO.getRoomId() != null
                || reqVO.getOrderId() != null
                || StrUtil.isNotBlank(reqVO.getDeviceId())
                || StrUtil.isNotBlank(reqVO.getTagId())
                || StrUtil.isNotBlank(reqVO.getTarget()) && !DEFAULT_TARGET.equals(reqVO.getTarget());
    }

    private String normalizeCodeMode(String codeMode) {
        String text = trimToNull(codeMode);
        if (text == null) {
            return CODE_MODE_MODEL;
        }
        text = text.toUpperCase();
        if ("TYPE".equals(text) || "MODEL_CODE".equals(text) || "ONE_MODEL".equals(text)) {
            return CODE_MODE_MODEL;
        }
        if ("SN".equals(text) || "ONE_DEVICE".equals(text) || "DEVICE_CODE".equals(text)) {
            return CODE_MODE_DEVICE;
        }
        if (CODE_MODE_MODEL.equals(text) || CODE_MODE_DEVICE.equals(text)) {
            return text;
        }
        throw exception(HOTEL_NFC_SCHEME_179);
    }

    private String normalizePath(String path) {
        path = trimToNull(path);
        if (path == null) {
            return DEFAULT_HOME_PATH;
        }
        return path.replaceFirst("^/+", "");
    }

    private String normalizeEnvVersion(String envVersion) {
        envVersion = trimToNull(envVersion);
        if (envVersion == null) {
            return DEFAULT_ENV_VERSION;
        }
        if ("release".equals(envVersion) || "trial".equals(envVersion) || "develop".equals(envVersion)) {
            return envVersion;
        }
        throw exception(HOTEL_NFC_SCHEME_180);
    }

    private int positiveOrDefault(Integer value, int defaultValue) {
        return value != null && value > 0 ? value : defaultValue;
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            String text = trimToNull(value);
            if (text != null) {
                return text;
            }
        }
        return null;
    }

    private void putIfNotBlank(Map<String, String> map, String key, String value) {
        String text = trimToNull(value);
        if (text != null) {
            map.put(key, text);
        }
    }

    private void putIfNotNull(Map<String, String> map, String key, Long value) {
        if (value != null) {
            map.put(key, String.valueOf(value));
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        return text.isEmpty() ? null : text;
    }

    private String urlEncode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return value == null ? "" : value;
        }
    }

    private JSONObject parseJsonObject(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }
        try {
            return JSONObject.parseObject(text);
        } catch (Exception e) {
            log.warn("[NFC Scheme] 微信返回非JSON：{}", text);
            return null;
        }
    }
}
