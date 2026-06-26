package com.nexloko.lkl.module.hotel.service.app.floor;

import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 楼层 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
@Slf4j
public class AppFloorServiceImpl implements AppFloorService {


    /**
     * 批量添加最大数量
     */
    private static final int MAX_BATCH_ADD_COUNT = 200;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private RoomMapper roomMapper;


    @Override
    public List<FloorDO> getFloorList(FloorPageReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());

        if (reqVO.getBuildId() != null) {
            validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        }

        return floorMapper.selectList(reqVO);
    }
    /**
     * 校验门店 ID
     */
    private void validateStoreId(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
    }

    /**
     * 校验楼栋是否属于当前门店
     */
    private BuildDO validateBuildBelongsToStore(Long buildId, Long storeId) {
        if (buildId == null) {
            throw exception(FLOOR_BUILD_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        BuildDO build = buildMapper.selectByIdAndStoreId(buildId, storeId);
        if (build == null) {
            throw exception(BUILD_NOT_BELONG_STORE);
        }

        return build;
    }

}