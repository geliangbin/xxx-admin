package com.nexloko.lkl.module.hotel.service.iot.manage;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotCategorySaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductCategoryDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductCategoryMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_CATEGORY_NOT_FOUND;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_PRODUCT_CATEGORY_USED;

/** IoT 产品分类管理 Service。 */
@Service
public class IotProductCategoryManagementService {

    @Resource
    private IotProductCategoryMapper mapper;

    @Resource
    private IotProductMapper productMapper;

    public PageResult<IotCategoryRespVO> page(IotCategoryPageReqVO reqVO) {
        PageResult<IotProductCategoryDO> page = mapper.selectPage(
                reqVO.getPageNo(), reqVO.getPageSize(), reqVO.getName(), reqVO.getStatus());
        return new PageResult<>(
                page.getList().stream().map(this::resp).collect(Collectors.toList()),
                page.getTotal());
    }

    public IotCategoryRespVO get(Long id) {
        return resp(check(id));
    }

    public List<IotCategoryRespVO> simple() {
        return mapper.selectList(new LambdaQueryWrapper<IotProductCategoryDO>()
                        .eq(IotProductCategoryDO::getDeleted, false)
                        .eq(IotProductCategoryDO::getStatus, 1)
                        .orderByAsc(IotProductCategoryDO::getSort))
                .stream().map(this::resp).collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IotCategorySaveReqVO reqVO) {
        IotProductCategoryDO data = new IotProductCategoryDO();
        fill(data, reqVO);
        mapper.insert(data);
        return data.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IotCategorySaveReqVO reqVO) {
        IotProductCategoryDO data = check(reqVO.getId());
        fill(data, reqVO);
        mapper.updateById(data);
    }

    /**
     * 删除分类前检查 iot_product.category_id。
     * 已有产品引用的分类禁止删除，避免产生孤儿产品。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        IotProductCategoryDO category = check(id);
        Long count = productMapper.selectCount(new LambdaQueryWrapper<IotProductDO>()
                .eq(IotProductDO::getCategoryId, category.getId())
                .eq(IotProductDO::getDeleted, false));
        if (count != null && count > 0) {
            throw exception(IOT_MANAGE_PRODUCT_CATEGORY_USED);
        }
        mapper.deleteById(category);
    }

    private IotProductCategoryDO check(Long id) {
        IotProductCategoryDO data = id == null ? null : mapper.selectById(id);
        if (data == null || Boolean.TRUE.equals(data.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_CATEGORY_NOT_FOUND);
        }
        return data;
    }

    private void fill(IotProductCategoryDO data, IotCategorySaveReqVO reqVO) {
        data.setName(reqVO.getName().trim());
        data.setParentId(reqVO.getParentId() == null ? 0 : reqVO.getParentId());
        data.setSort(reqVO.getSort() == null ? 0 : reqVO.getSort());
        data.setStatus(reqVO.getStatus() == null ? 1 : reqVO.getStatus());
        data.setDescription(reqVO.getDescription());
    }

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
