package com.nexloko.lkl.module.hotel.dal.mysql.device;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DevicePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface DeviceMapper extends BaseMapperX<DeviceDO> {

    default PageResult<DeviceDO> selectPage(DevicePageReqVO reqVO) {
        return selectPage(reqVO, buildDeviceQueryWrapper(reqVO, true));
    }

    /**
     * 查询可绑定设备列表。
     *
     * 核心原则：
     * 1. 可绑定状态以 h_room_device_bind 当前有效绑定关系为准；
     * 2. h_device.bind_status 只作为冗余展示字段，不能作为唯一判断依据；
     * 3. 这样可以避免 h_device.bind_status 为 NULL、1 或历史脏数据时，明明未绑定却不出现在绑定弹窗。
     */
    default List<DeviceDO> selectAvailableList(DevicePageReqVO reqVO) {
        LambdaQueryWrapperX<DeviceDO> wrapper = buildDeviceQueryWrapper(reqVO, false);

        wrapper.notExists("SELECT 1 "
                + "FROM h_room_device_bind b "
                + "WHERE b.deleted = 0 "
                + "AND (b.device_id = h_device.id OR b.device_mac = h_device.device_mac)");

        return selectList(wrapper);
    }

    /**
     * 构建设备通用查询条件。
     *
     * @param includeBindStatus 是否使用 h_device.bind_status 过滤。普通设备分页可以使用；
     *                          可绑定设备列表不能使用，因为绑定状态应该从 h_room_device_bind 推导。
     */
    static LambdaQueryWrapperX<DeviceDO> buildDeviceQueryWrapper(DevicePageReqVO reqVO, boolean includeBindStatus) {
        DevicePageReqVO query = reqVO == null ? new DevicePageReqVO() : reqVO;

        LambdaQueryWrapperX<DeviceDO> wrapper = new LambdaQueryWrapperX<DeviceDO>()
                .likeIfPresent(DeviceDO::getDeviceMac, normalizeMac(query.getDeviceMac()))
                .likeIfPresent(DeviceDO::getDeviceSn, query.getDeviceSn())
                .likeIfPresent(DeviceDO::getDeviceName, query.getDeviceName())
                .likeIfPresent(DeviceDO::getProductName, query.getProductName())
                .eqIfPresent(DeviceDO::getDeviceType, query.getDeviceType())
                .eqIfPresent(DeviceDO::getDeviceSource, query.getDeviceSource())
                .eqIfPresent(DeviceDO::getProtocolVersion, query.getProtocolVersion())
                .eqIfPresent(DeviceDO::getHardwareVersion, query.getHardwareVersion())
                .eqIfPresent(DeviceDO::getFirmwareVersion, query.getFirmwareVersion())
                .eqIfPresent(DeviceDO::getActivationStatus, query.getActivationStatus())
                .eqIfPresent(DeviceDO::getLockStatus, query.getLockStatus())
                .eqIfPresent(DeviceDO::getPower, query.getPower())
                .eqIfPresent(DeviceDO::getTestStatus, query.getTestStatus())
                .eqIfPresent(DeviceDO::getOnlineStatus, query.getOnlineStatus())
                .eqIfPresent(DeviceDO::getStatus, query.getStatus())
                .likeIfPresent(DeviceDO::getTesterPhone, query.getTesterPhone())
                .likeIfPresent(DeviceDO::getInstallerPhone, query.getInstallerPhone())
                .betweenIfPresent(DeviceDO::getCreateTime, query.getCreateTime())
                .eq(DeviceDO::getDeleted, false)
                .orderByDesc(DeviceDO::getId);

        if (includeBindStatus) {
            wrapper.eqIfPresent(DeviceDO::getBindStatus, query.getBindStatus());
        }

        return wrapper;
    }


    default DeviceDO selectByDeviceMac(String deviceMac) {
        if (deviceMac == null || deviceMac.trim().isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getDeviceMac, normalizeMac(deviceMac))
                .eq(DeviceDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default int updateBindStatus(Long deviceId, Integer bindStatus, String updater) {
        if (deviceId == null || bindStatus == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getBindStatus, bindStatus)
                .set(DeviceDO::getUpdater, updater)
                .eq(DeviceDO::getId, deviceId)
                .eq(DeviceDO::getDeleted, false));
    }

    static String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
    }


}