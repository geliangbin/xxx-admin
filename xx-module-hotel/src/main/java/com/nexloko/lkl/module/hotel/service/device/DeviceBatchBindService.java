package com.nexloko.lkl.module.hotel.service.device;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomBindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBatchBindReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBatchBindRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBatchBindResultVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.storeproduct.StoreProductMapper;
import com.nexloko.lkl.module.hotel.enums.RoomDeviceBindRoleEnum;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotProductManagementService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 小程序拍照识别 MAC 后的批量绑定。
 *
 * 设计边界：完全新增接口，不改动现有 /bind /rebind 与 bindDeviceNew 逻辑。
 * 逐条调用 RoomService.bindDeviceNew / rebindDeviceNew（跨 bean 走代理，每条独立事务），
 * 单条失败不影响其它条，逐条收集成功/失败原因返回给小程序展示。
 *
 * 类型判定全部由后端完成：按 MAC 查 h_device 得到 deviceType/modelId，
 * 且仅当该型号属于门店已分配且启用的硬件产品时才允许绑定。
 *
 * 换绑权限与单设备绑定保持一致：通过 RoomDeviceBindService.getDeviceBindInfoByDeviceMac
 * 判断原绑定门店是否有权限（无权限时返回 permissionDenied=true 且不泄露位置），
 * 只有用户二次确认并传 allowRebind=true 时才调用 rebindDeviceNew。
 */
@Service
@Slf4j
public class DeviceBatchBindService {

    private static final Pattern MAC_PATTERN = Pattern.compile("^[0-9A-F]{12}$");

    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private StoreProductMapper storeProductMapper;
    @Resource
    private IotProductManagementService iotProductManagementService;
    @Resource
    private UserStoreService userStoreService;
    @Resource
    private RoomService roomService;
    @Resource
    private RoomDeviceBindService roomDeviceBindService;

    /**
     * 批量绑定前的状态检查：返回每条 MAC 是否可直接绑定、是否需要确认换绑、是否无权限。
     */
    public DeviceBatchBindRespVO checkBind(DeviceBatchBindReqVO reqVO) {
        DeviceBatchBindRespVO resp = new DeviceBatchBindRespVO();
        List<DeviceBatchBindResultVO> results = new ArrayList<>();
        resp.setResults(results);

        Long storeId = reqVO.getStoreId();
        Long roomId = reqVO.getRoomId();
        if (!userStoreService.hasStorePermission(storeId)) {
            for (String rawMac : reqVO.getMacs()) {
                results.add(failResult(rawMac, "无该门店操作权限"));
            }
            resp.setSuccessCount(0);
            resp.setFailCount(results.size());
            return resp;
        }

        AllowedTypes allowed = loadAllowedTypes(storeId);
        int canBindCount = 0;
        int blockedCount = 0;

        Set<String> seenMacs = new HashSet<>();
        for (String rawMac : reqVO.getMacs()) {
            String mac = DeviceMapper.normalizeMac(rawMac);
            if (!MAC_PATTERN.matcher(StrUtil.blankToDefault(mac, "")).matches()) {
                results.add(failResult(rawMac, "MAC格式不正确"));
                blockedCount++;
                continue;
            }
            if (!seenMacs.add(mac)) {
                results.add(failResult(mac, "MAC重复"));
                blockedCount++;
                continue;
            }

            DeviceDO device = deviceMapper.selectByDeviceMac(mac);
            if (device == null) {
                results.add(failResult(mac, "设备未入库"));
                blockedCount++;
                continue;
            }
            DeviceBatchBindResultVO invalid = validateDevice(mac, device, allowed);
            if (invalid != null) {
                results.add(invalid);
                blockedCount++;
                continue;
            }

            DeviceBatchBindResultVO r = new DeviceBatchBindResultVO();
            r.setMac(mac);
            fillTypeInfo(r, device);
            com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomDeviceBindInfoRespVO bindInfo =
                    roomDeviceBindService.getDeviceBindInfoByDeviceMac(mac);
            if (bindInfo != null && Boolean.TRUE.equals(bindInfo.getBound())) {
                r.setBound(true);
                if (Boolean.TRUE.equals(bindInfo.getPermissionDenied())) {
                    r.setPermissionDenied(true);
                    r.setSuccess(false);
                    r.setMessage("设备已绑定，当前账号无原绑定门店权限，不能换绑");
                    blockedCount++;
                } else if (Objects.equals(bindInfo.getStoreId(), storeId) && Objects.equals(bindInfo.getRoomId(), roomId)) {
                    r.setSuccess(true);
                    r.setMessage("已绑定在本房间");
                    canBindCount++;
                } else {
                    r.setNeedRebind(true);
                    r.setBindLocation(buildBindLocation(bindInfo));
                    r.setSuccess(false);
                    r.setMessage("已绑定在：" + r.getBindLocation() + "，是否换绑？");
                    blockedCount++;
                }
            } else {
                r.setSuccess(true);
                r.setMessage("可以绑定");
                canBindCount++;
            }
            results.add(r);
        }

        resp.setSuccessCount(canBindCount);
        resp.setFailCount(blockedCount);
        return resp;
    }

