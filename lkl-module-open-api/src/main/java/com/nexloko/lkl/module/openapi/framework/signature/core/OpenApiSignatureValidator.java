package com.nexloko.lkl.module.openapi.framework.signature.core;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.json.JSONNull;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

/**
 * 第三方API签名验证器
 *
 * @author 耐克斯
 */
@Component
public class OpenApiSignatureValidator {

    private static final Logger log = LoggerFactory.getLogger(OpenApiSignatureValidator.class);

    private static final String NONCE_REDIS_KEY_PREFIX = "open_api:signature:nonce:";

    @Resource
    private OpenApiAppService openApiAppService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 验证签名
     *
     * @param request  请求对象
     * @param appSecret 应用密钥
     * @param clientSign 客户端签名
     */
    public void validate(HttpServletRequest request, String appSecret, String clientSign) {
        // 1. 构建签名字符串
        String signString = buildSignString(request, appSecret);

        // 2. 服务端计算签名（HMAC-SHA256）
        String serverSign = SecureUtil.hmacSha256(appSecret.getBytes()).digestHex(signString);

        // 调试日志
        log.info("[OpenAPI签名验证] appId={}, clientSign={}", request.getHeader("appId"), clientSign);
        log.info("[OpenAPI签名验证] serverSign={}", serverSign);
        log.info("[OpenAPI签名验证] signString={}", signString);

        // 3. 比对签名
        if (!serverSign.equals(clientSign)) {
            log.error("[OpenAPI签名验证] 签名不匹配! clientSign={}, serverSign={}", clientSign, serverSign);
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_INVALID);
        }
    }

    /**
     * 验证时间戳（防重放攻击）
     *
     * @param timestamp 请求时间戳
     * @param timeout   超时时间（毫秒）
     */
    public void validateTimestamp(String timestamp, long timeout) {
        long currentTime = System.currentTimeMillis();
        long requestTime;
        try {
            requestTime = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_TIMESTAMP_MISSING);
        }

        long timeDiff = currentTime - requestTime;
        if (timeDiff > timeout || timeDiff < -timeout) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_TIMESTAMP_EXPIRED);
        }
    }

    /**
     * 验证Nonce（防重放攻击）
     *
     * @param appId 应用ID
     * @param nonce 随机字符串
     * @param nonceExpireSeconds Nonce过期时间（秒）
     */
    public void validateNonce(String appId, String nonce, int nonceExpireSeconds) {
        String redisKey = NONCE_REDIS_KEY_PREFIX + appId + ":" + nonce;

        // 检查Redis中是否已存在该nonce
        Boolean exists = stringRedisTemplate.hasKey(redisKey);
        if (Boolean.TRUE.equals(exists)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_SIGNATURE_NONCE_REUSED);
        }

        // 将nonce存入Redis，设置过期时间
        stringRedisTemplate.opsForValue().set(redisKey, "1", nonceExpireSeconds, TimeUnit.SECONDS);
    }

    /**
     * 排序查询字符串
     *
     * @param queryString 查询字符串
     * @return 排序后的查询字符串
     */
    private String sortQueryString(String queryString) {
        String[] pairs = queryString.split("&");
        java.util.Arrays.sort(pairs);
        return String.join("&", pairs);
    }

    /**
     * 构建签名字符串
     *
     * 签名规则（对第三方友好）：
     * 1. 收集所有业务参数（GET 查询参数 + POST body JSON 参数）
     * 2. 按 key 字典序排序后拼接：key1=value1&key2=value2
     * 3. 拼接请求头参数：appId=xxx&nonce=xxx&timestamp=xxx
     * 4. 拼接 appSecret
     *
     * 第三方调用者只需要：
     * - GET 请求：查询参数排序拼接
     * - POST 请求：body JSON 的 key-value 排序拼接（无需关心 JSON 格式）
     *
     * @param request   请求对象
     * @param appSecret 应用密钥
     * @return 签名字符串
     */
    private String buildSignString(HttpServletRequest request, String appSecret) {
        // 使用 TreeMap 自动按 key 字典序排序
        TreeMap<String, String> params = new TreeMap<>();

        // 1. 解析查询参数（GET 请求的参数）
        String queryString = request.getQueryString();
        if (StrUtil.isNotBlank(queryString)) {
            String[] pairs = queryString.split("&");
            for (String pair : pairs) {
                int idx = pair.indexOf('=');
                if (idx > 0) {
                    String key = pair.substring(0, idx);
                    String value = pair.substring(idx + 1);
                    params.put(key, value);
                }
            }
        }

        // 2. 解析请求体参数（POST 请求的 JSON body）
        // 使用框架已有的 ServletUtils.getBody()，它依赖 CacheRequestBodyFilter 缓存
        String requestBody = ServletUtils.getBody(request);
        if (StrUtil.isNotBlank(requestBody)) {
            parseJsonToParams(requestBody, params);
        }

        // 3. 拼接所有业务参数
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (sb.length() > 0) {
                sb.append("&");
            }
            sb.append(entry.getKey()).append("=").append(entry.getValue());
        }

        // 4. 拼接请求头参数（appId、nonce、timestamp）
        String appId = request.getHeader("appId");
        String timestamp = request.getHeader("timestamp");
        String nonce = request.getHeader("nonce");
        sb.append("&appId=").append(appId)
          .append("&nonce=").append(nonce)
          .append("&timestamp=").append(timestamp);

        // 5. 拼接 appSecret
        sb.append(appSecret);

        return sb.toString();
    }

    /**
     * 将 JSON 字符串解析为 key-value 参数
     *
     * 支持：
     * - 普通字段：直接拼接 key=value
     * - 嵌套对象：转为 JSON 字符串后拼接
     * - 数组：转为 JSON 字符串后拼接
     *
     * @param json   JSON 字符串
     * @param params 参数 Map（会自动排序）
     */
    private void parseJsonToParams(String json, TreeMap<String, String> params) {
        try {
            JSONObject jsonObject = JSONUtil.parseObj(json);
            for (Map.Entry<String, Object> entry : jsonObject.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (value == null || value instanceof JSONNull) {
                    continue;
                }
                // 如果是字符串，直接使用；否则转为 JSON 字符串
                if (value instanceof String) {
                    params.put(key, (String) value);
                } else {
                    params.put(key, JSONUtil.toJsonStr(value));
                }
            }
        } catch (Exception e) {
            // JSON 解析失败时，使用原始字符串
            params.put("body", json);
        }
    }

}