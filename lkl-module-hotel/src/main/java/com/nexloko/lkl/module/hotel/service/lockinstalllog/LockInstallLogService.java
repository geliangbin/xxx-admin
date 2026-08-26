package com.nexloko.lkl.module.hotel.service.lockinstalllog;

import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallLogReqVO;

public interface LockInstallLogService {

    void reportLockInstallLog(LockInstallLogReqVO reqVO);
}