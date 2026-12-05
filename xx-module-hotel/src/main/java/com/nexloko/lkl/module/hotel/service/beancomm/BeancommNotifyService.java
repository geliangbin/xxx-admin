package com.nexloko.lkl.module.hotel.service.beancomm;

import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommCallbackResponseDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommDeviceNotifyDTO;

import javax.servlet.http.HttpServletRequest;

/**
 * 翼数设备状态 / 透传回包通知服务。
 */
public interface BeancommNotifyService {

    /**
     * 处理翼数通知。
     *
     * @param notifyDTO 通知实体。对方传 JSON 对象，Controller 直接映射为实体。
     * @param rawBody 原始请求体。只用于 Signature = MD5(rawBody + timestamp + secret) 验签。
     * @param request HTTP 请求。
     * @return 返回给翼数的响应。
     */
    BeancommCallbackResponseDTO handleDeviceNotify(BeancommDeviceNotifyDTO notifyDTO,
                                                   String rawBody,
                                                   HttpServletRequest request);
}
