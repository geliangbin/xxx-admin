package com.nexloko.lkl.module.hotel.service.iot.manage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategorySaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductCategoryDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductCategoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

/**
 * IoT 产品分类管理 Service
 *
 * 负责产品分类的分页查询、详情查询、简单列表、
 * 新增、修改和删除等业务处理。
 */
@Service
public class IotProductCategoryManagementService {

 @Resource
 private IotProductCategoryMapper mapper;

 /**
  * 分页查询产品分类
  */
 public PageResult<IotCategoryRespVO> page(IotCategoryPageReqVO reqVO) {
  PageResult<IotProductCategoryDO> page = mapper.selectPage(
          reqVO.getPageNo(),
          reqVO.getPageSize(),
          reqVO.getName(),
          reqVO.getStatus()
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
  * 获取产品分类详情
  */
 public IotCategoryRespVO get(Long id) {
  return resp(check(id));
 }

 /**
  * 获取启用状态的产品分类简单列表
  */
 public List<IotCategoryRespVO> simple() {
  return mapper.selectList(
                  new LambdaQueryWrapper<IotProductCategoryDO>()
                          .eq(IotProductCategoryDO::getDeleted, false)
                          .eq(IotProductCategoryDO::getStatus, 1)
                          .orderByAsc(IotProductCategoryDO::getSort)
          )
          .stream()
          .map(this::resp)
          .collect(Collectors.toList());
 }

 /**
  * 创建产品分类
  */
 @Transactional
 public Long create(IotCategorySaveReqVO reqVO) {
  IotProductCategoryDO data = new IotProductCategoryDO();

  fill(data, reqVO);

  mapper.insert(data);

  return data.getId();
 }

 /**
  * 更新产品分类
  */
 @Transactional
 public void update(IotCategorySaveReqVO reqVO) {
  IotProductCategoryDO data = check(reqVO.getId());

  fill(data, reqVO);

  mapper.updateById(data);
 }

 /**
  * 删除产品分类
  */
 @Transactional
 public void delete(Long id) {
  mapper.deleteById(check(id));
 }

 /**
  * 校验产品分类是否存在
  */
 private IotProductCategoryDO check(Long id) {
  IotProductCategoryDO data = id == null
          ? null
          : mapper.selectById(id);

  if (data == null || Boolean.TRUE.equals(data.getDeleted())) {
   throw new IllegalArgumentException("产品分类不存在");
  }

  return data;
 }

 /**
  * 填充产品分类数据
  */
 private void fill(
         IotProductCategoryDO data,
         IotCategorySaveReqVO reqVO) {

  data.setName(reqVO.getName().trim());

  data.setParentId(
          reqVO.getParentId() == null
                  ? 0
                  : reqVO.getParentId()
  );

  data.setSort(
          reqVO.getSort() == null
                  ? 0
                  : reqVO.getSort()
  );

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
 private IotCategoryRespVO resp(IotProductCategoryDO data) {
  IotCategoryRespVO respVO = new IotCategoryRespVO();

  respVO.setId(data.getId());
  respVO.setName(data.getName());
  respVO.setParentId(data.getParentId());
  respVO.setSort(data.getSort());
  respVO.setStatus(data.getStatus());
  respVO.setDescription(data.getDescription());
  respVO.setCreateTime(data.getCreateTime());

  return respVO;
 }

}
