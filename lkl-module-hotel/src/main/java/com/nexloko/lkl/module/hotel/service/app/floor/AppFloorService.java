package com.nexloko.lkl.module.hotel.service.app.floor;

import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.controller.app.floor.vo.FloorRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;

import javax.validation.Valid;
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
public interface AppFloorService {

    /**
     * 获得楼层导出列表（包含房间信息）
     */
    List<FloorRespVO> getFloorList(FloorPageReqVO reqVO);

    /**
     * 创建楼层
     * @param reqVO
     * @return
     */
    Long createFloor(@Valid FloorCreateReqVO reqVO);


}