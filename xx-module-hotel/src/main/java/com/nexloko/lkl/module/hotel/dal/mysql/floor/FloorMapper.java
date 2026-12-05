package com.nexloko.lkl.module.hotel.dal.mysql.floor;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 楼层 Mapper
 *
 * 说明：
 * h_floor 通常只存 build_id，不直接存 store_id。
 * 所以 store_id 隔离由 Service 层先查询当前门店下的 buildIds，
 * 然后 Mapper 层使用 build_id in (...) 过滤。
 */
@Mapper
public interface FloorMapper extends BaseMapperX<FloorDO> {


    /**
     * 根据门店ID + 楼栋ID查询楼层列表
     *
     * @param storeId 门店ID
     * @param buildId 楼栋ID
     * @return 楼层列表
     */
    default List<FloorDO> selectListByStoreIdAndBuildId(Long storeId, Long buildId) {
        return selectList(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .eq(FloorDO::getBuildId, buildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByAsc(FloorDO::getId));
    }


    /**
     * 楼层分页查询
     *
     * @param reqVO 当前查询参数
     * @param buildIds 当前门店下允许访问的楼栋 ID 集合
     */
    default PageResult<FloorDO> selectPage(FloorPageReqVO reqVO, Collection<Long> buildIds) {
        return selectPage(reqVO, new LambdaQueryWrapperX<FloorDO>()
                // 重点：这里通过 build_id 集合间接实现 store_id 隔离
                .inIfPresent(FloorDO::getBuildId, buildIds)

                // 页面楼栋筛选
                .eqIfPresent(FloorDO::getBuildId, reqVO.getBuildId())

                .eqIfPresent(FloorDO::getCode, reqVO.getCode())
                .eqIfPresent(FloorDO::getFloorNumber, reqVO.getFloorNumber())
                .eqIfPresent(FloorDO::getBitNumber, reqVO.getBitNumber())
                .likeIfPresent(FloorDO::getName, reqVO.getName())
                .eqIfPresent(FloorDO::getDescription, reqVO.getDescription())
                .eqIfPresent(FloorDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(FloorDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(FloorDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(FloorDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(FloorDO::getRemark, reqVO.getRemark())
                .orderByAsc(FloorDO::getBuildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByDesc(FloorDO::getId));
    }

    /**
     * 查询楼层列表
     *
     * 用于 /list 这种非分页接口。
     */
    default List<FloorDO> selectList(FloorPageReqVO reqVO, Collection<Long> buildIds) {
        return selectList(new LambdaQueryWrapperX<FloorDO>()
                .inIfPresent(FloorDO::getBuildId, buildIds)
                .eqIfPresent(FloorDO::getBuildId, reqVO.getBuildId())
                .eqIfPresent(FloorDO::getCode, reqVO.getCode())
                .eqIfPresent(FloorDO::getFloorNumber, reqVO.getFloorNumber())
                .eqIfPresent(FloorDO::getBitNumber, reqVO.getBitNumber())
                .likeIfPresent(FloorDO::getName, reqVO.getName())
                .eqIfPresent(FloorDO::getDescription, reqVO.getDescription())
                .eqIfPresent(FloorDO::getDelFlag, reqVO.getDelFlag())
                .orderByAsc(FloorDO::getBuildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByDesc(FloorDO::getId));
    }


    /**
     * 根据 ID + storeId 删除楼层
     *
     * 注意：
     * 这里不要只按 id 删除，必须带 storeId，避免误删其它门店数据。
     */
    default int deleteByIdAndStoreId(Long id, Long storeId) {
        return delete(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getId, id)
                .eq(FloorDO::getStoreId, storeId));
    }


    /**
     * 查询某个楼栋下楼层数量
     */
    default Long selectCountByBuildId(Long buildId) {
        return selectCount(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getBuildId, buildId));
    }

    /**
     * 查询多个楼栋下楼层数量
     */
    default Long selectCountByBuildIds(List<Long> buildIds) {
        return selectCount(new LambdaQueryWrapperX<FloorDO>()
                .inIfPresent(FloorDO::getBuildId, buildIds));
    }

    /**
     * 根据楼栋 ID 集合查询楼层列表
     */
    default List<FloorDO> selectListByBuildIds(Collection<Long> buildIds) {
        if (buildIds == null || buildIds.isEmpty()) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapperX<FloorDO>()
                .in(FloorDO::getBuildId, buildIds)
                .orderByAsc(FloorDO::getBuildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByDesc(FloorDO::getId));
    }

    /**
     * 根据单个楼栋查询楼层列表
     */
    default List<FloorDO> selectListByBuildId(Long buildId) {
        return selectList(new LambdaQueryWrapper<FloorDO>()
                .eq(FloorDO::getBuildId, buildId)
                .orderByAsc(FloorDO::getFloorNumber));
    }

    /**
     * 分页查询楼层
     */
    default PageResult<FloorDO> selectPage(FloorPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(FloorDO::getBuildId, reqVO.getBuildId())
                .eqIfPresent(FloorDO::getCode, reqVO.getCode())
                .eqIfPresent(FloorDO::getFloorNumber, reqVO.getFloorNumber())
                .likeIfPresent(FloorDO::getName, reqVO.getName())
                .orderByAsc(FloorDO::getBuildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByDesc(FloorDO::getId));
    }

    /**
     * 导出查询楼层列表
     */
    default List<FloorDO> selectList(FloorPageReqVO reqVO) {
        return selectList(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(FloorDO::getBuildId, reqVO.getBuildId())
                .eqIfPresent(FloorDO::getCode, reqVO.getCode())
                .eqIfPresent(FloorDO::getFloorNumber, reqVO.getFloorNumber())
                .likeIfPresent(FloorDO::getName, reqVO.getName())
                .orderByAsc(FloorDO::getBuildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByDesc(FloorDO::getId));
    }

    /**
     * 根据 ID + storeId 查询楼层
     */
    default FloorDO selectByIdAndStoreId(Long id, Long storeId) {
        return selectOne(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getId, id)
                .eq(FloorDO::getStoreId, storeId)
                .last("LIMIT 1"));
    }

    /**
     * 查询同楼栋下是否存在相同楼层号
     */
    default FloorDO selectByStoreIdAndBuildIdAndFloorNumber(Long storeId, Long buildId, Integer floorNumber) {
        return selectOne(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .eq(FloorDO::getBuildId, buildId)
                .eq(FloorDO::getFloorNumber, floorNumber)
                .last("LIMIT 1"));
    }

    /**
     * 修改时查询是否存在重复楼层号
     */
    default FloorDO selectDuplicateForUpdate(Long storeId, Long buildId, Integer floorNumber, Long excludeId) {
        return selectOne(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .eq(FloorDO::getBuildId, buildId)
                .eq(FloorDO::getFloorNumber, floorNumber)
                .ne(FloorDO::getId, excludeId)
                .last("LIMIT 1"));
    }

    /**
     * 批量添加前查询已存在楼层
     */
    default List<FloorDO> selectExistingFloors(Long storeId, Long buildId, Collection<Integer> floorNumbers) {
        if (floorNumbers == null || floorNumbers.isEmpty()) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .eq(FloorDO::getBuildId, buildId)
                .in(FloorDO::getFloorNumber, floorNumbers)
                .orderByAsc(FloorDO::getFloorNumber));
    }

    /**
     * 查询指定门店下指定 ID 集合的楼层数量
     */
    default Long selectCountByIdsAndStoreId(Collection<Long> ids, Long storeId) {
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }

        return selectCount(new LambdaQueryWrapperX<FloorDO>()
                .in(FloorDO::getId, ids)
                .eq(FloorDO::getStoreId, storeId));
    }


    /**
     * 根据门店 ID + 楼栋 ID 查询楼层数量
     *
     * 用于删除单个楼栋前校验：
     * 当前门店下，如果该楼栋还有楼层，则不允许删除楼栋。
     *
     * @param storeId 门店 ID
     * @param buildId 楼栋 ID
     * @return 楼层数量
     */
    default Long selectCountByStoreIdAndBuildId(Long storeId, Long buildId) {
        return selectCount(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .eq(FloorDO::getBuildId, buildId));
    }

    /**
     * 根据门店 ID + 楼栋 ID 集合查询楼层数量
     *
     * 用于批量删除楼栋前校验：
     * 当前门店下，如果这些楼栋中任意一个楼栋存在楼层，则不允许批量删除。
     *
     * @param storeId 门店 ID
     * @param buildIds 楼栋 ID 集合
     * @return 楼层数量
     */
    default Long selectCountByStoreIdAndBuildIds(Long storeId, List<Long> buildIds) {
        if (CollUtil.isEmpty(buildIds)) {
            return 0L;
        }

        return selectCount(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .in(FloorDO::getBuildId, buildIds));
    }

}