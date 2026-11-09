package com.nexloko.lkl.module.hotel.service.iot.appgateway;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotUpgradeReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotUpgradeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.iot.gateway.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.business.GatewayPhysicalBindingService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * B端控制入口：只做协议参数验证、目标设备及门店归属校验、业务编排。
 * 真正命令创建/0x50组帧/MQTT发布/MongoDB审计仍通过现有 SelfIotDeviceService
 * -> GatewayCommandService -> SelfIotCommandRecordService -> Dispatcher，避免重复实现。
 */
@Service
public class AppGatewayMqttCommandService {

    @Resource private SelfIotDeviceService selfIotDeviceService;
    @Resource private GatewayPhysicalBindingService physicalBindingService;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private StorePermissionHelper storePermissionHelper;

    public SelfIotMqttCommandRespVO send(int type, int subType, AppGatewayCommandReqVO req) {
        RoomDeviceBindDO gateway = requireGateway(req.getStoreId(), req.getGatewayDeviceId());
        if (!isSupported(type, subType)) throw new IllegalArgumentException("不支持的网关协议指令");
        if (type == 0xF0 && subType == 0x04) {
            throw new IllegalArgumentException("F0/04必须使用/f0/04/bind或/f0/04/unbind，禁止绕过物理绑定业务服务");
        }
        if (type == 0xF1 && subType == 0x09) {
            throw new IllegalArgumentException("F1/09必须使用/f1/09，提供versionId由OTA业务服务验证固件");
        }
        if ((type == 0xF1 && subType == 0x03 || type == 0xF2 && (subType == 0x10 || subType == 0x11))
                && !Boolean.TRUE.equals(req.getConfirmHighRisk())) {
            throw new IllegalArgumentException("此指令可能导致断电、重启或恢复出厂，必须confirmHighRisk=true");
        }
        String contentHex = resolveContent(type, subType, req);
        validateContent(type, subType, contentHex);

        Long bindId = gateway.getId();
        if (type == 0xF3 && subType == 0x01) {
            RoomDeviceBindDO child = requireChild(req.getStoreId(), req.getGatewayDeviceId(), gateway, req.getTargetDeviceId());
            bindId = child.getId();
            // contentHex入参只含门锁内部指令，网关负责在外层加6B真实门锁MAC。
            contentHex = normalizeMac(child.getDeviceMac()) + contentHex;
        }
        SelfIotMqttCommandReqVO command = new SelfIotMqttCommandReqVO();
        command.setBindId(bindId);
        command.setCmdType(String.format("%02X", type));
        command.setCmdSubType(String.format("%02X", subType));
        command.setContentHex(contentHex);
        command.setExpireSeconds(req.getExpireSeconds() == null ? 120 : req.getExpireSeconds());
        return selfIotDeviceService.sendMqttCommand(command);
    }

