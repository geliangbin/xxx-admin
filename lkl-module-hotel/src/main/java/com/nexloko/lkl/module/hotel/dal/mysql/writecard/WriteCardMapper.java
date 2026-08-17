package com.nexloko.lkl.module.hotel.dal.mysql.writecard;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.WriteCardListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.WriteCardPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 酒店写卡器 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface WriteCardMapper extends BaseMapperX<WriteCardDO> {


    /**
     * 根据当前门店 ID + 发卡器 MAC 查询写卡器列表
     *
     * 说明：
     * 这里只查当前门店，不查全局。
     */
    default List<WriteCardDO> selectListByStoreIdAndDeviceMac(Long storeId, String deviceMac) {
        return selectList(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeviceMac, deviceMac)
                .eq(WriteCardDO::getDeleted, false)
                .orderByDesc(WriteCardDO::getId));
    }

    /**
     * 根据当前门店 ID 查询写卡器列表
     *
     * 说明：
     * 这里只查当前门店，不查全局。
     */
    default List<WriteCardDO> selectListByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeleted, false)
                .orderByDesc(WriteCardDO::getId));
    }

    /**
     * 根据 ID + 门店 ID 更新写卡器
     *
     * 说明：
     * 更新时必须带 storeId，防止误更新其它门店数据。
     */
    default int updateByIdAndStoreId(Long id, Long storeId, WriteCardDO updateObj) {
        return update(updateObj, new LambdaUpdateWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, id)
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeleted, false));
    }

    /**
     * 分页查询
     */
    default PageResult<WriteCardDO> selectPage(WriteCardPageReqVO reqVO) {
        LambdaQueryWrapperX<WriteCardDO> queryWrapper = new LambdaQueryWrapperX<WriteCardDO>()
                // 数值类型一般还是精确匹配
                .eqIfPresent(WriteCardDO::getStoreId, reqVO.getStoreId())
                // 字符串类型改为模糊查询
                .likeIfPresent(WriteCardDO::getDeviceMac, reqVO.getDeviceMac())
                .likeIfPresent(WriteCardDO::getHardwareVersion, reqVO.getHardwareVersion())
                .likeIfPresent(WriteCardDO::getSoftwareVersion, reqVO.getSoftwareVersion());

        // 按天查询更新时间
        if (reqVO.getUpdateTime() != null) {
            LocalDateTime startTime = reqVO.getUpdateTime().atStartOfDay();
            LocalDateTime endTime = reqVO.getUpdateTime().plusDays(1).atStartOfDay();
            queryWrapper.ge(WriteCardDO::getUpdateTime, startTime)
                    .lt(WriteCardDO::getUpdateTime, endTime);
        }

        queryWrapper.orderByDesc(WriteCardDO::getId);
        return selectPage(reqVO, queryWrapper);
    }

    /**
     * 根据发卡器 MAC 查询一条数据
     * 现在业务改为：deviceMac 全局唯一
     */
    default WriteCardDO selectByDeviceMac(String deviceMac) {
        return selectOne(new LambdaQueryWrapperX<WriteCardDO>()
                .eq(WriteCardDO::getDeviceMac, deviceMac)
                .last("LIMIT 1"));
    }

    /**
     * 批量查询数量（用于批量删除前校验）
     */
    default Long selectCountByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }
        return selectCount(new LambdaQueryWrapperX<WriteCardDO>()
                .in(WriteCardDO::getId, ids));
    }


    default int refreshUpdateTimeByDeviceMac(String deviceMac, LocalDateTime updateTime) {
        WriteCardDO updateObj = new WriteCardDO();
        updateObj.setUpdateTime(updateTime);

        return update(updateObj, new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }


    /**
     * 根据发卡器 MAC 更新时间
     * <p>
     * 原 SQL：
     * update h_write_card set updateTime = now() where deviceMac = #{deviceMac}
     *
     * @param deviceMac  发卡器 MAC
     * @param updateTime 更新时间
     * @return 更新条数
     */
    default int updateUpdateTimeByDeviceMac(String deviceMac, LocalDateTime updateTime) {
        return update(null, new LambdaUpdateWrapper<WriteCardDO>()
                .eq(WriteCardDO::getDeviceMac, deviceMac)
                .set(WriteCardDO::getUpdateTime, updateTime));
    }


    /**
     * 根据设备 MAC 更新时间
     * <p>
     * 等价旧 SQL：
     * update h_write_card set updateTime = now() where deviceMac = #{deviceMac}
     *
     * @param deviceMac  设备 MAC
     * @param updateTime 更新时间
     * @return 影响行数
     */
    default int updateTimeByDeviceMac(String deviceMac, LocalDateTime updateTime) {
        return update(null, new LambdaUpdateWrapper<WriteCardDO>()
                .set(WriteCardDO::getUpdateTime, updateTime)
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }



    /**
     * 查询写卡器列表
     */
    default List<WriteCardDO> selectList(WriteCardListReqVO reqVO) {
        return selectList(new LambdaQueryWrapper<WriteCardDO>()
                .eq(reqVO.getStoreId() != null, WriteCardDO::getStoreId, reqVO.getStoreId())
                .eq(StrUtil.isNotBlank(reqVO.getDeviceMac()), WriteCardDO::getDeviceMac, reqVO.getDeviceMac())
                .eq(StrUtil.isNotBlank(reqVO.getHardwareVersion()), WriteCardDO::getHardwareVersion, reqVO.getHardwareVersion())
                .eq(StrUtil.isNotBlank(reqVO.getSoftwareVersion()), WriteCardDO::getSoftwareVersion, reqVO.getSoftwareVersion())
                .eq(reqVO.getUpdateTime() != null, WriteCardDO::getUpdateTime, reqVO.getUpdateTime())
                .orderByDesc(WriteCardDO::getUpdateTime));
    }


    /**
     * 根据 ID + 门店 ID 查询写卡器
     *
     * 作用：
     * 1. 防止只通过 id 查询到其他门店的数据
     * 2. 用于详情、修改前校验、删除前校验
     */
    default WriteCardDO selectByIdAndStoreId(Long id, Long storeId) {
        return selectOne(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, id)
                .eq(WriteCardDO::getStoreId, storeId));
    }

    /**
     * 根据 ID + 门店 ID 修改写卡器
     *
     * 注意：
     * 这里不要使用 updateById，因为 updateById 只会按 id 更新。
     */
    default int updateByIdAndStoreId(WriteCardDO updateObj, Long id, Long storeId) {
        return update(updateObj, new LambdaUpdateWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, id)
                .eq(WriteCardDO::getStoreId, storeId));
    }

    /**
     * 根据 ID + 门店 ID 删除写卡器
     *
     * 注意：
     * 这里不要使用 deleteById，因为 deleteById 只会按 id 删除。
     */
    default int deleteByIdAndStoreId(Long id, Long storeId) {
        return delete(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, id)
                .eq(WriteCardDO::getStoreId, storeId));
    }


    /**
     * 根据门店ID + 写卡器 MAC 查询数量
     *
     * 生成 SQL 类似：
     *
     * SELECT COUNT(*)
     * FROM h_write_card
     * WHERE deleted = 0
     *   AND store_id = ?
     *   AND deviceMac = ?
     *   AND tenant_id = ?
     *
     * @param storeId 门店ID
     * @param deviceMac 写卡器 MAC
     * @return 数量
     */
    default Long selectCountByStoreIdAndDeviceMac(Long storeId, String deviceMac) {
        return selectCount(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }

    /**
     * 根据门店ID + 写卡器 MAC 更新时间
     *
     * 生成 SQL 类似：
     *
     * UPDATE h_write_card
     * SET update_time = ?
     * WHERE deleted = 0
     *   AND store_id = ?
     *   AND deviceMac = ?
     *   AND tenant_id = ?
     *
     * @param storeId 门店ID
     * @param deviceMac 写卡器 MAC
     * @param updateTime 更新时间
     * @return 更新行数
     */
    default int updateTimeByStoreIdAndDeviceMac(Long storeId, String deviceMac, LocalDateTime updateTime) {
        return update(null, new LambdaUpdateWrapper<WriteCardDO>()
                .set(WriteCardDO::getUpdateTime, updateTime)
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }


    /**
     * 根据门店ID + deviceMac 判断是否存在
     */
    default Long selectCountByDeviceMac(Long storeId, String deviceMac) {
        return selectCount(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }

    /**
     * 根据门店ID + deviceMac 更新时间
     */
    default int updateTimeByDeviceMac(Long storeId, String deviceMac, LocalDateTime updateTime) {
        return update(null, new LambdaUpdateWrapper<WriteCardDO>()
                .set(WriteCardDO::getUpdateTime, updateTime)
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }

    /**
     * 根据 deviceMac 全局查询，最多查 2 条
     *
     * 为什么最多查 2 条？
     *
     * 因为正常情况下 deviceMac 应该全局唯一，只会有 0 或 1 条。
     * 如果查出 2 条，就已经能证明存在重复脏数据，不需要查更多。
     *
     * @param deviceMac 写卡器 MAC
     * @return 写卡器列表
     */
    default List<WriteCardDO> selectListByDeviceMacLimit2(String deviceMac) {
        return selectList(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getDeviceMac, deviceMac)
                .eq(WriteCardDO::getDeleted, false)
                .last("LIMIT 2"));
    }

    /**
     * 根据 id + storeId + deviceMac 更新时间
     *
     * 这样比单纯根据 deviceMac 更新时间更安全：
     * 1. id 精确定位记录
     * 2. storeId 保证门店隔离
     * 3. deviceMac 保证硬件标识一致
     *
     * @param id 写卡器 ID
     * @param storeId 门店 ID
     * @param deviceMac 写卡器 MAC
     * @param updateTime 更新时间
     * @return 更新行数
     */
    default int updateTimeByIdAndStoreIdAndDeviceMac(Long id,
                                                     Long storeId,
                                                     String deviceMac,
                                                     LocalDateTime updateTime) {
        WriteCardDO updateObj = new WriteCardDO();
        updateObj.setUpdateTime(updateTime);

        return update(updateObj, new LambdaUpdateWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, id)
                .eq(WriteCardDO::getStoreId, storeId)
                .eq(WriteCardDO::getDeviceMac, deviceMac));
    }


    /**
     * 根据 deviceMac 全局查询写卡器列表
     *
     * 注意：
     * 这里是全局查询，不加 storeId。
     * 因为 deviceMac 要做全局唯一校验。
     */
    default List<WriteCardDO> selectListByDeviceMac(String deviceMac) {
        return selectList(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getDeviceMac, deviceMac)
                .eq(WriteCardDO::getDeleted, false)
                .orderByAsc(WriteCardDO::getId));
    }

    /**
     * 根据 id + storeId 更新时间
     *
     * 只更新 updateTime，不更新其它字段。
     */
    default int updateTimeByIdAndStoreId(Long id, Long storeId, LocalDateTime updateTime) {
        return update(null, new LambdaUpdateWrapper<WriteCardDO>()
                .eq(WriteCardDO::getId, id)
                .eq(WriteCardDO::getStoreId, storeId)
                .set(WriteCardDO::getUpdateTime, updateTime));
    }

    /**
     * 根据 deviceMac 统计数量
     *
     * 这个方法可以保留，但是 addWriteCard 里不建议单独依赖它。
     * 因为 count 无法判断记录属于哪个 storeId。
     */
    default Long selectCountByDeviceMac(String deviceMac) {
        return selectCount(new LambdaQueryWrapper<WriteCardDO>()
                .eq(WriteCardDO::getDeviceMac, deviceMac)
                .eq(WriteCardDO::getDeleted, false));
    }

}