package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;

@Data
public class IotDevicePageReqVO extends PageParam {

    /**
     * 门店筛选 ID。
     *
     * <p>该字段有两种使用语义：</p>
     * <ul>
     *     <li>/iot/device/page：兼容旧页面，仍可与 X-Store-Id 顶部门店共同限定当前门店；</li>
     *     <li>/iot/device/management-page：门店可选，仅受本页 storeId 过滤，不读取顶部请求头；
     *     缺失时查授权范围（平台角色还包含未归属库存），指定时必须有授权。</li>
     * </ul>
     */
    private Long storeId;

    private String deviceName;
    private String deviceMac;
    private Long productId;

    /**
     * 产品连接形态：0 直连/独立，1 网关子设备，2 网关。
     * 注意：这不是门锁/取电开关/网关等业务硬件类型。
     */
    private Integer deviceType;

    /**
     * 业务硬件类型：1 门锁、2 干接点、3 门锁模块、4 取电开关、5 蓝牙485、
     * 6 发卡器、7 网关、8 梯禁、9 门禁、99 未知。
     */
    private Integer businessDeviceType;

    private Integer state;
    /** 兼容旧设备状态筛选参数。 */
    private Integer status;
    /** 在线状态：0 离线，1 在线；设备管理新页面优先使用该字段。 */
    private Integer onlineStatus;

    /** 首页门锁低电量专用筛选：仅当前有效主门锁绑定且电量 0-19%。 */
    private Boolean lowPowerOnly;
    private String nickname;
    private Long groupId;
    /** 房间关键字：匹配房间号、房间别名或房间名称。 */
    private String roomKeyword;
    private Long gatewayId;

    /**
     * 统一关键字：设备名称、MAC、SN、产品名称。
     */
    private String keyword;

    /**
     * 门店归属状态：0 没有有效的非空 store_id 绑定，1 已存在此类绑定。
     * 以 h_room_device_bind.deleted=0 且 store_id 不为空为准。
     */
    private Integer bindStatus;
}