    public DeviceBatchBindRespVO batchBind(DeviceBatchBindReqVO reqVO) {
        DeviceBatchBindRespVO resp = new DeviceBatchBindRespVO();
        List<DeviceBatchBindResultVO> results = new ArrayList<>();
        resp.setResults(results);
        int successCount = 0;
        int failCount = 0;

        Long storeId = reqVO.getStoreId();
        Long roomId = reqVO.getRoomId();
        boolean allowRebind = Boolean.TRUE.equals(reqVO.getAllowRebind());

        // 0. 门店权限：无权限时整批失败，不泄露任何设备信息
        if (!userStoreService.hasStorePermission(storeId)) {
            for (String rawMac : reqVO.getMacs()) {
                results.add(failResult(rawMac, "无该门店操作权限"));
                failCount++;
            }
            resp.setSuccessCount(0);
            resp.setFailCount(failCount);
            return resp;
        }

        AllowedTypes allowed = loadAllowedTypes(storeId);

        // 2. 逐条处理
        Set<String> seenMacs = new HashSet<>();
        for (String rawMac : reqVO.getMacs()) {
            String mac = DeviceMapper.normalizeMac(rawMac);
            if (!MAC_PATTERN.matcher(StrUtil.blankToDefault(mac, "")).matches()) {
                results.add(failResult(rawMac, "MAC格式不正确"));
                failCount++;
                continue;
            }
            if (!seenMacs.add(mac)) {
                results.add(failResult(mac, "MAC重复"));
                failCount++;
                continue;
            }

            DeviceDO device = deviceMapper.selectByDeviceMac(mac);
            if (device == null) {
                results.add(failResult(mac, "设备未入库"));
                failCount++;
                continue;
            }

            DeviceBatchBindResultVO invalid = validateDevice(mac, device, allowed);
            if (invalid != null) {
                results.add(invalid);
                failCount++;
                continue;
            }

            RoomDeviceBindRoleEnum roleEnum = RoomDeviceBindRoleEnum.ofDeviceType(device.getDeviceType());
            com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomDeviceBindInfoRespVO bindInfo =
                    roomDeviceBindService.getDeviceBindInfoByDeviceMac(mac);
            boolean needRebind = false;

            if (bindInfo != null && Boolean.TRUE.equals(bindInfo.getBound())) {
                if (Boolean.TRUE.equals(bindInfo.getPermissionDenied())) {
                    DeviceBatchBindResultVO r = failResult(mac, "设备已绑定，当前账号无原绑定门店权限，不能换绑");
                    r.setBound(true);
                    r.setPermissionDenied(true);
                    fillTypeInfo(r, device);
                    results.add(r);
                    failCount++;
                    continue;
                }
                if (Objects.equals(bindInfo.getStoreId(), storeId) && Objects.equals(bindInfo.getRoomId(), roomId)) {
                    DeviceBatchBindResultVO r = new DeviceBatchBindResultVO();
                    r.setMac(mac);
                    r.setSuccess(true);
                    r.setMessage("已绑定在本房间，无需重复绑定");
                    r.setBound(true);
                    fillTypeInfo(r, device);
                    results.add(r);
                    successCount++;
                    continue;
                }
                needRebind = true;
                if (!allowRebind) {
                    DeviceBatchBindResultVO r = failResult(mac, "设备已绑定，请确认换绑后再提交");
                    r.setBound(true);
                    r.setNeedRebind(true);
                    r.setBindLocation(buildBindLocation(bindInfo));
                    fillTypeInfo(r, device);
                    results.add(r);
                    failCount++;
                    continue;
                }
            }

            // 调用现有单条绑定/换绑逻辑（跨 bean 走代理，每条独立事务）
            try {
                RoomBindDeviceReqVO bindReqVO = new RoomBindDeviceReqVO();
                bindReqVO.setStoreId(storeId);
                bindReqVO.setRoomId(roomId);
                bindReqVO.setDeviceMac(mac);
                bindReqVO.setForceRebind(false);
                bindReqVO.setRemark("小程序拍照批量绑定");
                if (needRebind) {
                    roomService.rebindDeviceNew(bindReqVO);
                } else {
                    roomService.bindDeviceNew(bindReqVO);
                }

                DeviceBatchBindResultVO r = new DeviceBatchBindResultVO();
                r.setMac(mac);
                r.setSuccess(true);
                r.setMessage(needRebind ? "换绑成功" : "绑定成功");
                r.setBound(needRebind || bindInfo != null);
                r.setNeedRebind(needRebind);
                r.setRebind(needRebind);
                r.setDeviceTypeName(roleEnum.getName());
                r.setBindRole(roleEnum.getRole());
                results.add(r);
                successCount++;
            } catch (ServiceException e) {
                DeviceBatchBindResultVO r = failResult(mac, e.getMessage());
                r.setNeedRebind(needRebind);
                r.setDeviceTypeName(roleEnum.getName());
                r.setBindRole(roleEnum.getRole());
                results.add(r);
                failCount++;
            } catch (Exception e) {
                log.warn("[batchBind] 绑定失败 mac={}", mac, e);
                DeviceBatchBindResultVO r = failResult(mac, "绑定失败：" + StrUtil.blankToDefault(e.getMessage(), "系统异常"));
                r.setNeedRebind(needRebind);
                r.setDeviceTypeName(roleEnum.getName());
                r.setBindRole(roleEnum.getRole());
                results.add(r);
                failCount++;
            }
        }

        resp.setSuccessCount(successCount);
        resp.setFailCount(failCount);
        return resp;
    }

