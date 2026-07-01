package com.nexloko.lkl.module.hotel.service.beancomm;

import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDeviceControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDevicePassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommDoorLockPassthroughReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommPlugCardControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRemoteControlRespVO;

public interface BeancommOpenService {

    /**
     * 通用翼数设备控制。
     */
    BeancommRemoteControlRespVO controlDevice(BeancommDeviceControlReqVO reqVO);

    /**
     * 查询指定翼数设备状态。
     */
    BeancommRemoteControlRespVO getDeviceStatus(Long storeId, Long roomId, Long bindId, Long orderId);

    /**
     * 插卡取电专用透传：后端自动生成不超过 12 字节的开门/关门短指令，不需要前端手动输入 HEX；原完整 A4 逻辑在实现类中保留，便于回退/对比。
     */
    BeancommRemoteControlRespVO controlDevicePassthrough(BeancommDevicePassthroughReqVO reqVO);

    /**
     * 远程控制插卡取电：true=通电，false=断电。
     */
    BeancommRemoteControlRespVO controlPlugCard(BeancommPlugCardControlReqVO reqVO);

    /**
     * 查询当前房间插卡取电状态。
     */
    BeancommRemoteControlRespVO getPlugCardStatus(Long storeId, Long roomId, Long orderId, Integer positionNo);

    /**
     * 通过翼数 passthrough 透传实现门锁开门/关门。
     */
    BeancommRemoteControlRespVO controlDoorLockPassthrough(BeancommDoorLockPassthroughReqVO reqVO);
}

