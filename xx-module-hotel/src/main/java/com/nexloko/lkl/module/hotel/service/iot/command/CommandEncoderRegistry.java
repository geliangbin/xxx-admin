package com.nexloko.lkl.module.hotel.service.iot.command;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 网关指令编码器注册表。
 *
 * <p>编码器是可选扩展点。当前动态 MQTT 下发直接使用统一帧编解码器，
 * 因此即使暂未注册 {@link GatewayCommandEncoder} 实现，应用也必须能够正常启动。</p>
 */
@Component
public class CommandEncoderRegistry {

    private final List<GatewayCommandEncoder> encoders;

    public CommandEncoderRegistry(ObjectProvider<GatewayCommandEncoder> encoderProvider) {
        this.encoders = encoderProvider.orderedStream().collect(Collectors.toList());
    }

    public byte[] encode(String mac, int type, int subType, byte[] content) {
        return encoders.stream()
                .filter(encoder -> encoder.supports(type, subType))
                .findFirst()
                .orElseThrow(() -> exception(HOTEL_COMMAND_ENCODER_REGISTRY_516, String.format(
                        "unsupported gateway command: %02X/%02X", type, subType)))
                .encode(mac, content);
    }

}
