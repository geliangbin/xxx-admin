package com.nexloko.lkl.module.hotel.service.bluetoothtestlog;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.BluetoothTestLogReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bluetoothtestlog.BluetoothTestLogDO;
import com.nexloko.lkl.module.hotel.dal.mongo.bluetoothtestlog.BluetoothTestLogMongoRepository;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
@Slf4j
public class BluetoothTestLogServiceImpl implements BluetoothTestLogService {

    @Resource
    private BluetoothTestLogMongoRepository bluetoothTestLogMongoRepository;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private AdminUserApi adminUserApi;

    @Override
    public void reportBluetoothTest(BluetoothTestLogReqVO reqVO) {
        // 获取当前登录用户信息
        String operatorNickname = null;
        String operatorPhone = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        
        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                operatorNickname = user.getNickname();
                operatorPhone = user.getMobile();
            }
        }
        
        log.info("【上报蓝牙测试结果】操作人: {} ({})", operatorNickname, operatorPhone);

        for (BluetoothTestLogReqVO.TestItem item : reqVO.getTestItems()) {
            if (StrUtil.isBlank(item.getTestItem()) || StrUtil.isBlank(item.getTestResult())) {
                log.warn("【上报蓝牙测试结果】跳过无效测试项: {}", item);
                continue;
            }

            BluetoothTestLogDO testLogDO = BluetoothTestLogDO.builder()
                    .storeId(reqVO.getStoreId())
                    .storeCode(reqVO.getStoreCode())
                    .deviceMac(reqVO.getDeviceMac())
                    .testItem(item.getTestItem())
                    .testResult(item.getTestResult())
                    .operatorNickname(operatorNickname)
                    .operatorPhone(operatorPhone)
                    .build();

            if (StrUtil.isNotBlank(item.getTestTime())) {
                try {
                    LocalDateTime testTime = LocalDateTime.parse(item.getTestTime(), DATE_TIME_FORMATTER);
                    testLogDO.setTestTime(testTime);
                } catch (Exception e) {
                    log.warn("【上报蓝牙测试结果】时间解析失败: {}", item.getTestTime());
                }
            }

            bluetoothTestLogMongoRepository.insert(testLogDO);
            log.info("【上报蓝牙测试结果】写入成功: testItem={}, testResult={}, operator={}",
                    item.getTestItem(), item.getTestResult(), operatorNickname);
        }
    }
}