package com.nexloko.lkl.module.hotel.service.app.lock;

import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockReplyRespVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockBroadcastReqVO;

public interface AppLockService {

    LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone, String content, String platformSource);

    LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone, String content);

    LockReplyRespVO reportLockBroadcast(LockBroadcastReqVO reqVO, String phone);

    LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode,
                                 String building, String floor, String baseId, Integer validSeconds) throws Exception;

    LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode,
                                 String building, String floor, String baseId, Integer validSeconds, String platformSource) throws Exception;
}