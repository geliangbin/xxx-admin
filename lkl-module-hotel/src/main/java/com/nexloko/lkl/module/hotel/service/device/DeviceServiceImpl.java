package com.nexloko.lkl.module.hotel.service.device;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.AppDeviceModelRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBindOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper.buildDeviceQueryWrapper;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.DEVICE_NOT_EXISTS;

/**
 * 设备管理 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class DeviceServiceImpl implements DeviceService {

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private DeviceModelMapper deviceModelMapper;


    @Override
    public Long createDevice(DeviceSaveReqVO createReqVO) {
        // 插入
        DeviceDO device = BeanUtils.toBean(createReqVO, DeviceDO.class);
        deviceMapper.insert(device);

        // 返回
        return device.getId();
    }

    @Override
    public void updateDevice(DeviceSaveReqVO updateReqVO) {
        // 校验存在
        validateDeviceExists(updateReqVO.getId());
        // 更新
        DeviceDO updateObj = BeanUtils.toBean(updateReqVO, DeviceDO.class);
        deviceMapper.updateById(updateObj);
    }

    @Override
    public void deleteDevice(Long id) {
        // 校验存在
        validateDeviceExists(id);
        // 删除
        deviceMapper.deleteById(id);
    }

    @Override
    public void deleteDeviceListByIds(List<Long> ids) {
        // 删除
        deviceMapper.deleteByIds(ids);
    }


    private void validateDeviceExists(Long id) {
        if (deviceMapper.selectById(id) == null) {
            throw exception(DEVICE_NOT_EXISTS);
        }
    }

    @Override
    public DeviceDO getDevice(Long id) {
        return deviceMapper.selectById(id);
    }

    @Override
    public PageResult<DeviceDO> getDevicePage(DevicePageReqVO pageReqVO) {
        return deviceMapper.selectPage(pageReqVO);
    }

    @Override
    public List<DeviceDO> getAvailableDeviceList(DevicePageReqVO pageReqVO) {
        return deviceMapper.selectAvailableList(pageReqVO);
    }

    @Override
    public DeviceBindOptionRespVO getDeviceBindOptionList(DevicePageReqVO pageReqVO) {
        DeviceBindOptionRespVO respVO = new DeviceBindOptionRespVO();

        // 1. 查询未绑定设备列表（未绑定）
        List<DeviceDO> availableDeviceList = deviceMapper.selectAvailableList(pageReqVO);
        List<DeviceRespVO> availableDevices = BeanUtils.toBean(availableDeviceList, DeviceRespVO.class);
        for (DeviceRespVO device : availableDevices) {
            device.setBindStatus(0);
        }

        // 2. 查询已绑定设备列表
        List<DeviceDO> fullBindedDeviceList = deviceMapper.selectBindedList(pageReqVO);

        List<DeviceRespVO> boundDevices = new ArrayList<>();
        for (DeviceDO device : fullBindedDeviceList) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());
            if (bind != null) {
                DeviceRespVO resp = BeanUtils.toBean(device, DeviceRespVO.class);
                resp.setBindStatus(1);
                resp.setBindLocation(buildLocationStr(bind));
                boundDevices.add(resp);
            }
        }

        respVO.setAvailableDevices(availableDevices);
        respVO.setBoundDevices(boundDevices);

        return respVO;
    }

    /**
     * 构建位置字符串：门店/楼栋/楼层/房间号
     */
    private String buildLocationStr(RoomDeviceBindDO bind) {
        if (bind == null) {
            return null;
        }

        StringBuilder location = new StringBuilder();

        // 1. 门店名称
        if (bind.getStoreId() != null) {
            StoreDO store = storeMapper.selectById(bind.getStoreId());
            if (store != null && StringUtils.hasText(store.getName())) {
                location.append(store.getName());
            }
        }

        // 2. 楼栋名称
        if (bind.getBuildId() != null) {
            BuildDO build = buildMapper.selectById(bind.getBuildId());
            if (build != null && StringUtils.hasText(build.getName())) {
                if (location.length() > 0) {
                    location.append("/");
                }
                location.append(build.getName());
            }
        }

        // 3. 楼层名称
        if (bind.getFloorId() != null) {
            FloorDO floor = floorMapper.selectById(bind.getFloorId());
            if (floor != null && StringUtils.hasText(floor.getName())) {
                if (location.length() > 0) {
                    location.append("/");
                }
                location.append(floor.getName());
            }
        }

        // 4. 房间号/名称
        if (bind.getRoomId() != null) {
            RoomDO room = roomMapper.selectById(bind.getRoomId());
            if (room != null) {
                String roomName = StringUtils.hasText(room.getNickNum()) ? room.getNickNum() : room.getNum();
                if (StringUtils.hasText(roomName)) {
                    if (location.length() > 0) {
                        location.append("/");
                    }
                    location.append(roomName);
                }
            }
        }

        return location.length() > 0 ? location.toString() : null;
    }

    @Override
    public AppDeviceModelRespVO getDeviceModelByMac(Long storeId, String deviceMac, Integer deviceType) {
        Long modelId = null;
        Long deviceId = null;
        String hardwareVersion = null;
        String protocolVersion = null;

        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceMac(storeId, deviceMac);
        if (bind != null) {
            deviceId = bind.getDeviceId();
            modelId = bind.getModelId();
        }

        if (modelId == null || hardwareVersion == null) {
            DeviceDO device = deviceMapper.selectByDeviceMac(deviceMac);
            if (device != null) {
                deviceId = device.getId();
                if (modelId == null) {
                    modelId = device.getModelId();
                }
                if (hardwareVersion == null) {
                    hardwareVersion = device.getHardwareVersion();
                }
                if (protocolVersion == null) {
                    protocolVersion = device.getProtocolVersion();
                }
            }
        }

        if (modelId == null) {
            return null;
        }

        DeviceModelDO deviceModel = deviceModelMapper.selectById(modelId);
        if (deviceModel == null) {
            return null;
        }

        return AppDeviceModelRespVO.builder()
                .deviceId(deviceId)
                .deviceMac(deviceMac)
                .productName(deviceModel.getProductName())
                .deviceType(deviceModel.getDeviceType())
                .modelId(deviceModel.getId())
                .protocolVersion(protocolVersion != null ? protocolVersion : deviceModel.getProtocolVersion())
                .hardwareVersion(hardwareVersion != null ? hardwareVersion : deviceModel.getHardwareVersion())
                .deviceLevel(deviceModel.getDeviceLevel())
                .parentRequired(deviceModel.getParentRequired())
                .roomBindable(deviceModel.getRoomBindable())
                .status(deviceModel.getStatus())
                .hardwareConfig(deviceModel.getHardwareConfig())
                .functionDesc(deviceModel.getFunctionDesc())
                .build();
    }


}