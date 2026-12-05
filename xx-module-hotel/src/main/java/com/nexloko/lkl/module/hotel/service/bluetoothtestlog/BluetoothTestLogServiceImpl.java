package com.nexloko.lkl.module.hotel.service.bluetoothtestlog;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSON;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.BluetoothTestLogReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bluetoothtestlog.BluetoothTestLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.bluetoothtestlog.BluetoothTestLogMongoRepository;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class BluetoothTestLogServiceImpl implements BluetoothTestLogService {

    @Resource
    private BluetoothTestLogMongoRepository bluetoothTestLogMongoRepository;

    @Resource
    private AdminUserApi adminUserApi;

    @Resource
    private StoreService storeService;

    @Override
    public void reportBluetoothTest(BluetoothTestLogReqVO reqVO) {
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

        log.info("【上报蓝牙测试结果】操作人: {} ({}), 门店: {}, 设备: {}, 测试项数: {}",
                operatorNickname, operatorPhone, reqVO.getStoreCode(), reqVO.getDeviceMac(), reqVO.getTestItems().size());

        String storeName = null;
        if (reqVO.getStoreId() != null) {
            StoreDO store = storeService.getStore(reqVO.getStoreId());
            if (store != null) {
                storeName = store.getName();
            }
        }

        List<BluetoothTestLogReqVO.TestItem> validItems = new ArrayList<>();
        for (BluetoothTestLogReqVO.TestItem item : reqVO.getTestItems()) {
            if (StrUtil.isNotBlank(item.getTestItem()) && StrUtil.isNotBlank(item.getTestResult())) {
                validItems.add(item);
            } else {
                log.warn("【上报蓝牙测试结果】跳过无效测试项: {}", item);
            }
        }

        if (validItems.isEmpty()) {
            log.warn("【上报蓝牙测试结果】无有效测试项，跳过入库");
            return;
        }

        BluetoothTestLogDO testLogDO = BluetoothTestLogDO.builder()
                .storeId(reqVO.getStoreId())
                .storeCode(reqVO.getStoreCode())
                .storeName(storeName)
                .deviceMac(reqVO.getDeviceMac())
                .roomNum(reqVO.getRoomNum())
                .testItemsJson(JSON.toJSONString(validItems))
                .operatorNickname(operatorNickname)
                .operatorPhone(operatorPhone)
                .build();

        bluetoothTestLogMongoRepository.insert(testLogDO);
        log.info("【上报蓝牙测试结果】写入成功: storeCode={}, deviceMac={}, roomNum={}, 测试项数={}",
                reqVO.getStoreCode(), reqVO.getDeviceMac(), reqVO.getRoomNum(), validItems.size());
    }
}