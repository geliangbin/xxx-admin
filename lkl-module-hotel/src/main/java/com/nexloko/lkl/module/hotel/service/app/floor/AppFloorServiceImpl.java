package com.nexloko.lkl.module.hotel.service.app.floor;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusRespVO;
import com.nexloko.lkl.module.hotel.controller.app.floor.vo.FloorRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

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
    public List<FloorRespVO> getFloorList(FloorPageReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());

        if (reqVO.getBuildId() != null) {
            validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        }

        List<FloorDO> floors = floorMapper.selectList(reqVO);
        
        List<FloorRespVO> result = new ArrayList<>();
        for (FloorDO floor : floors) {
            FloorRespVO floorRespVO = BeanUtils.toBean(floor, FloorRespVO.class);
            floorRespVO.setFloorCode(floor.getCode());
            
            LambdaQueryWrapper<RoomDO> queryWrapper = new LambdaQueryWrapper<RoomDO>()
                    .eq(RoomDO::getFloorId, floor.getId())
                    .eq(RoomDO::getStoreId, reqVO.getStoreId())
                    .eq(RoomDO::getDeleted, false);
            
            if (StrUtil.isNotBlank(reqVO.getNickNum())) {
                queryWrapper.like(RoomDO::getNickNum, reqVO.getNickNum());
            }
            
            queryWrapper.orderByAsc(RoomDO::getNum);
            
            List<RoomDO> rooms = roomMapper.selectList(queryWrapper);
            
            List<RoomStatusRespVO> roomCOList = rooms.stream()
                    .map(room -> BeanUtils.toBean(room, RoomStatusRespVO.class))
                    .collect(Collectors.toList());
            
            floorRespVO.setRoomCOList(roomCOList);
            result.add(floorRespVO);
        }
        
        return result;
    }

    /**
     * 新增楼层
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFloor(FloorCreateReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());
        validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        validateFloorUniqueForCreate(reqVO.getStoreId(), reqVO.getBuildId(), reqVO.getFloorNumber());

        FloorDO floor = BeanUtils.toBean(reqVO, FloorDO.class);
        floor.setStoreId(reqVO.getStoreId());

        if (StrUtil.isBlank(floor.getBitNumber())) {
            floor.setBitNumber(buildDefaultBitNumber(reqVO.getFloorNumber()));
        }

        floorMapper.insert(floor);
        return floor.getId();
    }

    /**
     * 构建默认楼层映射编号
     *
     * 1  -> 01
     * 8  -> 08
     * 10 -> 10
     * -1 -> B01
     */
    private String buildDefaultBitNumber(Integer floorNumber) {
        if (floorNumber == null) {
            return "";
        }

        int abs = Math.abs(floorNumber);
        String numberText = String.valueOf(abs);

        if (abs < 10) {
            numberText = "0" + abs;
        }

        if (floorNumber < 0) {
            return "B" + numberText;
        }

        return numberText;
    }

    /**
     * 新增时校验楼层唯一
     */
    private void validateFloorUniqueForCreate(Long storeId, Long buildId, Integer floorNumber) {
        FloorDO floor = floorMapper.selectByStoreIdAndBuildIdAndFloorNumber(storeId, buildId, floorNumber);
        if (floor != null) {
            throw exception(FLOOR_DUPLICATE);
        }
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