    /** 两个F0指令同一数据库事务：任一命令创建失败则一起回滚，统一提交后才发布。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, SelfIotMqttCommandRespVO> wifiConfig(AppGatewayWifiConfigReqVO req) {
        requireGateway(req.getStoreId(), req.getGatewayDeviceId());
        validateText(req.getWifiName(), 32, "wifiName");
        validateText(req.getWifiPassword(), 32, "wifiPassword");
        AppGatewayCommandReqVO ssid = base(req.getStoreId(), req.getGatewayDeviceId());
        ssid.setContentText(req.getWifiName());
        AppGatewayCommandReqVO password = base(req.getStoreId(), req.getGatewayDeviceId());
        password.setContentText(req.getWifiPassword());
        Map<String, SelfIotMqttCommandRespVO> result = new LinkedHashMap<>();
        result.put("wifiName", send(0xF0, 0x01, ssid));
        result.put("wifiPassword", send(0xF0, 0x02, password));
        return result;
    }

    public List<GatewayPhysicalBindingService.Submission> physical(boolean bind, AppGatewayPhysicalReqVO req) {
        requireGateway(req.getStoreId(), req.getGatewayDeviceId());
        return bind ? physicalBindingService.bind(req.getGatewayDeviceId(), req.getChildDeviceIds())
                : physicalBindingService.unbind(req.getGatewayDeviceId(), req.getChildDeviceIds());
    }

    public SelfIotUpgradeRespVO upgrade(AppGatewayUpgradeReqVO req) {
        requireGateway(req.getStoreId(), req.getGatewayDeviceId());
        SelfIotUpgradeReqVO upgrade = new SelfIotUpgradeReqVO();
        upgrade.setDeviceId(req.getGatewayDeviceId());
        upgrade.setVersionId(req.getVersionId());
        return selfIotDeviceService.upgrade(upgrade);
    }

    public AppGatewayCommandStatusRespVO status(Long storeId, Long gatewayDeviceId, String commandNo) {
        RoomDeviceBindDO gateway = requireGateway(storeId, gatewayDeviceId);
        SelfIotCommandDO command = commandMapper.selectByCommandNo(commandNo);
        if (command == null || !Objects.equals(command.getStoreId(), storeId)
                || !Objects.equals(command.getGatewayDeviceId(), gatewayDeviceId)
                || !normalizeMac(gateway.getDeviceMac()).equals(normalizeMac(command.getGatewayMac()))) {
            throw new IllegalArgumentException("命令不存在或无权限查看");
        }
        AppGatewayCommandStatusRespVO resp = new AppGatewayCommandStatusRespVO();
        resp.setCommandNo(command.getCommandNo());
        resp.setProtocolCommandId(command.getProtocolCommandId());
        resp.setStatus(command.getStatus());
        resp.setAckMode(command.getAckMode());
        resp.setResultCode(command.getResultCode());
        resp.setResultMsg(command.getResultMsg());
        resp.setSendTime(command.getSendTime());
        resp.setAckTime(command.getAckTime());
        resp.setExpireTime(command.getExpireTime());
        return resp;
    }

    private AppGatewayCommandReqVO base(Long storeId, Long gatewayDeviceId) {
        AppGatewayCommandReqVO result = new AppGatewayCommandReqVO();
        result.setStoreId(storeId);
        result.setGatewayDeviceId(gatewayDeviceId);
        return result;
    }

    private RoomDeviceBindDO requireGateway(Long storeId, Long gatewayDeviceId) {
        if (storeId == null || gatewayDeviceId == null) throw new IllegalArgumentException("storeId/gatewayDeviceId不能为空");
        if (!storePermissionHelper.hasStorePermission(storeId)) throw new IllegalArgumentException("当前账号无该门店操作权限");
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceId(gatewayDeviceId);
        if (bind == null || !Objects.equals(bind.getStoreId(), storeId)
                || !Integer.valueOf(7).equals(bind.getDeviceType())) {
            throw new IllegalArgumentException("网关不存在、未绑定或不属于当前门店");
        }
        DeviceDO gateway = deviceMapper.selectById(gatewayDeviceId);
        if (gateway == null || Boolean.TRUE.equals(gateway.getDeleted())
                || !Integer.valueOf(7).equals(gateway.getDeviceType())
                || !normalizeMac(gateway.getDeviceMac()).equals(normalizeMac(bind.getDeviceMac()))) {
            throw new IllegalArgumentException("网关设备主数据无效或MAC不一致");
        }
        return bind;
    }

    private RoomDeviceBindDO requireChild(Long storeId, Long gatewayDeviceId,
                                          RoomDeviceBindDO gateway, Long targetDeviceId) {
        if (targetDeviceId == null) throw new IllegalArgumentException("F3/01必须传入targetDeviceId");
        RoomDeviceBindDO child = roomDeviceBindMapper.selectActiveByDeviceId(targetDeviceId);
        if (child == null || !Objects.equals(child.getStoreId(), storeId)
                || !Integer.valueOf(1).equals(child.getDeviceType())
                || (child.getGatewayDeviceId() != null && !Objects.equals(child.getGatewayDeviceId(), gatewayDeviceId))
                || !Objects.equals(child.getGatewayBindId(), gateway.getId())) {
            throw new IllegalArgumentException("目标门锁未与本门店网关建立有效业务绑定");
        }
        return child;
    }

    private boolean isSupported(int type, int subType) {
        if (type == 0xF0) return subType >= 0x01 && subType <= 0x1A;
        if (type == 0xF1) return subType >= 0x01 && subType <= 0x0A;
        if (type == 0xF2) return subType == 0x01 || subType == 0x02 || subType == 0x03
                || subType == 0x10 || subType == 0x11;
        return type == 0xF3 && (subType == 0x01 || subType == 0x02);
    }

    private String resolveContent(int type, int subType, AppGatewayCommandReqVO req) {
        if (type == 0xF0 && subType == 0x05 && req.getSlotNo() != null) {
            if (req.getContentHex() != null || req.getContentText() != null)
                throw new IllegalArgumentException("F0/05的slotNo+targetMac不能与contentHex/text混用");
            return String.format("%02X", req.getSlotNo()) + normalizeMac(req.getTargetMac());
        }
        if (req.getContentText() != null) {
            if (req.getContentHex() != null) throw new IllegalArgumentException("contentHex与contentText只能选择一个");
            if (type != 0xF0 || !(subType == 0x01 || subType == 0x02 || subType == 0x03))
                throw new IllegalArgumentException("只有F0/01、02、03支持contentText");
            return LklHexUtils.toHex(req.getContentText().getBytes(StandardCharsets.UTF_8));
        }
        return canonicalHex(req.getContentHex());
    }

    private void validateContent(int type, int sub, String hex) {
        int length = hex.length() / 2;
        if (length > 255) throw new IllegalArgumentException("协议content不得超过255B");
        if (type == 0xF0) {
            switch (sub) {
                case 0x01: case 0x02: requireLength(length, 1, 32, type, sub); break;
                case 0x03: requireLength(length, 1, 255, type, sub); break;
                case 0x05:
                    requireLength(length, 7, 7, type, sub);
                    int slot = Integer.parseInt(hex.substring(0, 2), 16);
                    if (slot < 1 || slot > 0x2A) throw new IllegalArgumentException("F0/05槽位只允许01~2A");
                    break;
                case 0x06: case 0x07: case 0x11: case 0x12:
                    requireLength(length, 1, 1, type, sub);
                    requireOneOf(hex, "01", "FF"); break;
                case 0x08:
                    requireLength(length, 1, 1, type, sub);
                    if (Integer.parseInt(hex, 16) > 0x0F) throw new IllegalArgumentException("F0/08读卡扇区仅00~0F");
                    break;
                case 0x09: case 0x15: requireLength(length, 6, 6, type, sub); break;
                case 0x0A: case 0x0B: case 0x0C: case 0x0D: case 0x0E: case 0x0F: case 0x10:
                    requireLength(length, 1, 1, type, sub); break;
                case 0x13: case 0x14: requireLength(length, 4, 4, type, sub); break;
                case 0x16: case 0x17: case 0x18: case 0x19: case 0x1A:
                    requireLength(length, 1, 255, type, sub); break;
                default: throw new IllegalArgumentException("不支持F0/" + String.format("%02X", sub));
            }
        } else if (type == 0xF1) {
            switch (sub) {
                case 0x01:
                    if (length != 1 && length != 5) throw new IllegalArgumentException("F1/01 content必须为1B或5B");
                    if (!hex.startsWith("00") && !hex.startsWith("01")) throw new IllegalArgumentException("F1/01取电标记必须00或01");
                    break;
                case 0x02: requireLength(length, 8, 8, type, sub); break;
                case 0x03: requireFixed(hex, "00", type, sub); break;
                case 0x04: requireFixed(hex, "01", type, sub); break;
                case 0x05: case 0x06: requireLength(length, 1, 1, type, sub); requireOneOf(hex, "00", "01"); break;
                case 0x07: requireFixed(hex, "01", type, sub); break;
                case 0x08:
                    requireLength(length, 1, 1, type, sub);
                    if ("00".equals(hex)) throw new IllegalArgumentException("F1/08语音序号仅01~FF");
                    break;
                case 0x0A: requireLength(length, 0, 0, type, sub); break; // 服务端生成中国时间编码
                default: throw new IllegalArgumentException("F1/09必须通过OTA业务接口发送");
            }
        } else if (type == 0xF2) {
            switch (sub) {
                case 0x01: case 0x03: requireFixed(hex, "FF", type, sub); break;
                case 0x02:
                    requireLength(length, 2, 2, type, sub);
                    if (!hex.startsWith("F0") || Integer.parseInt(hex.substring(2), 16) < 1
                            || Integer.parseInt(hex.substring(2), 16) > 0x1A)
                        throw new IllegalArgumentException("F2/02仅支持已定义F0配置项01~1A，如F001");
                    break;
                case 0x10: case 0x11: requireFixed(hex, "01", type, sub); break;
                default: throw new IllegalArgumentException("不支持F2子类型");
            }
        } else if (type == 0xF3) {
            if (sub == 0x01) requireLength(length, 1, 249, type, sub); // 另加6B门锁MAC
            else if (sub == 0x02) requireLength(length, 1, 255, type, sub);
        }
    }

    private void requireLength(int length, int min, int max, int type, int sub) {
        if (length < min || length > max)
            throw new IllegalArgumentException(String.format("%02X/%02X content长度应为%d~%dB，实际%dB", type, sub, min, max, length));
    }

    private void requireFixed(String value, String fixed, int type, int sub) {
        if (!fixed.equals(value)) throw new IllegalArgumentException(String.format("%02X/%02X content固定为%s", type, sub, fixed));
    }

    private void requireOneOf(String value, String... candidates) {
        if (!Arrays.asList(candidates).contains(value)) throw new IllegalArgumentException("content值不在协议允许范围内：" + value);
    }

    private void validateText(String value, int max, String field) {
        if (value == null || value.isEmpty() || value.getBytes(StandardCharsets.UTF_8).length > max)
            throw new IllegalArgumentException(field + "不能为空，UTF-8编码最长" + max + "字节");
    }

    private String canonicalHex(String hex) {
        if (hex == null) return "";
        String result = hex.trim().replace(" ", "").replace(":", "").toUpperCase();
        if (result.startsWith("0X")) result = result.substring(2);
        if ((result.length() & 1) != 0 || !result.matches("[0-9A-F]*"))
            throw new IllegalArgumentException("contentHex必须是偶数位的合法HEX字符");
        return result;
    }

    private String normalizeMac(String mac) {
        if (mac == null) throw new IllegalArgumentException("设备MAC不能为空");
        String result = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!result.matches("[0-9A-F]{12}")) throw new IllegalArgumentException("MAC必须是12位HEX");
        return result;
    }
}
