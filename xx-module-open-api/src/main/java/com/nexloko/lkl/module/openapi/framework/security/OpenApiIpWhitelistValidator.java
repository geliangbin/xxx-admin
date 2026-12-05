package com.nexloko.lkl.module.openapi.framework.security;

import cn.hutool.core.net.NetUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import org.springframework.stereotype.Component;

/**
 * IP白名单校验器
 *
 * @author 耐克斯
 */
@Component
public class OpenApiIpWhitelistValidator {

    /**
     * 校验IP是否在白名单中
     *
     * @param app 应用信息
     * @param clientIp 客户端IP
     */
    public void validate(OpenApiAppDO app, String clientIp) {
        String ipWhitelist = app.getIpWhitelist();
        
        // 未配置白名单则不限制
        if (StrUtil.isBlank(ipWhitelist)) {
            return;
        }

        String[] whitelist = ipWhitelist.split(",");
        for (String ip : whitelist) {
            ip = ip.trim();
            
            // 支持IP段（CIDR格式）
            if (ip.contains("/")) {
                if (isIpInCidr(clientIp, ip)) {
                    return;
                }
            } else {
                // 单个IP
                if (ip.equals(clientIp)) {
                    return;
                }
            }
        }

        throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_APP_IP_NOT_ALLOWED);
    }

    /**
     * 判断IP是否在CIDR范围内
     *
     * @param clientIp 客户端IP
     * @param cidr CIDR格式（如：192.168.1.0/24）
     * @return 是否在范围内
     */
    private boolean isIpInCidr(String clientIp, String cidr) {
        try {
            String[] parts = cidr.split("/");
            String subnet = parts[0];
            int prefixLength = Integer.parseInt(parts[1]);

            long clientIpLong = ipToLong(clientIp);
            long subnetIpLong = ipToLong(subnet);
            long mask = (-1L << (32 - prefixLength));

            return (clientIpLong & mask) == (subnetIpLong & mask);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * IP地址转长整型
     *
     * @param ip IP地址
     * @return 长整型
     */
    private long ipToLong(String ip) {
        String[] parts = ip.split("\\.");
        long result = 0;
        for (int i = 0; i < 4; i++) {
            result = result << 8 | Integer.parseInt(parts[i]);
        }
        return result;
    }

}