package com.nexloko.lkl.module.hotel.service.writecard.pc;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.*;
import java.util.function.Supplier;
/** Screening against CURRENT database bindings. This is not physical-lock attestation. */
@Service
public class PcRoomCardIsolationService {
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    public String protect(StoreDO store, Long roomId, String targetMac, String command,
                          Supplier<String> nextMessageId) throws Exception {
        if (store == null || store.getId() == null || roomId == null) throw PcRoomCardPolicy.invalid("房卡目标上下文不完整");
        String mac = PcRoomCardPolicy.mac(targetMac);
        String code = PcRoomCardPolicy.hex(store.getCode(),12,"酒店标识");
        String cmd = PcRoomCardPolicy.hex(command,40,"房卡指令");
        if (!cmd.startsWith("A4") || !"000000".equals(cmd.substring(16,22))) throw PcRoomCardPolicy.invalid("单房卡指令范围异常");
        PcRoomCardPolicy.requireMode(cmd.substring(30,32));
        List<RoomDeviceBindDO> rows = roomDeviceBindMapper.selectActiveListByStoreId(store.getId());
        if (rows == null || rows.isEmpty()) throw PcRoomCardPolicy.invalid("门店门锁清单为空，不能确认单房范围");
        int targets=0;
        Set<String> peers=new LinkedHashSet<>(); Map<String,Long> owners=new HashMap<>();
        for (RoomDeviceBindDO row:rows) {
            if (!Objects.equals(store.getId(),row.getStoreId()) || Boolean.TRUE.equals(row.getDeleted())) continue;
            boolean lock=Integer.valueOf(1).equals(row.getDeviceType()) || Integer.valueOf(3).equals(row.getDeviceType())
                    || "MASTER_LOCK".equals(row.getBindRole());
            if (!lock) continue;
            String candidate=PcRoomCardPolicy.mac(row.getDeviceMac());
            if (row.getRoomId()==null || row.getRoomId()<=0) throw PcRoomCardPolicy.invalid("存在未明确房间归属的门锁，请先核对绑定");
            Long previous=owners.putIfAbsent(candidate,row.getRoomId());
            if (previous!=null && !previous.equals(row.getRoomId())) throw PcRoomCardPolicy.invalid("同一门锁MAC关联多个房间，已停止制卡");
            boolean target=Objects.equals(roomId,row.getRoomId()) && "MASTER_LOCK".equals(row.getBindRole())
                    && Integer.valueOf(1).equals(row.getPositionNo());
            if (target) { targets++; if (!mac.equals(candidate)) throw PcRoomCardPolicy.invalid("主门锁绑定已变化，请刷新后重新制卡"); }
            if (!mac.equals(candidate)) peers.add(candidate);
        }
        if (targets!=1) throw PcRoomCardPolicy.invalid("房间必须且只能有一条有效主门锁绑定");
        for (int attempt=0;attempt<32;attempt++) {
            String prefix=cmd.substring(0,32), pwd=LockUtil2.secret(prefix+mac+code);
            if (attempt==0 && !pwd.equalsIgnoreCase(cmd.substring(32,38))) throw PcRoomCardPolicy.invalid("校验码与当前目标门锁不一致");
            boolean collision=false;
            for (String peer:peers) if (pwd.equalsIgnoreCase(LockUtil2.secret(prefix+peer+code))) {collision=true;break;}
            if (!collision) return prefix+pwd+String.format(Locale.ROOT,"%02X",LockUtil2.calcCrc1("A4",prefix.substring(2)+pwd)&255);
            if (attempt<31) cmd="A4"+PcRoomCardPolicy.hex(nextMessageId.get(),6,"消息序号")+cmd.substring(8);
        }
        throw PcRoomCardPolicy.invalid("单房卡校验码冲突，已停止制卡，请联系技术人员");
    }
}
