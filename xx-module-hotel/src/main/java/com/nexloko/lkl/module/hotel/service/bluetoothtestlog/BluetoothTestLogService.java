package com.nexloko.lkl.module.hotel.service.bluetoothtestlog;

import com.nexloko.lkl.module.hotel.controller.app.lock.vo.BluetoothTestLogReqVO;

public interface BluetoothTestLogService {

    /**
     * 批量上报蓝牙测试结果
     *
     * @param reqVO 请求参数
     */
    void reportBluetoothTest(BluetoothTestLogReqVO reqVO);
}