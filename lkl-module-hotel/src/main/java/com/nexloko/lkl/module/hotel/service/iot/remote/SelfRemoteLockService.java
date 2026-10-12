package com.nexloko.lkl.module.hotel.service.iot.remote;

import java.util.List;
import java.util.Map;

/** 正式自有门锁远程开锁业务接口；后台和未来小程序统一调用，禁止直接使用Debug接口。 */
public interface SelfRemoteLockService {

    Map<Long, SelfRemoteLockAvailability> listRoomAvailability(Long storeId, List<Long> roomIds);

    List<SelfRemoteLockView> listRoomDevices(Long storeId, Long roomId);

    SelfRemoteLockStatus status(String commandNo);

    SelfRemoteLockSubmitResp unlock(Long storeId, Long roomId, Long lockDeviceId, boolean emergency);
}
