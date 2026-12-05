package com.nexloko.lkl.module.hotel.dal.mysql.build;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.service.writecard.dto.BuildFloorIndexDTO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 楼栋 Mapper
 *
 * 重点：
 * 1. 分页、列表必须按 store_id 过滤
 * 2. 详情、修改、删除必须使用 id + store_id
 * 3. 禁止只按 id 修改或删除，避免跨门店操作
 *
 * @author jack
 */
@Mapper
public interface BuildMapper extends BaseMapperX<BuildDO> {



    /**
     * 分页查询楼栋
     */
    default PageResult<BuildDO> selectPage(BuildPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<BuildDO>()
                .eqIfPresent(BuildDO::getStoreId, reqVO.getStoreId())
                .likeIfPresent(BuildDO::getName, reqVO.getName())
                .eqIfPresent(BuildDO::getCode, reqVO.getCode())
                .eqIfPresent(BuildDO::getBitNumber, reqVO.getBitNumber())
                .eqIfPresent(BuildDO::getDescription, reqVO.getDescription())
                .eqIfPresent(BuildDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(BuildDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(BuildDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(BuildDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(BuildDO::getRemark, reqVO.getRemark())
                .orderByDesc(BuildDO::getId));
    }

    /**
     * 根据门店 ID + 楼栋名称查询
     *
     * 注意：
     * 这里必须使用 eq，不要使用 eqIfPresent。
     * 因为 storeId 是门店隔离字段，不允许为空后变成全局查询。
     */
    default BuildDO selectByStoreIdAndName(Long storeId, String name) {
        return selectOne(new LambdaQueryWrapperX<BuildDO>()
                .eq(BuildDO::getStoreId, storeId)
                .eq(BuildDO::getName, name)
                .last("LIMIT 1"));
    }

    /**
     * 根据门店 ID 查询楼栋列表
     */
    default List<BuildDO> selectListByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapperX<BuildDO>()
                .eq(BuildDO::getStoreId, storeId)
                .orderByAsc(BuildDO::getId));
    }

    /**
     * 根据楼栋 ID + 门店 ID 查询楼栋详情
     *
     * 最终 SQL 应该包含：
     * WHERE id = ?
     *   AND store_id = ?
     *   AND deleted = 0
     *   AND tenant_id = ?
     */
    default BuildDO selectByIdAndStoreId(Long id, Long storeId) {
        return selectOne(new LambdaQueryWrapperX<BuildDO>()
                .eq(BuildDO::getId, id)
                .eq(BuildDO::getStoreId, storeId)
                .last("LIMIT 1"));
    }

    /**
     * 根据楼栋 ID 集合 + 门店 ID 查询楼栋列表
     *
     * 用于批量删除前校验，确保所有楼栋都属于当前门店。
     */
    default List<BuildDO> selectListByIdsAndStoreId(Collection<Long> ids, Long storeId) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapperX<BuildDO>()
                .in(BuildDO::getId, ids)
                .eq(BuildDO::getStoreId, storeId));
    }

    /**
     * 根据楼栋 ID + 门店 ID 修改楼栋
     *
     * 注意：
     * 修改时不建议更新 store_id 本身。
     * store_id 只作为 WHERE 条件，用来保证当前操作只能修改当前门店的数据。
     *
     * 最终 SQL 应该包含：
     * UPDATE h_build
     * SET name = ?, code = ?, ...
     * WHERE id = ?
     *   AND store_id = ?
     *   AND deleted = 0
     *   AND tenant_id = ?
     */
    default int updateByIdAndStoreId(BuildDO updateObj, Long storeId) {
        return update(updateObj, new LambdaUpdateWrapper<BuildDO>()
                .eq(BuildDO::getId, updateObj.getId())
                .eq(BuildDO::getStoreId, storeId));
    }

    /**
     * 根据楼栋 ID + 门店 ID 逻辑删除楼栋
     *
     * 最终 SQL 应该包含：
     * UPDATE h_build
     * SET deleted = 1, update_time = ?, updater = ?
     * WHERE id = ?
     *   AND store_id = ?
     *   AND deleted = 0
     *   AND tenant_id = ?
     */
    default int deleteByIdAndStoreId(Long id, Long storeId) {
        return update(null, new LambdaUpdateWrapper<BuildDO>()
                .set(BuildDO::getDeleted, 1)
                .eq(BuildDO::getId, id)
                .eq(BuildDO::getStoreId, storeId));
    }

    /**
     * 根据楼栋 ID 集合 + 门店 ID 批量逻辑删除楼栋
     *
     * 最终 SQL 应该包含：
     * UPDATE h_build
     * SET deleted = 1, update_time = ?, updater = ?
     * WHERE id IN (...)
     *   AND store_id = ?
     *   AND deleted = 0
     *   AND tenant_id = ?
     */
    default int deleteByIdsAndStoreId(Collection<Long> ids, Long storeId) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }

        BuildDO updateObj = new BuildDO();
        updateObj.setDeleted(Boolean.TRUE);

        return update(updateObj, new LambdaUpdateWrapper<BuildDO>()
                .in(BuildDO::getId, ids)
                .eq(BuildDO::getStoreId, storeId));
    }

    /**
     * 根据酒店 / 门店 ID + 楼栋编码查询楼栋楼层索引
     */
    default List<BuildFloorIndexDTO> selectBuildFloorIndexRows(Long storeId, String buildCode) {
        return selectJoinList(BuildFloorIndexDTO.class,
                new MPJLambdaWrapper<BuildDO>()
                        .selectAs(BuildDO::getId, BuildFloorIndexDTO::getBuildId)
                        .selectAs(BuildDO::getCode, BuildFloorIndexDTO::getBuildCode)
                        .selectAs(FloorDO::getId, BuildFloorIndexDTO::getFloorId)
                        .selectAs(FloorDO::getFloorNumber, BuildFloorIndexDTO::getFloorNumber)
                        .leftJoin(FloorDO.class, FloorDO::getBuildId, BuildDO::getId)
                        .eq(BuildDO::getStoreId, storeId)
                        .eq(BuildDO::getCode, buildCode)
                        .orderByAsc(BuildDO::getCode)
                        .orderByAsc(FloorDO::getFloorNumber));
    }

    /**
     * 根据门店 ID + 楼栋编码查询楼栋列表
     */
    default List<BuildDO> selectListByStoreIdAndCode(Long storeId, String code) {
        return selectList(new LambdaQueryWrapper<BuildDO>()
                .eq(BuildDO::getStoreId, storeId)
                .eq(BuildDO::getCode, code)
                .orderByAsc(BuildDO::getCode));
    }


}