package com.nexloko.lkl.module.hotel.service.advertise;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseDeleteReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseListReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertisePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.advertise.vo.AdvertiseSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.advertise.AdvertiseDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 广告管理 Service 接口
 *
 * @author 耐克斯
 */
public interface AdvertiseService {

    /**
     * 创建广告管理
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createAdvertise(@Valid AdvertiseSaveReqVO createReqVO);

    /**
     * 更新广告管理
     *
     * @param updateReqVO 更新信息
     */
    void updateAdvertise(@Valid AdvertiseSaveReqVO updateReqVO);

    /**
     * 删除广告管理
     *
     * @param id 编号
     */
    /**
     * 删除广告管理
     *
     * @param reqVO 删除参数
     */
    void deleteAdvertise(AdvertiseDeleteReqVO reqVO);


    /**
    * 批量删除广告管理
    *
    * @param ids 编号
    */
    void deleteAdvertiseListByIds(List<Long> ids);

    /**
     * 获得广告管理
     *
     * @param id 编号
     * @return 广告管理
     */
    AdvertiseDO getAdvertise(Long id);

    /**
     * 获得广告管理列表
     *
     * @return 广告管理列表
     */
    List<AdvertiseDO> getAdvertiseList(AdvertiseListReqVO reqVO);

    /**
     * 获得广告管理分页
     *
     * @param pageReqVO 分页查询
     * @return 广告管理分页
     */
    PageResult<AdvertiseDO> getAdvertisePage(AdvertisePageReqVO pageReqVO);

}