package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Instant;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 自有MQTT门锁正式业务：严格的房间关系、源隔离、网关会话、门锁BLE状态校验。
 * HTTP返回只代表创建/投递命令，绝不代表门锁真正开门成功。
 */
@Service
public class SelfRemoteLockServiceImpl implements SelfRemoteLockService {
    @Value("${lkl.self-iot.remote-unlock.ble-max-age-seconds:960}") private long lockAliveSeconds; // 5分钟状态心跳约3周期 + 缓冲
    /**
     * 自有门锁正式业务的专用 Mapper。
     * 不能命名为 roomMapper：该名称已被房间模块 RoomMapper Bean 占用，
     * 此类依赖统一使用 @Autowired 按类型注入，避免旧的按名称注入造成跨模块 Bean 冲突。
     */
    @Autowired private SelfRemoteLockMapper selfRemoteLockMapper;
    @Autowired private StoreMapper storeMapper;
    @Autowired private SelfRemoteLockSequenceService sequenceService;
    @Autowired private SelfIotCommandMapper commandMapper;
    @Autowired private SelfIotDeviceEventMapper eventMapper;
    @Autowired private IotDeviceAuthMapper authMapper;
    @Autowired private StorePermissionHelper scope;
    @Autowired private GatewayOnlineGuardService onlineGuard;
    @Autowired private GatewayCommandService commandService;
    @Autowired private SelfIotGatewayDispatchProperties gatewayDispatch;
    @Autowired private StringRedisTemplate redis;
    /** 可选的运维紧急停用开关。无须配置门店/门锁额外协议表；默认启用。 */
    @Value("${lkl.self-iot.remote-unlock.enabled:true}")
    private boolean globallyEnabled;
    private static final int UNLOCK_VALID_SECONDS = 10;

    @Override
    public Map<Long, SelfRemoteLockAvailability> listRoomAvailability(Long storeId, List<Long> roomIds) {
        requireStore(storeId);
        if(roomIds==null || roomIds.size()>200) throw new IllegalArgumentException("房间批量查询最多200条");
        Map<Long, SelfRemoteLockAvailability> out=new LinkedHashMap<>();
        Map<String,Boolean> onlineCache=new HashMap<>();
        for(Long roomId:new LinkedHashSet<>(roomIds)) {
            if(roomId==null || roomId<=0) continue;
            SelfRemoteLockAvailability item=new SelfRemoteLockAvailability();
            item.setSelf(!readyRoomDevices(storeId,roomId,onlineCache,false).isEmpty());
            item.setBeancomm(selfRemoteLockMapper.countOnlineBeancomm(storeId,roomId)>0);
            out.put(roomId,item);
        }
        return out;
    }

    @Override
    public List<SelfRemoteLockView> listRoomDevices(Long storeId, Long roomId) {
        requireStore(storeId);
        if(roomId==null || roomId<=0) throw new IllegalArgumentException("roomId必填");
        return readyRoomDevices(storeId,roomId,new HashMap<>(),true);
    }

