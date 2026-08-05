package com.nexloko.lkl.module.hotel.service.advertise;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseDeleteReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertisePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.advertise.AdvertiseDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.advertise.AdvertiseMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ADVERTISE_IMAGE_LIMIT_REACHED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ADVERTISE_NOT_EXISTS;

/**
 * 广告管理 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class AdvertiseServiceImpl implements AdvertiseService {

    @Resource
    private AdvertiseMapper advertiseMapper;

    @Resource
    private StoreMapper storeMapper;

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int DEFAULT_HOTEL_IMAGE_LIMIT = 3;

    @Override
    public Long createAdvertise(AdvertiseSaveReqVO createReqVO) {
        validateCreateImageLimit(createReqVO);

        AdvertiseDO advertiseDO = new AdvertiseDO();
        advertiseDO.setStoreId(createReqVO.getStoreId());
        advertiseDO.setTitle(createReqVO.getTitle());
        advertiseDO.setType(createReqVO.getType());
        advertiseDO.setImageUrl(createReqVO.getImageUrl());
        advertiseDO.setImagePath(createReqVO.getImagePath());

        if (Objects.nonNull(createReqVO.getBeginTime()) && !createReqVO.getBeginTime().trim().isEmpty()) {
            advertiseDO.setBeginTime(LocalDateTime.parse(createReqVO.getBeginTime(), DATE_TIME_FORMATTER));
        }
        if (Objects.nonNull(createReqVO.getEndTime()) && !createReqVO.getEndTime().trim().isEmpty()) {
            advertiseDO.setEndTime(LocalDateTime.parse(createReqVO.getEndTime(), DATE_TIME_FORMATTER));
        }

        advertiseMapper.insert(advertiseDO);
        return advertiseDO.getId();
    }



    /**
     * 新增酒店图片前做后端强校验。
     *
     * <p>前端会提前置灰按钮，但不能只依赖前端；接口层必须再次校验，
     * 避免重复点击、并发请求或绕过页面直接调接口导致超限。</p>
     */
    private void validateCreateImageLimit(AdvertiseSaveReqVO createReqVO) {
        if (createReqVO == null || createReqVO.getStoreId() == null) {
            return;
        }

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(createReqVO.getStoreId());
        int limit = resolveHotelImageLimit(store);
        Long count = advertiseMapper.countValidByStoreId(createReqVO.getStoreId());
        long currentCount = count == null ? 0L : count;

        if (currentCount >= limit) {
            String storeName = store == null ? String.valueOf(createReqVO.getStoreId()) : store.getName();
            throw exception(
                    ADVERTISE_IMAGE_LIMIT_REACHED.getCode(),
                    "酒店【" + storeName + "】图片张数达到了 " + limit
                            + " 张限制。如果需要再配置多几张，请先到门店配置里修改图片张数限制后再上传。"
            );
        }
    }

    private int resolveHotelImageLimit(StoreDO store) {
        if (store == null || store.getHotelImageLimit() == null || store.getHotelImageLimit() < 1) {
            return DEFAULT_HOTEL_IMAGE_LIMIT;
        }
        return store.getHotelImageLimit();
    }

    @Override
    public void updateAdvertise(AdvertiseSaveReqVO updateReqVO) {
        // 校验存在
        validateAdvertiseExists(updateReqVO.getId());
        // 更新
        AdvertiseDO updateObj = BeanUtils.toBean(updateReqVO, AdvertiseDO.class);
        advertiseMapper.updateById(updateObj);
    }

    /**
     * 删除广告管理
     *
     * 重点：
     * 1. 先按 id + storeId 查询，防止跨门店删除
     * 2. 再按 id + storeId 逻辑删除
     * 3. 删除时更新 update_time / updater
     */
    @Override
    public void deleteAdvertise(AdvertiseDeleteReqVO reqVO) {
        AdvertiseDO advertise = advertiseMapper.selectByIdAndStoreId(
                reqVO.getId(),
                reqVO.getStoreId()
        );

        if (advertise == null) {
            throw exception(ADVERTISE_NOT_EXISTS);
        }

        int updateCount = advertiseMapper.logicDeleteByIdAndStoreId(
                reqVO.getId(),
                reqVO.getStoreId()
        );

        if (updateCount <= 0) {
            throw exception(ADVERTISE_NOT_EXISTS);
        }
    }


    @Override
        public void deleteAdvertiseListByIds(List<Long> ids) {
        // 删除
        advertiseMapper.deleteByIds(ids);
        }


    private void validateAdvertiseExists(Long id) {
        if (advertiseMapper.selectById(id) == null) {
            throw exception(ADVERTISE_NOT_EXISTS);
        }
    }

    @Override
    public AdvertiseDO getAdvertise(Long id) {
        return advertiseMapper.selectById(id);
    }

    @Override
    public List<AdvertiseDO> getAdvertiseList(AdvertiseListReqVO reqVO) {
        return advertiseMapper.selectListByStoreId(reqVO.getStoreId());
    }

    @Override
    public PageResult<AdvertiseDO> getAdvertisePage(AdvertisePageReqVO pageReqVO) {
        return advertiseMapper.selectPage(pageReqVO);
    }

}