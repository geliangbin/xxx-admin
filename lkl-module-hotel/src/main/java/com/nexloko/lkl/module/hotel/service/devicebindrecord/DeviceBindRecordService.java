package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSaveReqVO;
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

    /**
     * 获取统一设备绑定记录分页。
     *
     * @param pageReqVO 查询条件；storeId 为空时查询当前账号全部授权门店
     */
    PageResult<DeviceBindRecordRespVO> getDeviceBindRecordPage(DeviceBindRecordPageReqVO pageReqVO);
}
