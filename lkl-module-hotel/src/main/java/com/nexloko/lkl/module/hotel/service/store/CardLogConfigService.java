package com.nexloko.lkl.module.hotel.service.store;

import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.CardLogConfigMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.util.CardWriteConfigUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_CARD_LOG_CONFIG_INCOMPLETE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_CARD_LOG_CONFIG_STALE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_CARD_LOG_SECTOR_CONFLICT;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_NOT_EXISTS;

@Service
public class CardLogConfigService {

    private static final int LEGACY_LOG_SECTOR = 6;

    private final StoreService storeService;
    private final StoreMapper storeMapper;
    private final CardLogConfigMapper cardLogConfigMapper;

    public CardLogConfigService(StoreService storeService, StoreMapper storeMapper,
                                CardLogConfigMapper cardLogConfigMapper) {
        this.storeService = storeService;
        this.storeMapper = storeMapper;
        this.cardLogConfigMapper = cardLogConfigMapper;
    }

    public CardLogConfigRespVO get(Long storeId) {
        storeService.validateCurrentUserCanAccessStore(storeId);
        CardLogConfigRespVO config = cardLogConfigMapper.selectConfig(storeId);
        if (config == null) {
            throw exception(STORE_NOT_EXISTS);
        }
        return config;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(CardLogConfigSaveReqVO request) {
        Long storeId = request.getStoreId();
        storeService.validateCurrentUserCanAccessStore(storeId);
        Integer sector = request.getCardSector();
        String password = request.getCardSectorPwd();
        if ((sector == null) != (password == null)) {
            throw exception(STORE_CARD_LOG_CONFIG_INCOMPLETE);
        }

        // 普通制卡配置与开锁日志配置共用门店行锁，避免同时保存后扇区冲突。
        StoreDO store = storeMapper.selectCardConfigForUpdate(storeId);
        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }
        int logSector = sector == null ? LEGACY_LOG_SECTOR : sector;
        if (logSector == CardWriteConfigUtil.resolveCardSector(store)) {
            throw exception(STORE_CARD_LOG_SECTOR_CONFLICT);
        }
        String normalizedPassword = password == null ? null : password.toUpperCase(Locale.ROOT);
        if (cardLogConfigMapper.updateIfCurrent(storeId, sector, normalizedPassword, request.getVersion()) != 1) {
            throw exception(STORE_CARD_LOG_CONFIG_STALE);
        }
    }
}
