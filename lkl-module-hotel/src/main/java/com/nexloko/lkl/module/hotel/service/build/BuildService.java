package com.nexloko.lkl.module.hotel.service.build;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildBatchCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 楼栋 Service 接口
 *
 * @author jack
 */
public interface BuildService {

    /**
     * 创建楼栋
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createBuild(@Valid BuildSaveReqVO createReqVO);

    /**
     * 批量创建楼栋
     *
     * @param batchReqVO 批量创建信息
     */
    void batchCreateBuild(@Valid BuildBatchCreateReqVO batchReqVO);

    /**
     * 更新楼栋
     *
     * @param updateReqVO 更新信息
     */
    void updateBuild(@Valid BuildSaveReqVO updateReqVO);

    /**
     * 删除楼栋
     *
     * @param id 楼栋 ID
     * @param storeId 门店 ID
     */
    void deleteBuild(Long id, Long storeId);

    /**
     * 批量删除楼栋
     *
     * @param ids 楼栋 ID 集合
     * @param storeId 门店 ID
     */
    void deleteBuildListByIds(List<Long> ids, Long storeId);

    /**
     * 获得楼栋
     *
     * @param id 楼栋 ID
     * @param storeId 门店 ID
     * @return 楼栋
     */
    BuildDO getBuild(Long id, Long storeId);

    /**
     * 获得楼栋分页
     *
     * @param pageReqVO 分页查询
     * @return 楼栋分页
     */
    PageResult<BuildDO> getBuildPage(BuildPageReqVO pageReqVO);

    /**
     * 获得当前门店楼栋列表
     *
     * @param storeId 门店 ID
     * @return 楼栋列表
     */
    List<BuildDO> getBuildList(Long storeId);

}