package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import lombok.Data;

/**
 * 翼数开放平台统一返回结构。
 */
@Data
public class BeancommOpenResponse<T> {

    /** 0 表示成功 */
    private Integer code;

    /** 返回消息 */
    private String message;

    /** 业务数据 */
    private T data;
}
