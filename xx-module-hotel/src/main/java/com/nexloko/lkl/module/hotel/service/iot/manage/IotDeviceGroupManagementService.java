package com.nexloko.lkl.module.hotel.service.iot.manage;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceGroupSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceGroupDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceGroupMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceGroupRelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_GROUP_IN_USE;

/**
 * IoT 设备分组管理 Service
 *
 * 负责设备分组的分页查询、详情查询、简单列表、
 * 新增、修改和删除等业务处理。
 */
@Service
public class IotDeviceGroupManagementService {

 @Resource
 private IotDeviceGroupMapper mapper;

 @Resource
 private IotDeviceGroupRelMapper rel;

 /**
  * 分页查询设备分组
  */
 public PageResult<IotDeviceGroupRespVO> page(IotDeviceGroupPageReqVO reqVO) {
  PageResult<IotDeviceGroupDO> page = mapper.selectPage(
          reqVO,
          new LambdaQueryWrapperX<IotDeviceGroupDO>()
                  .likeIfPresent(IotDeviceGroupDO::getName, reqVO.getName())
                  .eqIfPresent(IotDeviceGroupDO::getStatus, reqVO.getStatus())
                  .eq(IotDeviceGroupDO::getDeleted, false)
                  .orderByDesc(IotDeviceGroupDO::getId)
  );

  return new PageResult<>(
          page.getList()
                  .stream()
                  .map(this::resp)
                  .collect(Collectors.toList()),
          page.getTotal()
  );
 }

 /**
  * 获取设备分组详情
  */
 public IotDeviceGroupRespVO get(Long id) {
  return resp(check(id));
 }

 /**
  * 获取启用状态的设备分组简单列表
  */
 public List<IotDeviceGroupRespVO> simple() {
  return mapper.selectList(
                  new LambdaQueryWrapper<IotDeviceGroupDO>()
                          .eq(IotDeviceGroupDO::getDeleted, false)
                          .eq(IotDeviceGroupDO::getStatus, 1)
                          .orderByDesc(IotDeviceGroupDO::getId)
          )
          .stream()
          .map(this::resp)
          .collect(Collectors.toList());
 }

 /**
  * 创建设备分组
  */
 @Transactional
 public Long create(IotDeviceGroupSaveReqVO reqVO) {
  IotDeviceGroupDO data = new IotDeviceGroupDO();

  fill(data, reqVO);

  mapper.insert(data);

  return data.getId();
 }

 /**
  * 更新设备分组
  */
 @Transactional
 public void update(IotDeviceGroupSaveReqVO reqVO) {
  IotDeviceGroupDO data = check(reqVO.getId());

  fill(data, reqVO);

  mapper.updateById(data);
 }

 /**
  * 删除设备分组
  *
  * 如果该分组下仍有关联设备，则不允许删除。
  */
 @Transactional
 public void delete(Long id) {
  check(id);

  if (rel.countByGroupId(id) > 0) {
   throw exception(IOT_MANAGE_GROUP_IN_USE);
  }

  mapper.deleteById(id);
 }

 /**
  * 校验设备分组是否存在
  */
 private IotDeviceGroupDO check(Long id) {
  IotDeviceGroupDO data = id == null
          ? null
          : mapper.selectById(id);

  if (data == null || Boolean.TRUE.equals(data.getDeleted())) {
   throw exception(HOTEL_IOT_DEVICE_GROUP_MANAGEMENT_377);
  }

  return data;
 }

 /**
  * 填充设备分组数据
  */
 private void fill(
         IotDeviceGroupDO data,
         IotDeviceGroupSaveReqVO reqVO) {

  data.setName(reqVO.getName().trim());

  data.setStatus(
          reqVO.getStatus() == null
                  ? 1
                  : reqVO.getStatus()
  );

  data.setDescription(reqVO.getDescription());
 }

 /**
  * DO 转响应 VO
  */
 private IotDeviceGroupRespVO resp(IotDeviceGroupDO data) {
  IotDeviceGroupRespVO respVO = new IotDeviceGroupRespVO();

  respVO.setId(data.getId());
  respVO.setName(data.getName());
  respVO.setStatus(data.getStatus());
  respVO.setDescription(data.getDescription());
  respVO.setDeviceCount(rel.countByGroupId(data.getId()));
  respVO.setCreateTime(data.getCreateTime());

  return respVO;
 }

}
