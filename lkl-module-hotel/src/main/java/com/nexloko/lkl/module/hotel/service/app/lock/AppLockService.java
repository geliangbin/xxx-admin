package com.nexloko.lkl.module.hotel.service.app.lock;

import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;

public interface AppLockService {

    String getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode) throws Exception;

    void reportLockReply(Long storeId, String storeCode, String deviceMac, String phone, String content);

    LockCmdRespVO getLockCommandWithPasswordAndQrcode(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode,
                                                       Boolean needPassword, Boolean needQrcode,
                                                       String building, String floor, String baseId, Integer validSeconds) throws Exception;

    String getLockCommandForWriteCard(String code, String macValue, Long storeId, String storeCode, String phone,
                                      String building, String floor, String baseId, Integer validSeconds) throws Exception;
}