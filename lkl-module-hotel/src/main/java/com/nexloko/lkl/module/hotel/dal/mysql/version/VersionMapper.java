package com.nexloko.lkl.module.hotel.dal.mysql.version;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

/** 产品统一固件/版本仓库 Mapper。 */
@Mapper
public interface VersionMapper extends BaseMapperX<VersionDO> {

    default PageResult<VersionDO> selectPage(VersionPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<VersionDO>()
                .eqIfPresent(VersionDO::getFileType, reqVO.getFileType())
                .eqIfPresent(VersionDO::getCategoryId, reqVO.getCategoryId())
                .eqIfPresent(VersionDO::getProductId, reqVO.getProductId())
                .eqIfPresent(VersionDO::getModelId, reqVO.getModelId())
                .eqIfPresent(VersionDO::getDeviceType, reqVO.getDeviceType())
                .likeIfPresent(VersionDO::getProductName, reqVO.getProductName())
                .likeIfPresent(VersionDO::getAlias, reqVO.getAlias())
                .eqIfPresent(VersionDO::getProtocol, reqVO.getProtocol())
                .eqIfPresent(VersionDO::getDeviceModel, reqVO.getDeviceModel())
                .likeIfPresent(VersionDO::getVersion, reqVO.getVersion())
                .eqIfPresent(VersionDO::getReleaseType, reqVO.getReleaseType())
                .likeIfPresent(VersionDO::getFileSize, reqVO.getFileSize())
                .likeIfPresent(VersionDO::getUrl, reqVO.getUrl())
                .likeIfPresent(VersionDO::getOriginal, reqVO.getOriginal())
                .likeIfPresent(VersionDO::getRemark, reqVO.getRemark())
                .betweenIfPresent(VersionDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(VersionDO::getStatus, reqVO.getStatus())
                .orderByDesc(VersionDO::getId));
    }

