package com.nexloko.lkl.module.hotel.service.iot;

import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.AppIotProvisionRespVO;

/**
 * ESP32 免烧录 MQTT 三元组下发 Service。
 */
public interface IotProvisionService {

    /**
     * 根据硬件上报 deviceMac 返回最小三元组：product_key、device_mac、device_secret。
     *
     * <p>强规则：设备必须已存在于 h_device，接口不会自动创建 h_device。</p>
     */
    AppIotProvisionRespVO provisionByDeviceMac(String rawDeviceMac, String requestIp);

}
