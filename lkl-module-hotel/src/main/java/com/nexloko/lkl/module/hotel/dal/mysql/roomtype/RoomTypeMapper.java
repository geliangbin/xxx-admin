package com.nexloko.lkl.module.hotel.dal.mysql.roomtype;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 房型 Mapper
 *
 * 所有与业务操作相关的查询，都尽量带上 storeId。
 */
@Mapper
public interface RoomTypeMapper extends BaseMapperX<RoomTypeDO> {

    /**
     * 分页查询房型
     */
    default PageResult<RoomTypeDO> selectPage(RoomTypePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, reqVO.getStoreId())
                .likeIfPresent(RoomTypeDO::getName, reqVO.getName())
                .eqIfPresent(RoomTypeDO::getCode, reqVO.getCode())
                .eqIfPresent(RoomTypeDO::getBedCount, reqVO.getBedCount())
                .eqIfPresent(RoomTypeDO::getArea, reqVO.getArea())
                .eqIfPresent(RoomTypeDO::getMaxPeople, reqVO.getMaxPeople())
                .eqIfPresent(RoomTypeDO::getDescription, reqVO.getDescription())
                .betweenIfPresent(RoomTypeDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(RoomTypeDO::getRemark, reqVO.getRemark())
                .orderByDesc(RoomTypeDO::getId));
    }

    /**
     * 根据 id + storeId 查询房型
     */
    default RoomTypeDO selectByIdAndStoreId(Long id, Long storeId) {
        return selectOne(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getId, id)
                .eq(RoomTypeDO::getStoreId, storeId)
                .last("LIMIT 1"));
    }

    /**
     * 根据门店 + 名称查询房型
     *
     * 如果你希望房型名称全系统唯一，可以去掉 storeId 条件。
     * 但酒店业务里更常见的是：同一个门店内唯一。
     */
    default RoomTypeDO selectByStoreIdAndName(Long storeId, String name) {
        return selectOne(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, storeId)
                .eq(RoomTypeDO::getName, name)
                .last("LIMIT 1"));
    }

    /**
     * 根据门店 + 编码查询房型
     *
     * 如果你希望房型编码全系统唯一，可以去掉 storeId 条件。
     * 但为了避免不同门店互相影响，这里默认按门店内唯一处理。
     */
    default RoomTypeDO selectByStoreIdAndCode(Long storeId, String code) {
        return selectOne(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, storeId)
                .eq(RoomTypeDO::getCode, code)
                .last("LIMIT 1"));
    }

    /**
     * 根据门店ID查询房型列表
     */
    default List<RoomTypeDO> selectListByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, storeId)
                .orderByDesc(RoomTypeDO::getId));
    }

    /**
     * 根据 ids + storeId 查询房型列表
     */
    default List<RoomTypeDO> selectListByIdsAndStoreId(List<Long> ids, Long storeId) {
        return selectList(new LambdaQueryWrapperX<RoomTypeDO>()
                .in(RoomTypeDO::getId, ids)
                .eq(RoomTypeDO::getStoreId, storeId));
    }

    /**
     * 根据 id + storeId 修改房型
     */
    default int updateByIdAndStoreId(RoomTypeDO updateObj) {
        if (updateObj == null) {
            return 0;
        }

        Long id = updateObj.getId();
        Long storeId = updateObj.getStoreId();

        if (id == null || storeId == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomTypeDO>()
                // 更新字段：不要更新 store_id
                .set(RoomTypeDO::getName, updateObj.getName())
                .set(RoomTypeDO::getRoomType, updateObj.getRoomType())
                // 编码仅创建时生成，修改不允许覆盖。
                .set(RoomTypeDO::getBedCount, updateObj.getBedCount())
                .set(RoomTypeDO::getArea, updateObj.getArea())
                .set(RoomTypeDO::getMaxPeople, updateObj.getMaxPeople())
                .set(RoomTypeDO::getDescription, updateObj.getDescription())
                .set(RoomTypeDO::getRemark, updateObj.getRemark())
                .set(RoomTypeDO::getUpdateTime, LocalDateTime.now())
                .set(RoomTypeDO::getUpdater, updateObj.getUpdater())

                // 条件：必须 id + storeId
                .eq(RoomTypeDO::getId, id)
                .eq(RoomTypeDO::getStoreId, storeId));
    }

    /**
     * 根据 id + storeId 删除房型
     *
     * 如果 RoomTypeDO 配置了 MyBatis-Plus 逻辑删除，这里会走逻辑删除。
     */
    default int deleteByIdAndStoreId(Long id, Long storeId) {
        return delete(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getId, id)
                .eq(RoomTypeDO::getStoreId, storeId));
    }

    /**
     * 根据 ids + storeId 批量删除房型
     */
    default int deleteByIdsAndStoreId(List<Long> ids, Long storeId) {
        return delete(new LambdaQueryWrapperX<RoomTypeDO>()
                .in(RoomTypeDO::getId, ids)
                .eq(RoomTypeDO::getStoreId, storeId));
    }

}