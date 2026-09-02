package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;

/**
 * IoT 物模型分页查询请求 VO
 *
 * 用于根据产品、功能类型、名称、标识符等条件
 * 分页查询物模型功能定义。
 */
@Data
public class IotThingModelPageReqVO extends PageParam {

    /**
     * 产品 ID
     */
    private Long productId;

    /**
     * 功能类型
     *
     * 例如：
     * 1 - 属性
     * 2 - 服务
     * 3 - 事件
     *
     * 具体取值以项目中的枚举定义为准。
     */
    private Integer type;

    /**
     * 功能名称
     *
     * 通常用于模糊查询。
     */
    private String name;

    /**
     * 功能标识符
     *
     * 通常用于精确或模糊查询。
     */
    private String identifier;

}
