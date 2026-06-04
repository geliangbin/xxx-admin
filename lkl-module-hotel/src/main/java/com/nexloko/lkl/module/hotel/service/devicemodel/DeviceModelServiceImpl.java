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
        // 插入
        DeviceModelDO deviceModel = BeanUtils.toBean(createReqVO, DeviceModelDO.class);
        deviceModelMapper.insert(deviceModel);

        // 返回
        return deviceModel.getId();
    }

    @Override
    public void updateDeviceModel(DeviceModelSaveReqVO updateReqVO) {
        // 校验存在
        validateDeviceModelExists(updateReqVO.getId());
        // 更新
        DeviceModelDO updateObj = BeanUtils.toBean(updateReqVO, DeviceModelDO.class);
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