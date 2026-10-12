package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfRemoteUnlockConfigDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfRemoteLockDeviceConfigDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockDeviceConfigMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteLockMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfRemoteUnlockConfigMapper;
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
    @Autowired private SelfRemoteUnlockConfigMapper selfRemoteUnlockConfigMapper;
    @Autowired private SelfRemoteLockDeviceConfigMapper deviceConfigMapper;
    @Autowired private SelfIotCommandMapper commandMapper;
    @Autowired private SelfIotDeviceEventMapper eventMapper;
    @Autowired private IotDeviceAuthMapper authMapper;
    @Autowired private StorePermissionHelper scope;
    @Autowired private GatewayOnlineGuardService onlineGuard;
    @Autowired private GatewayCommandService commandService;
    @Autowired private SelfIotGatewayDispatchProperties gatewayDispatch;
    @Autowired private StringRedisTemplate redis;
    /** 默认停用，待 BLE A4 20B 校验算法+固件B0/B1回包实测后打开。 */
    @Value("${lkl.self-iot.remote-unlock.enabled:false}") private boolean globallyEnabled;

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
        SelfRemoteUnlockConfigDO cfg=selfRemoteUnlockConfigMapper.selectById(storeId);
        if(!isEnabled(cfg)) throw new IllegalStateException("自有门锁A4协议尚未完成现场验收，远程开锁已安全禁用");
        SelfRemoteLockDeviceConfigDO lockConfig=deviceConfigMapper.selectById(lockDeviceId);
        if(lockConfig==null || !Objects.equals(lockConfig.getStoreId(),storeId)
                || !Integer.valueOf(1).equals(lockConfig.getProtocolVerified())
                || !Integer.valueOf(1).equals(lockConfig.getSequenceVerified())
                || lockConfig.getBaseId()==null || lockConfig.getBaseId()<0 || lockConfig.getBaseId()>0xFFFFFFFFL
                || lockConfig.getBuildingMask()==null || lockConfig.getBuildingMask()<0 || lockConfig.getBuildingMask()>255
                || lockConfig.getFloorMask()==null || lockConfig.getFloorMask()<0 || lockConfig.getFloorMask()>65535)
            throw new IllegalStateException("目标门锁缺少已实锁验证的基准ID/楼栋楼层配置和BLE序号同步，禁止发送A4");
        if(cfg.getMaxExpirySeconds()==null || cfg.getMaxExpirySeconds()<1 || cfg.getMaxExpirySeconds()>30)
            throw new IllegalStateException("开锁有效期配置非法(1~30秒)");
        IotDeviceAuthDO auth=authMapper.selectByDeviceDbId(selected.getGatewayDeviceId());
        if(auth==null || !Integer.valueOf(1).equals(auth.getAuthStatus()) || auth.getProductKey()==null)
            throw new IllegalStateException("网关MQTT三元组不可用");
        requireGatewayProductMatchesDispatcher(auth.getProductKey());
        onlineGuard.requireOnline(auth.getProductKey(),selected.getGatewayMac());
        // 同一把锁设置短暂的服务端冷却窗口，防止浏览器多开/重复点击触发多条不可幂等开锁。
        Boolean acquired=redis.opsForValue().setIfAbsent(
                "lkl:lock:remote:cooldown:"+selected.getLockMac(), "1", Duration.ofSeconds(5));
        if(!Boolean.TRUE.equals(acquired)) throw new IllegalStateException("5秒内同一门锁已有开锁请求，请查询执行结果后再操作");
        // BLE 3B 序号使用 Redis 原子增量，Redis不可用时直接失败，不降级本地计数器。
        // 必须存在已人工核实并初始化的序号基线。Redis重启/淘汰丢失此key时，不允许INCR默默从1重建。
        // Lua中EXISTS+INCR为同一原子操作；-1表示无基线，人工重新同步后才能恢复开锁。
        org.springframework.data.redis.core.script.DefaultRedisScript<Long> nextSequenceScript =
                new org.springframework.data.redis.core.script.DefaultRedisScript<>(
                        "if redis.call('EXISTS', KEYS[1]) == 0 then return -1 end return redis.call('INCR', KEYS[1])",
                        Long.class);
        Long seq=redis.execute(nextSequenceScript,
                Collections.singletonList("lkl:lock:ble-a4:seq:"+selected.getLockMac()));
        if(seq==null || seq<1 || seq>0xFFFFFFL)
            throw new IllegalStateException("门锁A4序号基线缺失/超限或Redis不可用，必须重新核对固件序号后人工同步");
        byte[] inner=BleA4UnlockCodec.build(selected.getLockMac(),cfg.getStoreMarkerHex(),seq,
                Instant.now().getEpochSecond(),cfg.getMaxExpirySeconds(),emergency,
                lockConfig.getBaseId(),lockConfig.getBuildingMask(),lockConfig.getFloorMask());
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
        req.setExpireSeconds(Math.min(cfg.getMaxExpirySeconds(),30));
        req.setResultMsg("远程开锁请求已受理；仅设备真实回执可证明物理开门");
        Map<String,Object> metadata=new LinkedHashMap<>();
        metadata.put("operatorUserId",SecurityFrameworkUtils.getLoginUserId());
        metadata.put("mode",emergency?"EMERGENCY":"NORMAL");
        metadata.put("bleSequence",seq);
        metadata.put("lockDeviceId",lockDeviceId);
        metadata.put("verifiedBaseId",lockConfig.getBaseId());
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
        SelfRemoteUnlockConfigDO cfg = evaluateUnlock ? selfRemoteUnlockConfigMapper.selectById(storeId) : null;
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
                SelfRemoteLockDeviceConfigDO deviceCfg = deviceConfigMapper.selectById(row.getLockDeviceId());
                List<String> blocked = unlockBlockReasons(storeId, row.getLockMac(), cfg, deviceCfg);
                row.setUnlockEnabled(blocked.isEmpty());
                row.setUnlockDisabledReason(String.join("；", blocked));
            }
            result.add(row);
        }
        return result;
    }
    /**
     * 开锁前置校验单一来源：列表展示的按钮状态与真正调用开锁接口保持一致。
     * 仅返回可供管理者修复的配置错误，不返回门店标识、协议密钥或Redis序号的具体值。
     * 注意：真实下发仍需要重新检查设备状态、Redis Lua原子自增及网关连接。
     */
    private List<String> unlockBlockReasons(Long storeId, String lockMac,
                                            SelfRemoteUnlockConfigDO cfg,
                                            SelfRemoteLockDeviceConfigDO deviceCfg) {
        List<String> reasons = new ArrayList<>();
        if (!globallyEnabled)
            reasons.add("后台远程开锁总开关未开启（lkl.self-iot.remote-unlock.enabled）");
        if (cfg == null) {
            reasons.add("当前门店未配置远程开锁参数");
        } else {
            if (!Integer.valueOf(1).equals(cfg.getEnabled())) reasons.add("当前门店远程开锁未启用");
            if (!Integer.valueOf(1).equals(cfg.getProtocolVerified())) reasons.add("门店BLE A4协议尚未实锁验收");
            if (cfg.getStoreMarkerHex() == null || !cfg.getStoreMarkerHex().matches("(?i)[0-9a-f]{12}"))
                reasons.add("门店标识未设置或不是12位十六进制");
            if (cfg.getMaxExpirySeconds() == null || cfg.getMaxExpirySeconds() < 1 || cfg.getMaxExpirySeconds() > 30)
                reasons.add("开锁有效期必须为1~30秒");
        }
        if (deviceCfg == null) {
            reasons.add("门锁独立协议配置不存在");
        } else {
            if (!Objects.equals(deviceCfg.getStoreId(), storeId)) reasons.add("门锁协议配置所属门店不一致");
            if (!Integer.valueOf(1).equals(deviceCfg.getProtocolVerified())) reasons.add("门锁BLE A4协议尚未实锁验收");
            if (!Integer.valueOf(1).equals(deviceCfg.getSequenceVerified())) reasons.add("门锁BLE指令序号尚未同步验收");
            if (deviceCfg.getBaseId() == null || deviceCfg.getBaseId() < 0 || deviceCfg.getBaseId() > 0xFFFFFFFFL)
                reasons.add("门锁基准ID缺失或超范围（0~FFFFFFFF）");
            if (deviceCfg.getBuildingMask() == null || deviceCfg.getBuildingMask() < 0 || deviceCfg.getBuildingMask() > 255)
                reasons.add("门锁楼栋权限位缺失或超范围（0~255）");
            if (deviceCfg.getFloorMask() == null || deviceCfg.getFloorMask() < 0 || deviceCfg.getFloorMask() > 65535)
                reasons.add("门锁楼层权限位缺失或超范围（0~65535）");
            // 不修改Redis数据；实际发送用EXISTS+INCR Lua避免并发和无基线重建。
            if (Integer.valueOf(1).equals(deviceCfg.getSequenceVerified())) {
                try {
                    String current = redis.opsForValue().get("lkl:lock:ble-a4:seq:" + lockMac);
                    if (current == null) {
                        reasons.add("Redis门锁BLE序号基线不存在，需现场重新同步");
                    } else {
                        long value = Long.parseLong(current);
                        if (value < 0 || value >= 0xFFFFFFL)
                            reasons.add("Redis门锁BLE序号基线已超范围，需现场重新同步");
                    }
                } catch (NumberFormatException ex) {
                    reasons.add("Redis门锁BLE序号基线格式非法");
                } catch (RuntimeException ex) {
                    reasons.add("无法读取Redis门锁BLE序号基线，请检查Redis连接");
                }
            }
        }
        return reasons;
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
    private boolean isEnabled(SelfRemoteUnlockConfigDO cfg){
        return globallyEnabled && cfg!=null && Integer.valueOf(1).equals(cfg.getEnabled()) &&
               Integer.valueOf(1).equals(cfg.getProtocolVerified()) && cfg.getStoreMarkerHex()!=null &&
               cfg.getStoreMarkerHex().matches("(?i)[0-9a-f]{12}");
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
