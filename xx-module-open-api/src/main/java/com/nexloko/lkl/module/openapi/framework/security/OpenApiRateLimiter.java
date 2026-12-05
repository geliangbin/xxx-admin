package com.nexloko.lkl.module.openapi.framework.security;

import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.concurrent.TimeUnit;

/**
 * 第三方API限流器
 *
 * @author 耐克斯
 */
@Component
public class OpenApiRateLimiter {

    private static final String RATE_LIMIT_KEY_PREFIX = "open_api:rate_limit:";

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 检查调用频率是否超限
     *
     * @param appId     应用ID
     * @param rateLimit 频率限制（次/分钟）
     */
    public void checkRateLimit(String appId, Integer rateLimit) {
        if (rateLimit == null || rateLimit <= 0) {
            return;
        }

        String redisKey = RATE_LIMIT_KEY_PREFIX + appId;
        
        // 使用Redis incr实现滑动窗口限流
        Long count = stringRedisTemplate.opsForValue().increment(redisKey);
        
        // 第一次调用时设置过期时间（1分钟）
        if (count != null && count == 1) {
            stringRedisTemplate.expire(redisKey, 60, TimeUnit.SECONDS);
        }

        // 判断是否超限
        if (count != null && count > rateLimit) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_RATE_LIMIT_EXCEEDED);
        }
    }

}