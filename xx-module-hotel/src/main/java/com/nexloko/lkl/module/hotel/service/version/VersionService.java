package com.nexloko.lkl.module.hotel.service.version;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionHardwareMatchRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionProductOptionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.VersionSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;

import javax.validation.Valid;
import java.util.List;

/** 产品统一固件/版本仓库 Service。 */
public interface VersionService {
    Long createVersion(@Valid VersionSaveReqVO createReqVO);
    void updateVersion(@Valid VersionSaveReqVO updateReqVO);
    void deleteVersion(Long id);
    void deleteVersionListByIds(List<Long> ids);
    VersionDO getVersion(Long id);
    PageResult<VersionDO> getVersionPage(VersionPageReqVO pageReqVO);
    List<VersionDO> getEnabledVersionListByDeviceModel(String deviceModel);

    /** 按硬件型号从 h_device_model 匹配产品。协议版本不参与匹配。 */
    VersionHardwareMatchRespVO matchHardwareModel(String deviceModel);

    /** 版本表单允许选择的合法产品/型号组合。 */
    List<VersionProductOptionRespVO> getProductOptions();

        /**
     * 根据硬件型号查询最新 release 固件版本号
     *
     * @param deviceModel 硬件型号
     * @return 最新 release 版本的 version 值，没有则返回 null
     */
    String getLatestReleaseVersionByDeviceModel(String deviceModel);
}
