package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import cn.hutool.core.collection.CollUtil;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;

import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.diffList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 设备绑定历史记录 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class DeviceBindRecordServiceImpl implements DeviceBindRecordService {

    @Resource
    private DeviceBindRecordMapper deviceBindRecordMapper;

    @Override
    public Long createDeviceBindRecord(DeviceBindRecordSaveReqVO createReqVO) {
        // 插入
        DeviceBindRecordDO deviceBindRecord = BeanUtils.toBean(createReqVO, DeviceBindRecordDO.class);
        deviceBindRecordMapper.insert(deviceBindRecord);

        // 返回
        return deviceBindRecord.getId();
    }

    @Override
    public void updateDeviceBindRecord(DeviceBindRecordSaveReqVO updateReqVO) {
        // 校验存在
        validateDeviceBindRecordExists(updateReqVO.getId());
        // 更新
        DeviceBindRecordDO updateObj = BeanUtils.toBean(updateReqVO, DeviceBindRecordDO.class);
        deviceBindRecordMapper.updateById(updateObj);
    }

    @Override
    public void deleteDeviceBindRecord(Long id) {
        // 校验存在
        validateDeviceBindRecordExists(id);
        // 删除
        deviceBindRecordMapper.deleteById(id);
    }

    @Override
        public void deleteDeviceBindRecordListByIds(List<Long> ids) {
        // 删除
        deviceBindRecordMapper.deleteByIds(ids);
        }


    private void validateDeviceBindRecordExists(Long id) {
        if (deviceBindRecordMapper.selectById(id) == null) {
            throw exception(DEVICE_BIND_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public DeviceBindRecordDO getDeviceBindRecord(Long id) {
        return deviceBindRecordMapper.selectById(id);
    }

    @Override
    public PageResult<DeviceBindRecordDO> getDeviceBindRecordPage(DeviceBindRecordPageReqVO pageReqVO) {
        return deviceBindRecordMapper.selectPage(pageReqVO);
    }

}