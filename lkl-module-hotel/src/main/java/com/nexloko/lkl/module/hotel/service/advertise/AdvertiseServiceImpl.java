package com.nexloko.lkl.module.hotel.service.advertise;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseDeleteReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertisePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.advertise.AdvertiseDO;
import com.nexloko.lkl.module.hotel.dal.mysql.advertise.AdvertiseMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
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

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public Long createAdvertise(AdvertiseSaveReqVO createReqVO) {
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