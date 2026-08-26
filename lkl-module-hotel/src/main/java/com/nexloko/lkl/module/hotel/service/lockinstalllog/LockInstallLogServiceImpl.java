package com.nexloko.lkl.module.hotel.service.lockinstalllog;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallLogReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.lockinstalllog.LockInstallLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.lockinstalllog.LockInstallLogMongoRepository;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Slf4j
public class LockInstallLogServiceImpl implements LockInstallLogService {

    @Resource
    private LockInstallLogMongoRepository lockInstallLogMongoRepository;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private AdminUserApi adminUserApi;

    @Resource
    private StoreService storeService;

    @Override
    public void reportLockInstallLog(LockInstallLogReqVO reqVO) {
        String operatorNickname = null;
        String operatorPhone = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                operatorNickname = user.getUsername();
                operatorPhone = user.getMobile();
            }
        }

        log.info("【上报门锁安装日志】操作人: {} ({})", operatorNickname, operatorPhone);

        String storeName = null;
        if (reqVO.getStoreId() != null) {
            StoreDO store = storeService.getStore(reqVO.getStoreId());
            if (store != null) {
                storeName = store.getName();
            }
        }

        LocalDateTime batchCreateTime = LocalDateTime.now();

        for (LockInstallLogReqVO.TestItem item : reqVO.getTestItems()) {
            if (StrUtil.isBlank(item.getTestItem()) || StrUtil.isBlank(item.getTestResult())) {
                log.warn("【上报门锁安装日志】跳过无效测试项: {}", item);
                continue;
            }

            LockInstallLogDO testLogDO = LockInstallLogDO.builder()
                    .storeId(reqVO.getStoreId())
                    .storeCode(reqVO.getStoreCode())
                    .storeName(storeName)
                    .deviceMac(reqVO.getDeviceMac())
                    .tabType(reqVO.getTabType())
                    .testItem(item.getTestItem())
                    .testResult(item.getTestResult())
                    .operatorNickname(operatorNickname)
                    .operatorPhone(operatorPhone)
                    .createTime(batchCreateTime)
                    .build();

            if (StrUtil.isNotBlank(item.getTestTime())) {
                try {
                    LocalDateTime testTime = LocalDateTime.parse(item.getTestTime(), DATE_TIME_FORMATTER);
                    testLogDO.setTestTime(testTime);
                } catch (Exception e) {
                    log.warn("【上报门锁安装日志】时间解析失败: {}", item.getTestTime());
                }
            }

            lockInstallLogMongoRepository.insert(testLogDO);
            log.info("【上报门锁安装日志】写入成功: tabType={}, testItem={}, testResult={}, operator={}",
                    reqVO.getTabType(), item.getTestItem(), item.getTestResult(), operatorNickname);
        }
    }
}