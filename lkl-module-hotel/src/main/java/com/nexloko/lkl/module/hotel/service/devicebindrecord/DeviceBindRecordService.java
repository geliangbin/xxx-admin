package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 设备绑定历史记录 Service 接口
 *
 * @author 耐克斯
 */
public interface DeviceBindRecordService {

    /**
     * 创建设备绑定历史记录
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createDeviceBindRecord(@Valid DeviceBindRecordSaveReqVO createReqVO);

    /**
     * 更新设备绑定历史记录
     *
     * @param updateReqVO 更新信息
     */
    void updateDeviceBindRecord(@Valid DeviceBindRecordSaveReqVO updateReqVO);

    /**
     * 删除设备绑定历史记录
     *
     * @param id 编号
     */
    void deleteDeviceBindRecord(Long id);

    /**
    * 批量删除设备绑定历史记录
    *
    * @param ids 编号
    */
    void deleteDeviceBindRecordListByIds(List<Long> ids);

    /**
     * 获得设备绑定历史记录
     *
     * @param id 编号
     * @return 设备绑定历史记录
     */
    DeviceBindRecordDO getDeviceBindRecord(Long id);

    /**
     * 获得设备绑定历史记录分页
     *
     * @param pageReqVO 分页查询
     * @return 设备绑定历史记录分页
     */
    PageResult<DeviceBindRecordDO> getDeviceBindRecordPage(DeviceBindRecordPageReqVO pageReqVO);

}