package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockSequenceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;

/**
 * 单独事务提交房间BLE序号；失败下发时不回滚序号，避免复用已发出/可能发出的指令序号。
 * 与其他客户端共享同一 h_room.deviceNumber 数据源。
 */
@Slf4j
@Service
public class SelfRemoteLockSequenceService {
    @Autowired private SelfRemoteLockSequenceMapper mapper;

    @Transactional(propagation=Propagation.REQUIRES_NEW,rollbackFor=Exception.class)
    public String nextSequenceHex(Long storeId,Long roomId){
        if (storeId == null || storeId <= 0 || roomId == null || roomId <= 0)
            throw exception(REMOTE_UNLOCK_ROOM_SEQUENCE_FAILED);
        final Long number;
        try {
            if (mapper.increment(storeId, roomId) != 1) throw exception(REMOTE_UNLOCK_ROOM_SEQUENCE_FAILED);
            number = mapper.currentConnectionSequence();
        } catch (com.nexloko.lkl.framework.common.exception.ServiceException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("[remoteUnlock][sequence storage failed][storeId={}, roomId={}]", storeId, roomId, ex);
            throw exception(REMOTE_UNLOCK_SEQUENCE_INVALID);
        }
        if (number == null || number < 1 || number > 999999)
            throw exception(REMOTE_UNLOCK_SEQUENCE_INVALID);
        // profileapi 的 messageCode 是6位十进制字符，再作为3字节HEX写入指令。
        return String.format(Locale.ROOT,"%06d",number);
    }
}
