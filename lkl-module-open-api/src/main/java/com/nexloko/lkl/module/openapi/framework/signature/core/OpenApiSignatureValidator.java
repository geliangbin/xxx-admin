package com.nexloko.lkl.module.openapi.framework.signature.core;

import cn.hutool.crypto.SecureUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.concurrent.TimeUnit;

/**
 * 第三方API签名验证器
 *
 * @author 耐克斯
 */
@Component
public class OpenApiSignatureValidator {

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

        // 3. 比对签名
        if (!serverSign.equals(clientSign)) {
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
     * @param request   请求对象
     * @param appSecret 应用密钥
     * @return 签名字符串
     */
    private String buildSignString(HttpServletRequest request, String appSecret) {
        StringBuilder sb = new StringBuilder();

        // 1. 请求参数（排序后拼接）
        String queryString = request.getQueryString();
        if (queryString != null && !queryString.isEmpty()) {
            sb.append(sortQueryString(queryString));
        }

        // 2. 请求体
        String requestBody = (String) request.getAttribute("requestBody");
        if (requestBody != null && !requestBody.isEmpty()) {
            sb.append(normalizeJson(requestBody));
        }

        // 3. 请求头（appId、timestamp、nonce排序后拼接）
        String appId = request.getHeader("appId");
        String timestamp = request.getHeader("timestamp");
        String nonce = request.getHeader("nonce");
        sb.append("appId=").append(appId)
          .append("&nonce=").append(nonce)
          .append("&timestamp=").append(timestamp);

        // 4. appSecret
        sb.append(appSecret);

        return sb.toString();
    }

    private String normalizeJson(String json) {
        try {
            // 只去除换行符，保留所有空格
            return json.replaceAll("\\r?\\n", "").trim();
        } catch (Exception e) {
            return json;
        }
    }

}