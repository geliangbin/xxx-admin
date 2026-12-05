package com.nexloko.lkl.module.hotel.dal.mysql.devicemodel;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo.DeviceModelPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 设备型号 Mapper。
 */
@Mapper
public interface DeviceModelMapper extends BaseMapperX<DeviceModelDO> {

    default PageResult<DeviceModelDO> selectPage(DeviceModelPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<DeviceModelDO>()
                .likeIfPresent(DeviceModelDO::getProductName, reqVO.getProductName())
                .eqIfPresent(DeviceModelDO::getDeviceType, reqVO.getDeviceType())
                .eqIfPresent(DeviceModelDO::getProtocolVersion, normalizeVersion(reqVO.getProtocolVersion()))
                .eqIfPresent(DeviceModelDO::getHardwareVersion, normalizeVersion(reqVO.getHardwareVersion()))
                .eqIfPresent(DeviceModelDO::getDeviceLevel, reqVO.getDeviceLevel())
                .eqIfPresent(DeviceModelDO::getParentRequired, reqVO.getParentRequired())
                .eqIfPresent(DeviceModelDO::getParentDeviceType, reqVO.getParentDeviceType())
                .eqIfPresent(DeviceModelDO::getRoomBindable, reqVO.getRoomBindable())
                .eqIfPresent(DeviceModelDO::getControlChannelDefault, reqVO.getControlChannelDefault())
                .eqIfPresent(DeviceModelDO::getHardwareConfig, reqVO.getHardwareConfig())
                .eqIfPresent(DeviceModelDO::getFunctionDesc, reqVO.getFunctionDesc())
                .eqIfPresent(DeviceModelDO::getStatus, reqVO.getStatus())
                .eqIfPresent(DeviceModelDO::getRemark, reqVO.getRemark())
                .eq(DeviceModelDO::getDeleted, false)
                .betweenIfPresent(DeviceModelDO::getCreateTime, reqVO.getCreateTime())
                .orderByAsc(DeviceModelDO::getDeviceType)
                .orderByAsc(DeviceModelDO::getHardwareVersion)
                .orderByDesc(DeviceModelDO::getId));
    }

    /**
     * 版本管理按“硬件型号”匹配主数据。
     *
     * <p>协议版本不参与匹配：同一硬件型号可以发布多个协议版本，
     * 但硬件型号本身必须先存在于 h_device_model 且处于启用状态。</p>
     */
    default List<DeviceModelDO> selectEnabledListByHardwareVersion(String hardwareVersion) {
        if (hardwareVersion == null || hardwareVersion.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        // 兼容生产/测试库中历史写入的 0x50 / 0X50；不使用模糊 LIKE，避免错误匹配 50/501。
        String normalized = normalizeVersion(hardwareVersion);
        return selectList(new LambdaQueryWrapperX<DeviceModelDO>()
                .in(DeviceModelDO::getHardwareVersion, normalized, "0x" + normalized, "0X" + normalized)
                .eq(DeviceModelDO::getStatus, 1)
                .eq(DeviceModelDO::getDeleted, false)
                .orderByDesc(DeviceModelDO::getId));
    }

    /**
     * 发布 release 前锁定同一硬件型号的主数据行。
     *
     * <p>用于串行化“旧 release -> test、新版本 -> release”的切换过程，避免并发发布时
     * 两个事务同时通过检查，最终产生多个 release。</p>
     */
    @Select("SELECT id FROM h_device_model " +
            "WHERE hardware_version IN (#{hardwareVersion}, CONCAT('0x', #{hardwareVersion}), " +
            "CONCAT('0X', #{hardwareVersion})) AND deleted = 0 FOR UPDATE")
    List<Long> selectIdsByHardwareVersionForUpdate(@Param("hardwareVersion") String hardwareVersion);

    /**
     * 绑定设备时使用的型号白名单查询。
     */
    default DeviceModelDO selectByTypeProtocolHardware(Integer deviceType, String protocolVersion, String hardwareVersion) {
        if (deviceType == null || protocolVersion == null || protocolVersion.trim().isEmpty()
                || hardwareVersion == null || hardwareVersion.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapperX<DeviceModelDO>()
                .eq(DeviceModelDO::getDeviceType, deviceType)
                .eq(DeviceModelDO::getProtocolVersion, normalizeVersion(protocolVersion))
                .eq(DeviceModelDO::getHardwareVersion, normalizeVersion(hardwareVersion))
                .eq(DeviceModelDO::getStatus, 1)
                .eq(DeviceModelDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    static String normalizeVersion(String value) {
        if (value == null) return null;
        String normalized = value.trim();
        if (normalized.regionMatches(true, 0, "0x", 0, 2)) normalized = normalized.substring(2);
        return normalized.toUpperCase(java.util.Locale.ROOT);
    }
}
