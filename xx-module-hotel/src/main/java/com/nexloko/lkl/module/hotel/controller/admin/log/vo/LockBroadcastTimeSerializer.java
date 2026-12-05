package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** 广播时间在服务端以北京时间表示，接口仍返回毫秒时间戳。 */
public class LockBroadcastTimeSerializer extends JsonSerializer<LocalDateTime> {

    private static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");

    @Override
    public void serialize(LocalDateTime value, JsonGenerator generator, SerializerProvider provider) throws IOException {
        generator.writeNumber(value.atZone(CHINA_ZONE).toInstant().toEpochMilli());
    }
}