    @Override
    public SelfRemoteLockSubmitResp unlock(Long storeId, Long roomId, Long lockDeviceId, boolean emergency) {
        requireStore(storeId);
        if(roomId==null || lockDeviceId==null || roomId<=0 || lockDeviceId<=0)
            throw new IllegalArgumentException("roomId与lockDeviceId必须是合法正数");
        // 每次开锁重新查询，杜绝相信浏览器中的可见按钮、绑定ID或在线快照。
        SelfRemoteLockView selected=null;
        for(SelfRemoteLockView candidate:readyRoomDevices(storeId,roomId,new HashMap<>(),true)) {
            if(Objects.equals(candidate.getLockDeviceId(),lockDeviceId)) {
                if(selected!=null) throw new IllegalStateException("同一门锁出现多条有效物理拓扑，禁止开锁");
                selected=candidate;
            }
        }
        if(selected==null) throw new IllegalStateException("房间无有效自有网关+门锁BLE在线绑定关系，禁止开锁");
        if (!selected.isUnlockEnabled())
            throw new IllegalStateException("当前门锁暂不可远程开锁：" + selected.getUnlockDisabledReason());
        // 小程序同源数据：门店码就是 h_store.code，基准ID来自 h_store.baseIdCustomer。
        // 不再依赖任何“独立的远程开锁门店配置/设备协议配置”表。
        StoreDO store=storeMapper.selectByIdAndDeletedFalse(storeId);
        List<String> dataIssues=unlockBlockReasons(store);
        if(!dataIssues.isEmpty()) throw new IllegalStateException("远程开锁前置检查失败："+String.join("；",dataIssues));
        String storeMarker=store.getCode().trim().toUpperCase(Locale.ROOT);
        long baseId=readStoreBaseId(store);
        IotDeviceAuthDO auth=authMapper.selectByDeviceDbId(selected.getGatewayDeviceId());
        if(auth==null || !Integer.valueOf(1).equals(auth.getAuthStatus()) || auth.getProductKey()==null)
            throw new IllegalStateException("网关MQTT三元组不可用");
        requireGatewayProductMatchesDispatcher(auth.getProductKey());
        onlineGuard.requireOnline(auth.getProductKey(),selected.getGatewayMac());
        // 同一把锁设置短暂的服务端冷却窗口，防止浏览器多开/重复点击触发多条不可幂等开锁。
        Boolean acquired=redis.opsForValue().setIfAbsent(
                "lkl:lock:remote:cooldown:"+selected.getLockMac(), "1", Duration.ofSeconds(5));
        if(!Boolean.TRUE.equals(acquired)) throw new IllegalStateException("5秒内同一门锁已有开锁请求，请查询执行结果后再操作");
        // 复用 h_room.deviceNumber。使用单独 REQUIRES_NEW 事务完成原子序号递增与提交，
        // 避免多后台实例并发生成重复序号，并防止后续 MQTT 发布异常导致数据库序号回滚重用。
        String bleSequenceHex=sequenceService.nextSequenceHex(storeId,roomId);
        long seq=Long.parseLong(bleSequenceHex,16);
        byte[] inner=BleA4UnlockCodec.build(selected.getLockMac(),storeMarker,seq,
                Instant.now().getEpochSecond(),UNLOCK_VALID_SECONDS,emergency,
                baseId,0,0);
        // 使用公共GatewayCommandService动态组帧，不能携带预先拼接的外层commandId。
        String fullContent=selected.getLockMac()+BleA4UnlockCodec.hex(inner);
        GatewayDynamicCommandRequest req=new GatewayDynamicCommandRequest();
        req.setStoreId(storeId);
        req.setRoomId(roomId);
        req.setBindId(selected.getLockBindId());
        req.setDeviceId(selected.getLockDeviceId());
        req.setDeviceMac(selected.getLockMac());
        req.setGatewayDeviceId(selected.getGatewayDeviceId());
        req.setGatewayMac(selected.getGatewayMac());
        req.setCommandType("BLE_REMOTE_UNLOCK");
        req.setCommandName(emergency?"自有门锁-应急开门":"自有门锁-普通开门");
        req.setAction(emergency?"remote_emergency_unlock":"remote_normal_unlock");
        req.setSourceType("BUSINESS");
        req.setCmdTypeHex("F3");
        req.setCmdSubTypeHex("01");
        req.setContentHex(fullContent);
        req.setExpireSeconds(UNLOCK_VALID_SECONDS);
        req.setResultMsg("远程开锁请求已受理；仅设备真实回执可证明物理开门");
        Map<String,Object> metadata=new LinkedHashMap<>();
        metadata.put("operatorUserId",SecurityFrameworkUtils.getLoginUserId());
        metadata.put("mode",emergency?"EMERGENCY":"NORMAL");
        metadata.put("bleSequence",seq);
        metadata.put("lockDeviceId",lockDeviceId);
        metadata.put("verifiedBaseId",baseId);
        metadata.put("bleSequenceHex",bleSequenceHex);
        metadata.put("validSeconds",UNLOCK_VALID_SECONDS);
        metadata.put("protocolProfile","BLE_A4_20B_F3_01");
        req.setBusinessMetadata(metadata);
        GatewayDynamicCommandResult sent=commandService.submitDynamic(req);
        SelfRemoteLockSubmitResp result=new SelfRemoteLockSubmitResp();
        result.setCommandNo(sent.getPersistedCommand().getCommandNo());
        result.setProtocolCommandId(sent.getPersistedCommand().getProtocolCommandId());
        result.setState("SUBMITTED_NOT_PHYSICAL_SUCCESS");
        result.setMessage("开锁命令已提交，不代表门锁已打开；请通过B0/B1日志确认");
        return result;
    }

