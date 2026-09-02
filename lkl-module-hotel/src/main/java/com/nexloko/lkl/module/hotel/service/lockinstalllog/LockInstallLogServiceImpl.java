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

        // 将所有测试项转为 JSON 字符串
        String testItemsJson = cn.hutool.json.JSONUtil.toJsonStr(reqVO.getTestItems());

        LockInstallLogDO logDO = LockInstallLogDO.builder()
                .storeId(reqVO.getStoreId())
                .storeCode(reqVO.getStoreCode())
                .storeName(storeName)
                .deviceMac(reqVO.getDeviceMac())
                .roomNickNum(reqVO.getRoomNickNum())
                .testItemsJson(testItemsJson)
                .operatorNickname(operatorNickname)
                .operatorPhone(operatorPhone)
                .createTime(batchCreateTime)
                .build();

        lockInstallLogMongoRepository.insert(logDO);
        log.info("【上报门锁安装日志】写入成功: roomNickNum={}, testItemsCount={}, operator={}",
                reqVO.getRoomNickNum(), reqVO.getTestItems().size(), operatorNickname);

    }
}