package com.nexloko.lkl.module.hotel.service.devicemodel;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 设备型号 Service 接口
 *
 * @author 耐克斯
 */
public interface DeviceModelService {

    /**
     * 创建设备型号
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createDeviceModel(@Valid DeviceModelSaveReqVO createReqVO);

    /**
     * 更新设备型号
     *
     * @param updateReqVO 更新信息
     */
    void updateDeviceModel(@Valid DeviceModelSaveReqVO updateReqVO);

    /**
     * 删除设备型号
     *
     * @param id 编号
     */
    void deleteDeviceModel(Long id);

    /**
    * 批量删除设备型号
    *
    * @param ids 编号
    */
    void deleteDeviceModelListByIds(List<Long> ids);

    /**
     * 获得设备型号
     *
     * @param id 编号
     * @return 设备型号
     */
    DeviceModelDO getDeviceModel(Long id);

    /**
     * 获得设备型号分页
     *
     * @param pageReqVO 分页查询
     * @return 设备型号分页
     */
    PageResult<DeviceModelDO> getDeviceModelPage(DeviceModelPageReqVO pageReqVO);

}