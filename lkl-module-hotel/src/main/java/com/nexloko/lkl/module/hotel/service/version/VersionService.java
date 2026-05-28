package com.nexloko.lkl.module.hotel.service.version;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 版本升级 Service 接口
 *
 * @author jack
 */
public interface VersionService {

    /**
     * 创建版本升级
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createVersion(@Valid VersionSaveReqVO createReqVO);

    /**
     * 更新版本升级
     *
     * @param updateReqVO 更新信息
     */
    void updateVersion(@Valid VersionSaveReqVO updateReqVO);

    /**
     * 删除版本升级
     *
     * @param id 编号
     */
    void deleteVersion(Long id);

    /**
    * 批量删除版本升级
    *
    * @param ids 编号
    */
    void deleteVersionListByIds(List<Long> ids);

    /**
     * 获得版本升级
     *
     * @param id 编号
     * @return 版本升级
     */
    VersionDO getVersion(Long id);

    /**
     * 获得版本升级分页
     *
     * @param pageReqVO 分页查询
     * @return 版本升级分页
     */
    PageResult<VersionDO> getVersionPage(VersionPageReqVO pageReqVO);

}