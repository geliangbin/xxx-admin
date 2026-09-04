package com.nexloko.lkl.module.hotel.service.version;

import com.nexloko.lkl.framework.common.pojo.PageResult;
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

    /** 版本表单允许选择的合法产品/型号组合。 */
    List<VersionProductOptionRespVO> getProductOptions();
}
