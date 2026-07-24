package com.nexloko.lkl.module.hotel.service.device;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.*;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.AppDeviceModelRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBindOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 设备管理 Service 接口
 *
 * @author 耐克斯
 */
public interface DeviceService {

    /**
     * 创建设备管理
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createDevice(@Valid DeviceSaveReqVO createReqVO);

    /**
     * 更新设备管理
     *
     * @param updateReqVO 更新信息
     */
    void updateDevice(@Valid DeviceSaveReqVO updateReqVO);

    /**
     * 删除设备管理
     *
     * @param id 编号
     */
    void deleteDevice(Long id);

    /**
    * 批量删除设备管理
    *
    * @param ids 编号
    */
    void deleteDeviceListByIds(List<Long> ids);

    /**
     * 获得设备管理
     *
     * @param id 编号
     * @return 设备管理
     */
    DeviceDO getDevice(Long id);

    /**
     * 获得设备管理分页
     *
     * @param pageReqVO 分页查询
     * @return 设备管理分页
     */
    PageResult<DeviceDO> getDevicePage(DevicePageReqVO pageReqVO);

    /**
     * 查询当前真正可绑定的设备列表。
     *
     * 注意：是否可绑定以 h_room_device_bind 当前有效绑定关系为准，
     * 不直接依赖 h_device.bind_status，避免冗余状态不一致导致弹窗无数据。
     */
    List<DeviceDO> getAvailableDeviceList(DevicePageReqVO pageReqVO);


    /** 小程序
     * 获取设备绑定选项列表（可绑定 + 已绑定）
     *
     * @param pageReqVO 查询条件
     * @return 设备绑定选项（含两个列表）
     */
    DeviceBindOptionRespVO getDeviceBindOptionList(DevicePageReqVO pageReqVO);

    /**
     * 根据门店ID和设备MAC获取设备型号信息
     *
     * @param storeId 门店ID
     * @param deviceMac 设备MAC(不带冒号,全部大写)
     * @param deviceType 设备类型
     * @return 设备型号信息, 不存在返回null
     */
    AppDeviceModelRespVO getDeviceModelByMac(Long storeId, String deviceMac, Integer deviceType);
}