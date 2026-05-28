package com.nexloko.lkl.module.hotel.service.floor;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;

import javax.validation.Valid;
import java.util.Collection;
import java.util.List;

/**
 * 楼层 Service 接口
 *
 * 核心要求：
 * 1. 查询必须携带 storeId
 * 2. 新增、修改必须校验 buildId 是否属于当前 storeId
 * 3. 删除、详情必须校验 floorId 是否属于当前 storeId
 * 4. 楼层本身可以不存 store_id，通过 build_id -> h_build.store_id 进行门店隔离
 */
public interface FloorService {

    Long createFloor(@Valid FloorSaveReqVO createReqVO);

    Integer batchAddFloors(@Valid FloorBatchSaveReqVO batchReqVO);

    void updateFloor(@Valid FloorSaveReqVO updateReqVO);



    List<FloorDO> getFloorListByStoreId(Long storeId);


    /**
     * 新增楼层
     */
    Long createFloor(@Valid FloorCreateReqVO reqVO);

    /**
     * 修改楼层
     */
    void updateFloor(@Valid FloorUpdateReqVO reqVO);

    /**
     * 删除楼层
     */
    void deleteFloor(Long id, Long storeId);

    /**
     * 批量删除楼层
     */
    void deleteFloorList(Collection<Long> ids, Long storeId);

    /**
     * 获得楼层详情
     */
    FloorDO getFloor(Long id, Long storeId);

    /**
     * 获得楼层分页
     */
    PageResult<FloorDO> getFloorPage(FloorPageReqVO reqVO);

    /**
     * 获得楼层导出列表
     */
    List<FloorDO> getFloorList(FloorPageReqVO reqVO);

    /**
     * 批量添加楼层
     */
    /**
     * 批量添加楼层
     *
     * 规则：
     * 1. 排除楼层不添加
     * 2. 已存在楼层不添加
     * 3. 剩余楼层正常添加
     * 4. 如果一个都不能添加，则抛出业务异常
     */
    FloorBatchAddRespVO batchAddFloors(@Valid FloorBatchAddReqVO reqVO);
}