package com.nexloko.lkl.module.hotel.enums;

public enum OperationType {
    /**
     * 	创建订单(首次办理入住	“张三入住101房，预计住2晚”)
     */
    CREATE,
    /**
     * 添加同住人(入住后增加同行客人	“新增同住人：李四（身份证XXX）”)
     */
    ADD_GUEST,
    /**
     * 同住人离店
     */
    REMOVE_GUEST,
    /**
     * 换房(从一个房间换到另一个房间	“换房：101 → 201”)
     */
    TRANSFER,
    /**
     * 修改入住单时间(“单号:RZ2026012731939995,离店时间更新为:2026-01-27 11:42:44”)
     */
    EXTEND,
    /**
     * 退房
     */
    CHECKOUT,
}
