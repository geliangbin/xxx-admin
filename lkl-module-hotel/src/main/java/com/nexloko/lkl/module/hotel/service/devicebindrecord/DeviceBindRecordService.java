package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordHistoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 设备绑定历史记录 Service 接口。
 *
 * <p>绑定记录是设备级审计日志，查询范围按“当前账号授权门店集合”控制，
 * 不读取顶部门店 X-Store-Id。</p>
 */
public interface DeviceBindRecordService {

    Long createDeviceBindRecord(@Valid DeviceBindRecordSaveReqVO createReqVO);

    void updateDeviceBindRecord(@Valid DeviceBindRecordSaveReqVO updateReqVO);

    void deleteDeviceBindRecord(Long id);

    void deleteDeviceBindRecordListByIds(List<Long> ids);

    DeviceBindRecordDO getDeviceBindRecord(Long id);

    /** 原始动作级分页，保留兼容与导出能力。 */
    PageResult<DeviceBindRecordRespVO> getDeviceBindRecordPage(DeviceBindRecordPageReqVO pageReqVO);

    /**
     * 外层设备流转分页：只聚合 ROOM；同一个设备 MAC 永远只展示一行。
     */
    PageResult<DeviceBindRecordSummaryRespVO> getDeviceBindRecordSummaryPage(DeviceBindRecordPageReqVO pageReqVO);

    /**
     * 详情：选中设备 MAC 的门店/房间流转动作，仅返回 ROOM，分页展示。
     */
    PageResult<DeviceBindRecordRespVO> getDeviceBindRecordHistoryPage(DeviceBindRecordHistoryPageReqVO pageReqVO);

    /**
     * 独立详情：网关作为父节点时，其下所有门锁/子设备的 GATEWAY 绑定动作，分页展示。
     */
    PageResult<DeviceBindRecordRespVO> getGatewayTopologyHistoryPage(DeviceBindRecordHistoryPageReqVO pageReqVO);
}
