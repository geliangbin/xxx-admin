package com.nexloko.lkl.module.hotel.service.lockinstalllog;

import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallLatestRespVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallLogReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallSummaryRespVO;

public interface LockInstallLogService {

    void reportLockInstallLog(LockInstallLogReqVO reqVO);

    /**
     * 获取最近一次门锁安装调试记录（按门店 + 房间 + MAC 精确匹配），用于页面回显。
     *
     * @param storeId     门店ID
     * @param roomNickNum 房间号
     * @param deviceMac   门锁MAC
     * @return 回显结果；无历史记录时 hasRecord=false
     */
    LockInstallLatestRespVO getLatestInstallLog(Long storeId, String roomNickNum, String deviceMac);

    /**
     * 获取门店门锁安装调试汇总。
     *
     * <p>按"安装绑定 / 物理安装检验 / 门锁蓝牙测试 / 综合信息验证"四个维度统计已完成与未完成数量，
     * 并返回当前页房间的逐房间完成状态。安装绑定来自 h_room + h_room_device_bind 的主门锁绑定关系，
     * 其余三个维度来自 lock_install_log 中同一 MAC 的最新一条日志。</p>
     *
     * <p>keyword 仅用于当前页房间列表的模糊匹配（nickNum / num），
     * 不影响四个维度的全量统计分母（统计始终按全门店房间数计算）。</p>
     *
     * @param storeId  门店ID
     * @param keyword  房间号关键字，模糊匹配展示房号 nickNum / 内部房号 num
     * @param pageNo   页码
     * @param pageSize 每页数量
     * @return 汇总结果
     */
    LockInstallSummaryRespVO getInstallSummary(Long storeId, String keyword, Integer pageNo, Integer pageSize);
}