    /**
     * 新模型唯一性：同一文件类型 + 产品分类 + 产品 + 硬件型号 + 协议 + 硬件版本 + 固件版本只允许一条。
     */
    default VersionDO selectByUniqueCondition(Integer fileType, Long categoryId, Long productId, Long modelId,
                                               String protocol, String hardwareVersion, String version) {
        return selectOne(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getFileType, fileType)
                .eq(VersionDO::getCategoryId, categoryId)
                .eq(VersionDO::getProductId, productId)
                .eq(VersionDO::getModelId, modelId)
                .eq(VersionDO::getProtocol, protocol)
                .eq(VersionDO::getDeviceModel, hardwareVersion)
                .eq(VersionDO::getVersion, version)
                .last("LIMIT 1"));
    }

    /**
     * 兼容版本管理旧页面：未选择产品主数据时，继续使用原来的
     * fileType + deviceModel + protocol + version 唯一规则。
     */
    default VersionDO selectByLegacyUniqueCondition(Integer fileType, String deviceModel,
                                                     String protocol, String version) {
        return selectOne(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getFileType, fileType)
                .eq(VersionDO::getDeviceModel, deviceModel)
                .eq(VersionDO::getProtocol, protocol)
                .eq(VersionDO::getVersion, version)
                .last("LIMIT 1"));
    }

    /**
     * 将同一硬件型号下除当前版本之外的 release 版本统一降级为 test。
     *
     * <p>切换正式版本时由 Service 在同一事务内调用，前端无需先手工取消旧 release。</p>
     *
     * @param deviceModel 硬件型号
     * @param excludeId 当前正在发布的版本 ID；新增时可为 null
     * @return 实际被降级的记录数
     */
    default int demoteOtherReleaseVersions(String deviceModel, Long excludeId) {
        if (deviceModel == null || deviceModel.trim().isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<VersionDO> wrapper = new LambdaUpdateWrapper<VersionDO>()
                .eq(VersionDO::getDeviceModel, deviceModel)
                .eq(VersionDO::getReleaseType, "release")
                .eq(VersionDO::getDeleted, false);
        if (excludeId != null) {
            wrapper.ne(VersionDO::getId, excludeId);
        }
        VersionDO updateObj = new VersionDO();
        updateObj.setReleaseType("test");
        return update(updateObj, wrapper);
    }

    /** 启用的产品固件。 */
    default VersionDO selectEnabledById(Long id) {
        if (id == null) return null;
        return selectOne(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getId, id)
                .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                .eq(VersionDO::getStatus, 1)
                .last("LIMIT 1"));
    }

    /**
     * 设备 OTA 可选包。优先使用 modelId 精确匹配；如果历史数据尚未归类，则回退到协议+硬件型号匹配。
     */
    default List<VersionDO> selectCompatibleEnabledList(Long modelId, String protocol, String hardwareVersion) {
        if (modelId != null) {
            List<VersionDO> exact = selectList(new LambdaQueryWrapper<VersionDO>()
                    .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                    .eq(VersionDO::getStatus, 1)
                    .eq(VersionDO::getModelId, modelId)
                    .orderByDesc(VersionDO::getId));
            if (exact != null && !exact.isEmpty()) {
                return exact;
            }
        }
        if (protocol == null || protocol.trim().isEmpty() || hardwareVersion == null || hardwareVersion.trim().isEmpty()) {
            // 旧设备如果连协议/硬件版本都没有，不允许返回“所有固件”，避免误刷错误型号。
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                .eq(VersionDO::getStatus, 1)
                .eq(VersionDO::getProtocol, protocol)
                .eq(VersionDO::getDeviceModel, hardwareVersion)
                .orderByDesc(VersionDO::getId));
    }

    /**
     * 网关 OTA 候选包。
     *
     * <p>网关 F1/09 实际下发的是目标固件记录的 version.protocol，因此 protocol 是“目标值”，
     * 不能再拿设备当前 protocolVersion 去过滤目标包，否则 24 -> 25 这类跨协议版本升级永远查不到。
     * 兼容性只按 modelId 优先；历史设备无 modelId 时按 deviceType + hardwareVersion 兜底。</p>
     */
    default List<VersionDO> selectGatewayOtaEnabledList(Long modelId, Integer deviceType, String hardwareVersion) {
        if (modelId != null) {
            List<VersionDO> exact = selectList(new LambdaQueryWrapper<VersionDO>()
                    .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                    .eq(VersionDO::getStatus, 1)
                    .eq(VersionDO::getModelId, modelId)
                    .orderByDesc(VersionDO::getId));
            if (exact != null && !exact.isEmpty()) {
                return exact;
            }
        }
        if (deviceType == null || hardwareVersion == null || hardwareVersion.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                .eq(VersionDO::getStatus, 1)
                .eq(VersionDO::getDeviceType, deviceType)
                .eq(VersionDO::getDeviceModel, hardwareVersion)
                .orderByDesc(VersionDO::getId));
    }

    /** 兼容历史 lockFirmware/list。 */
    default List<VersionDO> selectEnabledListByDeviceModel(String deviceModel) {
        return selectList(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                .eq(VersionDO::getDeviceModel, deviceModel)
                .eq(VersionDO::getStatus, 1)
                .orderByDesc(VersionDO::getId));
    }

    /**
     * 根据硬件型号查询最新 release 版本的固件版本号
     *
     * @param deviceModel 硬件型号（已标准化，大写）
     * @return 最新 release 版本的 VersionDO，没有则返回 null
     */
    default VersionDO selectLatestReleaseByDeviceModel(String deviceModel) {
        if (deviceModel == null || deviceModel.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<VersionDO>()
                .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                .eq(VersionDO::getStatus, 1)
                .eq(VersionDO::getDeviceModel, deviceModel)
                .eq(VersionDO::getReleaseType, "release")
                .orderByDesc(VersionDO::getId)
                .last("LIMIT 1"));
    }

}
