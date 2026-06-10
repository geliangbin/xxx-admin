package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.config.BeancommOpenProperties;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommOpenResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Collections;

/**
 * 翼数 / Beancomm 开放平台 HTTP 客户端。
 *
 * 文档要求：
 * 1. POST Content-Type application/json；
 * 2. Header 中传 X-Beancomm-Timestamp / X-Beancomm-AppId / X-Beancomm-Signature；
 * 3. Signature = MD5(rawBody + Timestamp + AppSecret)。
 */
@Slf4j
@Component
public class BeancommOpenClient {

    @Resource
    private BeancommOpenProperties properties;

    public <T> BeancommOpenResponse<T> post(String path, Object requestBody, Class<T> dataClass) {
        checkConfig();

        String body = JsonUtils.toJsonString(requestBody == null ? Collections.emptyMap() : requestBody);
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000L);
        String sign = DigestUtil.md5Hex(body + timestamp + properties.getSecret());
        String url = buildUrl(path);

        if (Boolean.TRUE.equals(properties.getLogBody())) {
            log.info("[BeancommOpenClient][POST {} body={} timestamp={} sign={}]", url, body, timestamp, sign);
        } else {
            log.info("[BeancommOpenClient][POST {} timestamp={}]", url, timestamp);
        }

        String responseText;
        try {
            HttpResponse response = HttpRequest.post(url)
                    .header("Accept", "*/*")
                    .header("Connection", "Keep-Alive")
                    .header("Content-Type", "application/json")
                    .header("X-Beancomm-Timestamp", timestamp)
                    .header("X-Beancomm-AppId", properties.getAppId())
                    .header("X-Beancomm-Signature", sign)
                    .body(body)
                    .timeout(properties.getReadTimeoutMillis())
                    .execute();

            responseText = response.body();
            if (!response.isOk()) {
                log.error("[BeancommOpenClient][HTTP失败 status={} body={}]", response.getStatus(), responseText);
                throw ServiceExceptionUtil.exception0(1_002_090_001, "翼数开放平台HTTP请求失败，状态码：{}", response.getStatus());
            }
        } catch (Exception e) {
            if (e instanceof ServiceException) {
                throw (ServiceException) e;
            }
            log.error("[BeancommOpenClient][请求异常 url={} body={}]", url, body, e);
            throw ServiceExceptionUtil.exception0(1_002_090_002, "翼数开放平台请求异常：{}", e.getMessage());
        }

        return parseResponse(responseText, dataClass);
    }

    private <T> BeancommOpenResponse<T> parseResponse(String responseText, Class<T> dataClass) {
        JsonNode root = JsonUtils.parseTree(responseText);
        int code = root.path("code").asInt(-1);
        String message = root.path("message").asText("");

        if (code != 0) {
            log.error("[BeancommOpenClient][业务失败 code={} message={} body={}]", code, message, responseText);
            throw ServiceExceptionUtil.exception0(1_002_090_003, "翼数开放平台返回失败：{}", StrUtil.blankToDefault(message, String.valueOf(code)));
        }

        BeancommOpenResponse<T> result = new BeancommOpenResponse<>();
        result.setCode(code);
        result.setMessage(message);

        JsonNode dataNode = root.get("data");
        if (dataNode == null || dataNode.isNull() || dataClass == Void.class) {
            result.setData(null);
            return result;
        }

        try {
            if (dataClass == JsonNode.class) {
                @SuppressWarnings("unchecked")
                T data = (T) dataNode;
                result.setData(data);
            } else {
                result.setData(JsonUtils.getObjectMapper().treeToValue(dataNode, dataClass));
            }
            return result;
        } catch (Exception e) {
            log.error("[BeancommOpenClient][解析data失败 data={} dataClass={}]", dataNode, dataClass.getName(), e);
            throw ServiceExceptionUtil.exception0(1_002_090_004, "翼数开放平台返回数据解析失败");
        }
    }

    private void checkConfig() {
        if (!Boolean.TRUE.equals(properties.getEnabled())) {
            throw ServiceExceptionUtil.exception0(1_002_090_005, "翼数开放平台未启用");
        }
        if (StrUtil.isBlank(properties.getBaseUrl())) {
            throw ServiceExceptionUtil.exception0(1_002_090_006, "翼数开放平台 baseUrl 未配置");
        }
        if (StrUtil.isBlank(properties.getAppId())) {
            throw ServiceExceptionUtil.exception0(1_002_090_007, "翼数开放平台 appId 未配置");
        }
        if (StrUtil.isBlank(properties.getSecret())) {
            throw ServiceExceptionUtil.exception0(1_002_090_008, "翼数开放平台 secret 未配置");
        }
    }

    private String buildUrl(String path) {
        String baseUrl = StrUtil.removeSuffix(properties.getBaseUrl(), "/");
        String realPath = StrUtil.addPrefixIfNot(path, "/");
        return baseUrl + realPath;
    }
}
