package com.nexloko.lkl.module.hotel.dal.mysql.advertise;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertisePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.advertise.AdvertiseDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 广告管理 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface AdvertiseMapper extends BaseMapperX<AdvertiseDO> {

    default PageResult<AdvertiseDO> selectPage(AdvertisePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<AdvertiseDO>()
                .eqIfPresent(AdvertiseDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(AdvertiseDO::getTitle, reqVO.getTitle())
                .eqIfPresent(AdvertiseDO::getType, reqVO.getType())
                .eqIfPresent(AdvertiseDO::getImageUrl, reqVO.getImageUrl())
                .eqIfPresent(AdvertiseDO::getImagePath, reqVO.getImagePath())
                .orderByDesc(AdvertiseDO::getId));
    }

    /**
     * 根据门店 ID 查询广告列表
     *
     * @param storeId 门店 ID
     * @return 广告列表
     */
    default List<AdvertiseDO> selectListByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapperX<AdvertiseDO>()
                .eq(AdvertiseDO::getStoreId, storeId)
                .orderByDesc(AdvertiseDO::getCreateTime));
    }


    /**
     * 统计当前门店已维护的有效酒店图片数量。
     *
     * <p>用于新增图片前校验是否超过 h_store.hotel_image_limit 配置。</p>
     */
    default Long countValidByStoreId(Long storeId) {
        if (storeId == null) {
            return 0L;
        }
        return selectCount(new LambdaQueryWrapperX<AdvertiseDO>()
                .eq(AdvertiseDO::getStoreId, storeId));
    }

    /**
     * 根据广告 ID + 门店 ID 查询广告
     *
     * @param id 广告 ID
     * @param storeId 门店 ID
     * @return 广告信息
     */
    default AdvertiseDO selectByIdAndStoreId(Long id, Long storeId) {
        return selectOne(new LambdaQueryWrapperX<AdvertiseDO>()
                .eq(AdvertiseDO::getId, id)
                .eq(AdvertiseDO::getStoreId, storeId));
    }

    /**
     * 根据广告 ID + 门店 ID 逻辑删除广告
     *
     * 重点：
     * 1. 必须显式 set deleted = true
     * 2. 必须显式 set updateTime
     * 3. 必须显式 set updater
     * 4. WHERE 条件必须包含 id + storeId
     *
     * 期望 SQL：
     *
     * UPDATE h_advertise
     * SET deleted = ?,
     *     update_time = ?,
     *     updater = ?
     * WHERE deleted = 0
     *   AND id = ?
     *   AND store_id = ?
     *   AND tenant_id = ?
     */
    default int logicDeleteByIdAndStoreId(Long id, Long storeId) {
        return update(null, new LambdaUpdateWrapper<AdvertiseDO>()
                .set(AdvertiseDO::getDeleted, true)
                .set(AdvertiseDO::getUpdateTime, LocalDateTime.now())
                .set(AdvertiseDO::getUpdater, SecurityFrameworkUtils.getLoginUsername())
                .eq(AdvertiseDO::getId, id)
                .eq(AdvertiseDO::getStoreId, storeId));
    }



}