    private List<SelfRemoteLockView> readyRoomDevices(Long storeId, Long roomId,
                                                      Map<String, Boolean> onlineCache, boolean evaluateUnlock){
        List<SelfRemoteLockView> result=new ArrayList<>();
        // 入口批量查询只需要物理拓扑与在线状态，不读取门锁的Redis序号，避免200间房高频查Redis。
        StoreDO store = evaluateUnlock ? storeMapper.selectByIdAndDeletedFalse(storeId) : null;
        for(SelfRemoteLockView row:selfRemoteLockMapper.selectRoomCandidates(storeId,roomId)) {
            if(row.getGatewayDeviceId()==null || row.getLockDeviceId()==null ||
                    row.getGatewayMac()==null || row.getLockMac()==null ||
                    !row.getGatewayMac().matches("(?i)[0-9a-f]{12}") ||
                    !row.getLockMac().matches("(?i)[0-9a-f]{12}")) continue;
            // 必须明确由网关报告此门锁BLE已连接；无报告、不新鲜都视为离线。
            if(!Integer.valueOf(1).equals(row.getLockOnline()) || row.getLockLastSeenTime()==null ||
                    row.getLockLastSeenTime().isBefore(LocalDateTime.now().minusSeconds(Math.max(60,lockAliveSeconds))) ||
                    row.getLockLastSeenTime().isAfter(LocalDateTime.now().plusMinutes(1)))continue;
            IotDeviceAuthDO auth=authMapper.selectByDeviceDbId(row.getGatewayDeviceId());
            if(auth==null || !Integer.valueOf(1).equals(auth.getAuthStatus()) || auth.getProductKey()==null)continue;
            if(!isGatewayProductMatched(auth.getProductKey()))continue;
            String key=auth.getProductKey()+":"+row.getGatewayMac();
            boolean online=onlineCache.computeIfAbsent(key,k->{
                try{return onlineGuard.query(auth.getProductKey(),row.getGatewayMac()).isOnline();}
                catch(Exception ex){return false;}
            });
            if(!online)continue;
            row.setReady(true);
            if (evaluateUnlock) {
                List<String> blocked = unlockBlockReasons(store);
                row.setUnlockEnabled(blocked.isEmpty());
                row.setUnlockDisabledReason(String.join("；", blocked));
            }
            result.add(row);
        }
        return result;
    }
    /** 只检查现有门店档案与运维熔断开关，不要求远程开锁专属配置。 */
    private List<String> unlockBlockReasons(StoreDO store) {
        List<String> reasons=new ArrayList<>();
        if(!globallyEnabled) reasons.add("后台远程开锁已被运维紧急停用");
        if(store==null){reasons.add("门店档案不存在或已删除");return reasons;}
        if(store.getCode()==null || !store.getCode().trim().matches("(?i)[0-9a-f]{12}"))
            reasons.add("门店原有标识h_store.code无效，无法生成BLE校验密码");
        String base=cleanHex(store.getBaseIdCustomer());
        if(!base.isEmpty() && (base.length()>8 || !base.matches("(?i)[0-9a-f]{1,8}")))
            reasons.add("门店已有客户基准ID格式错误");
        return reasons;
    }
    private long readStoreBaseId(StoreDO store){
        String base=cleanHex(store.getBaseIdCustomer());
        // 与 profileapi APPController A4 分支一致：未设置时使用 00000000。
        // 若门锁当前实际基准ID比零大，门锁将通过 B0 E6 拒绝开锁；不可伪造成功。
        return base.isEmpty()?0L:Long.parseLong(base,16);
    }
    private String cleanHex(String source){
        if(source==null)return "";
        String s=source.trim();
        if(s.startsWith("0x") || s.startsWith("0X"))s=s.substring(2);
        return s.toUpperCase(Locale.ROOT);
    }