    private AllowedTypes loadAllowedTypes(Long storeId) {
        List<Long> productIds = storeProductMapper.selectProductIdsByStoreId(storeId);
        List<IotProductRespVO> products = iotProductManagementService.listEnabledByIds(productIds);
        AllowedTypes allowed = new AllowedTypes();
        if (CollUtil.isNotEmpty(products)) {
            for (IotProductRespVO p : products) {
                if (p.getModelId() != null) {
                    allowed.modelIds.add(p.getModelId());
                }
                if (p.getBusinessDeviceType() != null) {
                    allowed.deviceTypes.add(p.getBusinessDeviceType());
                }
            }
        }
        return allowed;
    }

    private DeviceBatchBindResultVO validateDevice(String mac, DeviceDO device, AllowedTypes allowed) {
        boolean modelAllowed = device.getModelId() != null && allowed.modelIds.contains(device.getModelId());
        boolean typeAllowed = device.getDeviceType() != null && allowed.deviceTypes.contains(device.getDeviceType());
        if (!modelAllowed && !typeAllowed) {
            DeviceBatchBindResultVO r = failResult(mac, "该设备型号未在门店已分配硬件范围内");
            fillTypeInfo(r, device);
            return r;
        }
        if (RoomDeviceBindRoleEnum.ofDeviceType(device.getDeviceType()) == null) {
            DeviceBatchBindResultVO r = failResult(mac, "无法识别设备类型");
            fillTypeInfo(r, device);
            return r;
        }
        return null;
    }

    private static class AllowedTypes {
        private final Set<Long> modelIds = new HashSet<>();
        private final Set<Integer> deviceTypes = new HashSet<>();
    }

    private DeviceBatchBindResultVO failResult(String mac, String message) {
        DeviceBatchBindResultVO r = new DeviceBatchBindResultVO();
        r.setMac(mac);
        r.setSuccess(false);
        r.setMessage(message);
        return r;
    }

    private void fillTypeInfo(DeviceBatchBindResultVO r, DeviceDO device) {
        RoomDeviceBindRoleEnum roleEnum = RoomDeviceBindRoleEnum.ofDeviceType(device.getDeviceType());
        if (roleEnum != null) {
            r.setDeviceTypeName(roleEnum.getName());
            r.setBindRole(roleEnum.getRole());
        }
    }

    private String buildBindLocation(com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomDeviceBindInfoRespVO info) {
        String storeText = StrUtil.blankToDefault(info.getStoreName(),
                info.getStoreId() == null ? "未知门店" : "门店ID：" + info.getStoreId());
        String buildText = StrUtil.blankToDefault(info.getBuildName(),
                info.getBuildId() == null ? "未知楼栋" : "楼栋ID：" + info.getBuildId());
        String floorText = StrUtil.blankToDefault(info.getFloorName(),
                info.getFloorId() == null ? "未知楼层" : "楼层ID：" + info.getFloorId());
        String roomText = StrUtil.blankToDefault(info.getRoomNickNum(), StrUtil.blankToDefault(info.getRoomNum(),
                info.getRoomId() == null ? "未知房间" : "房间ID：" + info.getRoomId()));
        return storeText + " / " + buildText + " / " + floorText + " / " + roomText;
    }
}
