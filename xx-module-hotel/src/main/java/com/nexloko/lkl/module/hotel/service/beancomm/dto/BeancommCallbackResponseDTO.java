package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BeancommCallbackResponseDTO {

    /**
     * code = 0 表示成功
     */
    private Integer code;

    /**
     * 响应消息
     */
    private String message;

    /**
     * 返回数据
     */
    private Object data;

    public static BeancommCallbackResponseDTO success() {
        return new BeancommCallbackResponseDTO(0, "成功", null);
    }

    public static BeancommCallbackResponseDTO success(Object data) {
        return new BeancommCallbackResponseDTO(0, "成功", data);
    }

    public static BeancommCallbackResponseDTO success(String message, Object data) {
        return new BeancommCallbackResponseDTO(0, message, data);
    }

    public static BeancommCallbackResponseDTO fail(String message) {
        return new BeancommCallbackResponseDTO(1, message, null);
    }

    public static BeancommCallbackResponseDTO fail(String message, Object data) {
        return new BeancommCallbackResponseDTO(1, message, data);
    }
}