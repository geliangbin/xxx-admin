package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockSequenceMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

/**
 * 单独事务提交房间BLE序号；失败下发时不回滚序号，避免复用已发出/可能发出的指令序号。
 * 与其他客户端共享同一 h_room.deviceNumber 数据源。
 */
@Service
public class SelfRemoteLockSequenceService {
    @Autowired private SelfRemoteLockSequenceMapper mapper;

    @Transactional(propagation=Propagation.REQUIRES_NEW,rollbackFor=Exception.class)
    public String nextSequenceHex(Long storeId,Long roomId){
        if(storeId==null || roomId==null || mapper.increment(storeId,roomId)!=1)
            throw new IllegalStateException("房间不存在或所属门店不匹配，无法分配BLE序号");
        Long number=mapper.currentConnectionSequence();
        if(number==null || number<1 || number>999999)
            throw new IllegalStateException("门锁BLE序号生成异常");
        // profileapi 的 messageCode 是6位十进制字符，再作为3字节HEX写入指令。
        return String.format(Locale.ROOT,"%06d",number);
    }
}
