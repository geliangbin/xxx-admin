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
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.floor.FloorService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
    private UserStoreService userStoreService;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    /**
     * App 端创建统一复用管理端领域服务，避免出现两套编码生成逻辑。
     */
    @Resource
    private FloorService floorService;


    @Override
    public List<FloorRespVO> getFloorList(FloorPageReqVO reqVO) {
        validateStoreId(reqVO.getStoreId());

        if (reqVO.getBuildId() != null) {
            validateBuildBelongsToStore(reqVO.getBuildId(), reqVO.getStoreId());
        }

        List<FloorDO> floors = floorMapper.selectList(reqVO);
        
        // 查询当前门店下所有房间的主门锁绑定关系
        Map<Long, RoomDeviceBindDO> masterLockMap = roomDeviceBindMapper.selectActiveListByStoreId(reqVO.getStoreId()).stream()
                .filter(item -> "MASTER_LOCK".equals(item.getBindRole()))
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, item -> item, (a, b) -> a));
        
        List<FloorRespVO> result = new ArrayList<>();
        for (FloorDO floor : floors) {
            LambdaQueryWrapper<RoomDO> queryWrapper = new LambdaQueryWrapper<RoomDO>()
                    .eq(RoomDO::getFloorId, floor.getId())
                    .eq(RoomDO::getStoreId, reqVO.getStoreId())
                    .eq(RoomDO::getDeleted, false);
            
            // 如果有搜索关键词，只查询匹配的房间
            if (StrUtil.isNotBlank(reqVO.getNickNum())) {
                queryWrapper.like(RoomDO::getNickNum, reqVO.getNickNum());
            }
            
            queryWrapper.orderByAsc(RoomDO::getNum);
            
            List<RoomDO> rooms = roomMapper.selectList(queryWrapper);
            
            // 如果有搜索关键词且没有匹配的房间，则跳过该楼层
            if (StrUtil.isNotBlank(reqVO.getNickNum()) && rooms.isEmpty()) {
                continue;
            }
            
            FloorRespVO floorRespVO = BeanUtils.toBean(floor, FloorRespVO.class);
            floorRespVO.setFloorCode(floor.getCode());
            
            List<RoomStatusRespVO> roomCOList = rooms.stream()
                    .map(room -> {
                        RoomStatusRespVO respVO = BeanUtils.toBean(room, RoomStatusRespVO.class);
                        // 设置门锁绑定信息
                        RoomDeviceBindDO masterLock = masterLockMap.get(room.getId());
                        if (masterLock != null) {
                            respVO.setDeviceId(masterLock.getDeviceMac());
                            respVO.setHasMasterLock(true);
                        } else {
                            respVO.setHasMasterLock(false);
                        }
                        // 设置电量（默认0）
                        respVO.setPower(StrUtil.blankToDefault(room.getPower(), "0"));
                        // 设置清洁状态
                        respVO.setCleanState(room.getCleanState());
                        return respVO;
                    })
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
        // 统一走 FloorService：门店校验、楼层唯一校验、默认映射编号、6 位 code 生成全部只有一套实现。
        return floorService.createFloor(reqVO);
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
        if (storeId <= 0 || !userStoreService.hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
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