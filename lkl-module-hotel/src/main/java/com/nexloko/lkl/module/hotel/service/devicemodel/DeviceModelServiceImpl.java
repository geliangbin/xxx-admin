package com.nexloko.lkl.module.hotel.service.devicemodel;

import cn.hutool.core.collection.CollUtil;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;

import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.diffList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 设备型号 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class DeviceModelServiceImpl implements DeviceModelService {

    @Resource
    private DeviceModelMapper deviceModelMapper;

    @Override
    public Long createDeviceModel(DeviceModelSaveReqVO createReqVO) {
        DeviceModelDO deviceModel = BeanUtils.toBean(createReqVO, DeviceModelDO.class);
        normalizeAndFillModelDefaults(deviceModel);
        deviceModelMapper.insert(deviceModel);
        return deviceModel.getId();
    }

    @Override
    public void updateDeviceModel(DeviceModelSaveReqVO updateReqVO) {
        // 校验存在
        validateDeviceModelExists(updateReqVO.getId());
        DeviceModelDO updateObj = BeanUtils.toBean(updateReqVO, DeviceModelDO.class);
        normalizeAndFillModelDefaults(updateObj);
        deviceModelMapper.updateById(updateObj);
    }

    @Override
    public void deleteDeviceModel(Long id) {
        // 校验存在
        validateDeviceModelExists(id);
        // 删除
        deviceModelMapper.deleteById(id);
    }

    @Override
        public void deleteDeviceModelListByIds(List<Long> ids) {
        // 删除
        deviceModelMapper.deleteByIds(ids);
        }

    /**
     * 规范化设备型号字段，并根据设备类型自动填充主从关系默认值。
     *
     * 规则：
     * 1. 网关(deviceType=7) 是主设备；
     * 2. 门锁、取电、门禁、梯禁等房间内设备是子设备，必须先绑定网关；
     * 3. 发卡器(deviceType=6) 是独立设备，不允许绑定房间；
     * 4. 协议版本、硬件版本统一去掉 0x 前缀并转大写，避免 0x20/20、0xa1/A1 重复。
     */
    private void normalizeAndFillModelDefaults(DeviceModelDO model) {
        if (model == null) {
            return;
        }

        model.setProtocolVersion(normalizeVersion(model.getProtocolVersion()));
        model.setHardwareVersion(normalizeVersion(model.getHardwareVersion()));

        Integer deviceType = model.getDeviceType();

        // 7 = 网关：主设备，可以绑定房间，不需要父设备。
        if (Integer.valueOf(7).equals(deviceType)) {
            if (model.getDeviceLevel() == null) {
                model.setDeviceLevel(1);
            }
            if (model.getParentRequired() == null) {
                model.setParentRequired(0);
            }
            if (model.getParentDeviceType() == null) {
                model.setParentDeviceType(null);
            }
            if (model.getRoomBindable() == null) {
                model.setRoomBindable(1);
            }
            if (model.getControlChannelDefault() == null || model.getControlChannelDefault().trim().isEmpty()) {
                model.setControlChannelDefault("SELF_GATEWAY");
            }
            return;
        }

        // 6 = 发卡器：独立设备，不参与房间绑定。
        if (Integer.valueOf(6).equals(deviceType)) {
            if (model.getDeviceLevel() == null) {
                model.setDeviceLevel(3);
            }
            if (model.getParentRequired() == null) {
                model.setParentRequired(0);
            }
            if (model.getParentDeviceType() == null) {
                model.setParentDeviceType(null);
            }
            if (model.getRoomBindable() == null) {
                model.setRoomBindable(0);
            }
            if (model.getControlChannelDefault() == null || model.getControlChannelDefault().trim().isEmpty()) {
                model.setControlChannelDefault("MANUAL");
            }
            return;
        }

        // 其它房间设备默认作为子设备：门锁、取电开关、门锁模块、门禁、梯禁等。
        if (model.getDeviceLevel() == null) {
            model.setDeviceLevel(2);
        }
        if (model.getParentRequired() == null) {
            model.setParentRequired(1);
        }
        if (model.getParentDeviceType() == null) {
            model.setParentDeviceType(7);
        }
        if (model.getRoomBindable() == null) {
            model.setRoomBindable(1);
        }
        if (model.getControlChannelDefault() == null || model.getControlChannelDefault().trim().isEmpty()) {
            model.setControlChannelDefault("SELF_GATEWAY");
        }
    }

    private String normalizeVersion(String value) {
        if (value == null) {
            return null;
        }
        return value.trim().replace("0x", "").replace("0X", "").toUpperCase(Locale.ROOT);
    }


    private void validateDeviceModelExists(Long id) {
        if (deviceModelMapper.selectById(id) == null) {
            throw exception(DEVICE_MODEL_NOT_EXISTS);
        }
    }

    @Override
    public DeviceModelDO getDeviceModel(Long id) {
        return deviceModelMapper.selectById(id);
    }

    @Override
    public PageResult<DeviceModelDO> getDeviceModelPage(DeviceModelPageReqVO pageReqVO) {
        return deviceModelMapper.selectPage(pageReqVO);
    }

}