    private boolean isGatewayProductMatched(String productKey){
        return "mqtt".equalsIgnoreCase(gatewayDispatch.getChannel()) &&
            gatewayDispatch.getProductKey()!=null &&
            gatewayDispatch.getProductKey().equalsIgnoreCase(productKey);
    }
    private void requireGatewayProductMatchesDispatcher(String productKey){
        if(!isGatewayProductMatched(productKey))
            throw new IllegalStateException("当前网关认证productKey与MQTT Dispatcher主题配置不一致，禁止向错误产品Topic下发");
    }
    /** 查看本次B0反馈。B1日志不带下发的A4序号，不可用B1推断本次操作成功。 */
    @Override
    @SuppressWarnings("unchecked")
    public SelfRemoteLockStatus status(String commandNo) {
        SelfIotCommandDO command=commandMapper.selectByCommandNo(commandNo);
        if(command==null || !("remote_normal_unlock".equals(command.getAction())
                || "remote_emergency_unlock".equals(command.getAction())))
            throw new IllegalStateException("远程开锁命令不存在");
        requireStore(command.getStoreId());
        SelfRemoteLockStatus status=new SelfRemoteLockStatus();
        status.setCommandNo(commandNo);
        status.setState("NO_MATCHED_B0_YET");
        status.setMessage("尚无匹配该次开锁的门锁B0结果；不能认定已开门");
        Map<String,Object> req=JsonUtils.parseObject(command.getPayloadJson(), Map.class);
        Object metaValue=req==null?null:req.get("businessMetadata");
        if(!(metaValue instanceof Map)) return status;
        Map<String,Object> meta=(Map<String,Object>)metaValue;
        Object seqObj=meta.get("bleSequence");
        if(seqObj==null) return status;
        long targetSeq;
        try {targetSeq=Long.parseLong(String.valueOf(seqObj));} catch(NumberFormatException ex){return status;}
        // 只检查网关、门锁、序号、接收时间都匹配的B0，绝不把一个房间的B1开门日志认成本轮成功。
        if(command.getCreateTime()==null) return status;
        LocalDateTime since=command.getCreateTime().minusSeconds(1);
        List<SelfIotDeviceEventDO> events=eventMapper.selectList(new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getGatewayMac,command.getGatewayMac())
                .eq(SelfIotDeviceEventDO::getLogType,"C4")
                .eq(SelfIotDeviceEventDO::getLogSubType,"01")
                .ge(SelfIotDeviceEventDO::getReceiveTime,since)
                .le(SelfIotDeviceEventDO::getReceiveTime,command.getCreateTime().plusSeconds(120))
                .eq(SelfIotDeviceEventDO::getDeleted,false)
                .orderByDesc(SelfIotDeviceEventDO::getId).last("LIMIT 200"));
        for(SelfIotDeviceEventDO event:events){
            BleLockReplyCodec.B0 reply=BleLockReplyCodec.decodeB0(event.getContentHex(),command.getDeviceMac());
            if(reply==null || reply.getInstruction()!=0xA4 || reply.getSequence()!=targetSeq)continue;
            status.setB0EventId(event.getId());
            status.setDeviceResultCode(String.format("%02X",reply.getResultCode()));
            status.setState(reply.getResultCode()==1?"B0_EXECUTION_SUCCESS":"B0_EXECUTION_FAILED");
            status.setMessage(reply.getResultCode()==1
                    ? "门锁B0报告执行成功；B1物理日志尚未与本次命令唯一关联"
                    : "门锁B0报告执行失败，代码="+status.getDeviceResultCode());
            return status;
        }
        return status;
    }

    private void requireStore(Long storeId){
        if(storeId==null || storeId<=0 || !scope.hasStorePermission(storeId))
            throw new IllegalStateException("无权操作当前门店");
    }
}
