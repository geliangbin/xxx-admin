package com.nexloko.lkl.module.hotel.service.device;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.DEVICE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_ID_REQUIRED;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.AppDeviceModelRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.DeviceBindOptionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

/**
 * 设备管理 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class DeviceServiceImpl implements DeviceService {

  @Resource private DeviceMapper deviceMapper;

  @Resource private RoomDeviceBindMapper roomDeviceBindMapper;

  @Resource private BuildMapper buildMapper;

  @Resource private FloorMapper floorMapper;

  @Resource private RoomMapper roomMapper;

  @Resource private StoreMapper storeMapper;

  @Resource private DeviceModelMapper deviceModelMapper;

  @Resource private UserStoreService userStoreService;

  @Override
  public Long createDevice(DeviceSaveReqVO createReqVO) {
    if (!hasGlobalInventoryAccess()) {
      throw exception(SELF_IOT_STORE_FORBIDDEN);
    }
    // 插入
    DeviceDO device = BeanUtils.toBean(createReqVO, DeviceDO.class);
    deviceMapper.insert(device);

    // 返回
    return device.getId();
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void updateDevice(DeviceSaveReqVO updateReqVO) {
    // 校验存在
    DeviceDO existing = validateDeviceExists(updateReqVO.getId());
    // A scoped operator cannot change the global identity used to resolve store bindings.
    if (!hasGlobalInventoryAccess() && updateReqVO.getDeviceMac() != null
        && !Objects.equals(DeviceMapper.normalizeMac(existing.getDeviceMac()),
            DeviceMapper.normalizeMac(updateReqVO.getDeviceMac()))) {
      throw exception(SELF_IOT_STORE_FORBIDDEN);
    }
    // 更新
    DeviceDO updateObj = BeanUtils.toBean(updateReqVO, DeviceDO.class);
    deviceMapper.updateById(updateObj);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void deleteDevice(Long id) {
    // 校验存在
    validateDeviceExists(id);
    // 删除
    deviceMapper.deleteById(id);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public void deleteDeviceListByIds(List<Long> ids) {
    if (ids == null || ids.isEmpty()) {
      return;
    }
    // A foreign target rejects the entire batch before any device is deleted.
    for (Long id : ids) {
      validateDeviceExists(id);
    }
    // 删除
    deviceMapper.deleteByIds(ids);
  }

  private DeviceDO validateDeviceExists(Long id) {
    DeviceDO device = id == null ? null : deviceMapper.selectById(id);
    if (device == null) {
      throw exception(DEVICE_NOT_EXISTS);
    }
    if (hasGlobalInventoryAccess()) {
      return device;
    }
    List<Long> storeIds = getVisibleStoreScope();
    if (storeIds.isEmpty()) {
      throw exception(SELF_IOT_STORE_FORBIDDEN);
    }
    LambdaQueryWrapper<RoomDeviceBindDO> query = new LambdaQueryWrapper<RoomDeviceBindDO>()
        .eq(RoomDeviceBindDO::getDeleted, false)
        .and(binding -> {
          binding.eq(RoomDeviceBindDO::getDeviceId, id);
          if (StringUtils.hasText(device.getDeviceMac())) {
            binding.or().eq(RoomDeviceBindDO::getDeviceMac, DeviceMapper.normalizeMac(device.getDeviceMac()));
          }
        });
    List<RoomDeviceBindDO> bindings = roomDeviceBindMapper.selectList(query);
    if (bindings == null || bindings.isEmpty() || bindings.stream()
        .anyMatch(binding -> binding.getStoreId() == null || !storeIds.contains(binding.getStoreId()))) {
      throw exception(SELF_IOT_STORE_FORBIDDEN);
    }
    return device;
  }

  @Override
  public DeviceDO getDevice(Long id) {
    if (!hasGlobalInventoryAccess()) {
      RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceId(id);
      if (bind == null || !userStoreService.hasStorePermission(bind.getStoreId())) {
        throw exception(DEVICE_NOT_EXISTS);
      }
    }
    return deviceMapper.selectById(id);
  }

  @Override
  public DeviceDO getDeviceByMac(String deviceMac) {
    String mac = DeviceMapper.normalizeMac(deviceMac);
    if (!StringUtils.hasText(mac)) {
      return null;
    }
    List<Long> storeIds = getVisibleStoreScope();
    if (storeIds == null) {
      return deviceMapper.selectByDeviceMac(mac);
    }
    if (storeIds.isEmpty()) {
      return null;
    }
    LambdaQueryWrapperX<DeviceDO> query = scopedDeviceQuery(new DevicePageReqVO(), storeIds, false);
    query.eq(DeviceDO::getDeviceMac, mac).last("LIMIT 1");
    return deviceMapper.selectOne(query);
  }

  @Override
  public PageResult<DeviceDO> getDevicePage(DevicePageReqVO pageReqVO) {
    List<Long> storeIds = getVisibleStoreScope();
    if (storeIds == null) {
      return deviceMapper.selectPage(pageReqVO);
    }
    if (storeIds.isEmpty()) {
      return PageResult.empty();
    }
    DevicePageReqVO query = pageReqVO == null ? new DevicePageReqVO() : pageReqVO;
    return deviceMapper.selectPage(query, scopedDeviceQuery(query, storeIds, true));
  }

  @Override
  public List<DeviceDO> getAvailableDeviceList(DevicePageReqVO pageReqVO) {
    // h_device has no authoritative store owner for unbound inventory.
    return hasGlobalInventoryAccess() ? deviceMapper.selectAvailableList(pageReqVO) : Collections.emptyList();
  }

  @Override
  public DeviceBindOptionRespVO getDeviceBindOptionList(DevicePageReqVO pageReqVO) {
    DevicePageReqVO query = pageReqVO == null ? new DevicePageReqVO() : pageReqVO;
    DeviceBindOptionRespVO respVO = new DeviceBindOptionRespVO();
    List<Long> storeIds = getVisibleStoreScope();
    boolean globalInventoryAccess = storeIds == null;
    Long requestedStoreId = query.getStoreId();

    // 门店端必须先验证本次绑定目标门店，不能仅信任前端传入的 storeId。
    if (!globalInventoryAccess) {
      if (storeIds.isEmpty()) {
        respVO.setAvailableDevices(Collections.emptyList());
        respVO.setBoundDevices(Collections.emptyList());
        return respVO;
      }
      if (requestedStoreId != null && !storeIds.contains(requestedStoreId)) {
        throw exception(SELF_IOT_STORE_FORBIDDEN);
      }
      // 兼容单门店旧调用方；多门店用户必须明确传入当前门店，避免跨门店误搜。
      if (requestedStoreId == null && storeIds.size() == 1) {
        requestedStoreId = storeIds.get(0);
      }
    }

    // 1. 查询未绑定设备。
    // 平台全局库存权限可沿用原有查询；门店端只允许“已授权目标门店 + 设备类型 + 至少4位关键字”
    // 的定向搜索，不开放全量库存列表。
    String keyword = query.getKeyword() == null ? "" : query.getKeyword().trim();
    boolean scopedSearch = !globalInventoryAccess;
    boolean canSearchUnboundInventory = globalInventoryAccess
        || (requestedStoreId != null
            && query.getDeviceType() != null
            && keyword.length() >= 4);
    List<DeviceDO> availableDeviceList = canSearchUnboundInventory
        ? deviceMapper.selectAvailableListForBindSearch(query, scopedSearch)
        : Collections.emptyList();
    List<DeviceRespVO> availableDevices = BeanUtils.toBean(availableDeviceList, DeviceRespVO.class);
    for (DeviceRespVO device : availableDevices) {
      device.setBindStatus(0);
    }

    // 2. 查询已绑定设备：按全局有效绑定关系查找，不能再限定 bind.store_id IN 当前授权门店。
    //    否则“未绑定查询”会因 NOT EXISTS 排除它，“已绑定查询”又会因门店范围排除它，
    //    造成跨门店设备在搜索结果中完全消失。门店端仍要求明确目标门店、类型和至少 4 位关键字。
    boolean canSearchBoundInventory = globalInventoryAccess
        || (requestedStoreId != null
            && query.getDeviceType() != null
            && keyword.length() >= 4);
    List<DeviceDO> fullBindedDeviceList = canSearchBoundInventory
        ? deviceMapper.selectBindedListForBindSearch(query, scopedSearch)
        : Collections.emptyList();

    List<DeviceRespVO> boundDevices = new ArrayList<>();
    for (DeviceDO device : fullBindedDeviceList) {
      // 设备主键优先，同时兼容仅有 MAC 的历史绑定，以及 MAC 带分隔符的存量数据。
      RoomDeviceBindDO bind = roomDeviceBindMapper.selectLatestActiveByDeviceIdentity(
          device.getId(), device.getDeviceMac());
      if (bind == null) {
        // EXISTS 查询与绑定详情查询使用同一套身份规则；此处仅防御并发解绑导致的瞬时不一致。
        continue;
      }

      DeviceRespVO resp = BeanUtils.toBean(device, DeviceRespVO.class);
      resp.setBindStatus(1);
      // 无原门店权限只能看“已被占用”，不返回任何其它门店、楼栋、楼层、房号信息。
      boolean denied = !globalInventoryAccess
          && (bind.getStoreId() == null || !storeIds.contains(bind.getStoreId()));
      resp.setBindLocation(denied ? "已绑定其他门店（位置无权查看）" : buildLocationStr(bind));
      resp.setPermissionDenied(denied);
      boundDevices.add(resp);
    }

    respVO.setAvailableDevices(availableDevices);
    respVO.setBoundDevices(boundDevices);
    return respVO;
  }

  private boolean hasGlobalInventoryAccess() {
    Long userId = SecurityFrameworkUtils.getLoginUserId();
    return userId != null && userStoreService.hasGlobalStoreAccess();
  }

  /** null means super-administrator inventory; an empty list grants no inventory visibility. */
  private List<Long> getVisibleStoreScope() {
    if (SecurityFrameworkUtils.getLoginUserId() == null) {
      return Collections.emptyList();
    }
    if (hasGlobalInventoryAccess()) {
      return null;
    }
    List<Long> storeIds = userStoreService.getLoginAuthorizedStoreIds();
    return storeIds == null ? Collections.emptyList() : storeIds.stream()
        .filter(Objects::nonNull).filter(id -> id > 0).distinct().collect(Collectors.toList());
  }

  private LambdaQueryWrapperX<DeviceDO> scopedDeviceQuery(
      DevicePageReqVO query, List<Long> storeIds, boolean includeBindStatus) {
    String ids = storeIds.stream().map(String::valueOf).collect(Collectors.joining(","));
    // IDs originate from the current user's server-side grants and are serialized as Longs.
    LambdaQueryWrapperX<DeviceDO> wrapper = DeviceMapper.buildDeviceQueryWrapper(query, includeBindStatus);
    wrapper.exists(
        "SELECT 1 FROM h_room_device_bind scope_bind WHERE scope_bind.deleted = 0 "
            + "AND scope_bind.store_id IN (" + ids + ") "
            + "AND (scope_bind.device_id = h_device.id OR (scope_bind.device_mac IS NOT NULL "
            + "AND h_device.device_mac IS NOT NULL "
            + "AND REPLACE(REPLACE(REPLACE(UPPER(scope_bind.device_mac), ':', ''), '-', ''), ' ', '') = "
            + "REPLACE(REPLACE(REPLACE(UPPER(h_device.device_mac), ':', ''), '-', ''), ' ', '')))");
    return wrapper;
  }

  /** 构建位置字符串：门店/楼栋/楼层/房间号 */
  private String buildLocationStr(RoomDeviceBindDO bind) {
    if (bind == null) {
      return null;
    }

    StringBuilder location = new StringBuilder();

    // 1. 门店名称
    if (bind.getStoreId() != null) {
      StoreDO store = storeMapper.selectById(bind.getStoreId());
      if (store != null && StringUtils.hasText(store.getName())) {
        location.append(store.getName());
      }
    }

    // 2. 楼栋名称
    if (bind.getBuildId() != null) {
      BuildDO build = buildMapper.selectById(bind.getBuildId());
      if (build != null && Objects.equals(bind.getStoreId(), build.getStoreId())
          && StringUtils.hasText(build.getName())) {
        if (location.length() > 0) {
          location.append("/");
        }
        location.append(build.getName());
      }
    }

    // 3. 楼层名称
    if (bind.getFloorId() != null) {
      FloorDO floor = floorMapper.selectById(bind.getFloorId());
      if (floor != null && Objects.equals(bind.getStoreId(), floor.getStoreId())
          && StringUtils.hasText(floor.getName())) {
        if (location.length() > 0) {
          location.append("/");
        }
        location.append(floor.getName());
      }
    }

    // 4. 房间号/名称
    if (bind.getRoomId() != null) {
      RoomDO room = roomMapper.selectById(bind.getRoomId());
      if (room != null && Objects.equals(bind.getStoreId(), room.getStoreId())) {
        String roomName =
            StringUtils.hasText(room.getNickNum()) ? room.getNickNum() : room.getNum();
        if (StringUtils.hasText(roomName)) {
          if (location.length() > 0) {
            location.append("/");
          }
          location.append(roomName);
        }
      }
    }

    return location.length() > 0 ? location.toString() : null;
  }

  @Override
  public AppDeviceModelRespVO getDeviceModelByMac(
      Long storeId, String deviceMac, Integer deviceType) {
    if (storeId == null) {
      throw exception(STORE_ID_REQUIRED);
    }
    if (!userStoreService.hasStorePermission(storeId)) {
      throw exception(SELF_IOT_STORE_FORBIDDEN);
    }
    Long modelId = null;
    Long deviceId = null;
    String hardwareVersion = null;
    String protocolVersion = null;

    RoomDeviceBindDO bind =
        roomDeviceBindMapper.selectActiveByStoreIdAndDeviceMac(storeId, deviceMac);
    if (bind == null && !hasGlobalInventoryAccess()) {
      throw exception(DEVICE_NOT_EXISTS);
    }
    if (bind != null) {
      deviceId = bind.getDeviceId();
      modelId = bind.getModelId();
    }

    if (modelId == null || hardwareVersion == null) {
      DeviceDO device = deviceMapper.selectByDeviceMac(deviceMac);
      if (device != null) {
        deviceId = device.getId();
        if (modelId == null) {
          modelId = device.getModelId();
        }
        if (hardwareVersion == null) {
          hardwareVersion = device.getHardwareVersion();
        }
        if (protocolVersion == null) {
          protocolVersion = device.getProtocolVersion();
        }
      }
    }

    if (modelId == null) {
      return null;
    }

    DeviceModelDO deviceModel = deviceModelMapper.selectById(modelId);
    if (deviceModel == null) {
      return null;
    }

    return AppDeviceModelRespVO.builder()
        .deviceId(deviceId)
        .deviceMac(deviceMac)
        .productName(deviceModel.getProductName())
        .deviceType(deviceModel.getDeviceType())
        .modelId(deviceModel.getId())
        .protocolVersion(
            protocolVersion != null ? protocolVersion : deviceModel.getProtocolVersion())
        .hardwareVersion(
            hardwareVersion != null ? hardwareVersion : deviceModel.getHardwareVersion())
        .deviceLevel(deviceModel.getDeviceLevel())
        .parentRequired(deviceModel.getParentRequired())
        .roomBindable(deviceModel.getRoomBindable())
        .status(deviceModel.getStatus())
        .hardwareConfig(deviceModel.getHardwareConfig())
        .functionDesc(deviceModel.getFunctionDesc())
        .build();
  }
}
