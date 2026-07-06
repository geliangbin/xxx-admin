package com.nexloko.lkl.module.hotel.service.brand;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.brand.BrandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_BATCH_DELETE_FAILED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_CREATE_FAILED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_DELETE_FAILED;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_HAS_RELATED_STORE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_NAME_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BRAND_UPDATE_FAILED;

/**
 * 品牌 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class BrandServiceImpl implements BrandService {

    @Resource
    private BrandMapper brandMapper;

    @Resource
    private StoreMapper storeMapper;

    @Override
    public Integer createBrand(BrandSaveReqVO createReqVO) {
        // 1. 新增前校验品牌名称是否在当前门店下重复
        validateBrandNameUnique(createReqVO.getName(), createReqVO.getStoreId(), null);

        // 2. 转换对象
        BrandDO brand = BeanUtils.toBean(createReqVO, BrandDO.class);

        // 3. 插入
        int insertCount = brandMapper.insert(brand);
        if (insertCount <= 0 || brand.getId() == null) {
            throw exception(BRAND_CREATE_FAILED);
        }

        // 4. 返回主键
        return brand.getId();
    }

    @Override
    public void updateBrand(BrandSaveReqVO updateReqVO) {
        // 1. 校验品牌是否存在
        BrandDO oldBrand = validateBrandExists(updateReqVO.getId());

        Long storeId = updateReqVO.getStoreId() != null ? updateReqVO.getStoreId() : oldBrand.getStoreId();
        updateReqVO.setStoreId(storeId);

        // 2. 修改前校验品牌名称是否在当前门店下重复（排除自己）
        validateBrandNameUnique(updateReqVO.getName(), storeId, updateReqVO.getId());

        // 3. 更新
        BrandDO updateObj = BeanUtils.toBean(updateReqVO, BrandDO.class);
        int updateCount = brandMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(BRAND_UPDATE_FAILED);
        }
    }

    @Override
    public void deleteBrand(Integer id) {
        // 1. 校验品牌是否存在
        BrandDO brand = validateBrandExists(id);

        // 2. 校验该品牌是否已关联门店
        validateBrandNotRelatedStore(id, brand.getName());

        // 3. 删除
        int deleteCount = brandMapper.deleteById(id);
        if (deleteCount <= 0) {
            throw exception(BRAND_DELETE_FAILED);
        }
    }

    @Override
    public void deleteBrandListByIds(List<Integer> ids) {
        // 1. 判空，空集合直接返回
        if (CollUtil.isEmpty(ids)) {
            return;
        }

        // 2. 批量删除前校验：是否存在门店关联
        validateBrandListNotRelatedStore(ids);

        // 3. 批量删除
        int deleteCount = brandMapper.deleteByIds(ids);
        if (deleteCount <= 0) {
            throw exception(BRAND_BATCH_DELETE_FAILED);
        }
    }

    /**
     * 校验品牌是否存在
     *
     * @param id 品牌ID
     * @return 品牌对象
     */
    private BrandDO validateBrandExists(Integer id) {
        BrandDO brandDO = brandMapper.selectById(id);
        if (brandDO == null) {
            throw exception(BRAND_NOT_EXISTS);
        }
        return brandDO;
    }

    /**
     * 校验品牌名称是否唯一。
     *
     * <p>品牌已经改为门店维度数据：同一个门店内不允许重名，不同门店可以使用同名品牌。</p>
     *
     * @param name      品牌名称
     * @param storeId   门店 ID
     * @param excludeId 排除的品牌ID，新增传 null，修改传当前ID
     */
    private void validateBrandNameUnique(String name, Long storeId, Integer excludeId) {
        // 正常情况下名称非空应该由 VO 的 @NotBlank 校验处理
        if (StrUtil.isBlank(name)) {
            return;
        }

        BrandDO brandDO = brandMapper.selectOne(
                Wrappers.<BrandDO>lambdaQuery()
                        .eq(BrandDO::getName, name.trim())
                        .eq(storeId != null, BrandDO::getStoreId, storeId)
                        .isNull(storeId == null, BrandDO::getStoreId)
                        .ne(excludeId != null, BrandDO::getId, excludeId)
                        .last("limit 1")
        );

        if (brandDO != null) {
            throw exception(
                    BRAND_NAME_EXISTS.getCode(),
                    "当前门店下品牌名称【" + name + "】已存在，请勿重复添加"
            );
        }
    }

    /**
     * 校验品牌是否已关联门店
     *
     * @param brandId   品牌ID
     * @param brandName 品牌名称
     */
    private void validateBrandNotRelatedStore(Integer brandId, String brandName) {
        Long count = storeMapper.selectCount(
                Wrappers.<StoreDO>lambdaQuery()
                        .eq(StoreDO::getBrandId, brandId)
        );

        if (count != null && count > 0) {
            throw exception(
                    BRAND_HAS_RELATED_STORE.getCode(),
                    "品牌【" + brandName + "】下已关联 " + count + " 个门店，不能删除，请先解除门店关联后再删除"
            );
        }
    }

    /**
     * 批量删除前校验品牌是否已关联门店
     *
     * @param brandIds 品牌ID集合
     */
    private void validateBrandListNotRelatedStore(List<Integer> brandIds) {
        if (CollUtil.isEmpty(brandIds)) {
            return;
        }

        // 1. 查询这些品牌下关联的门店记录
        List<StoreDO> relatedStores = storeMapper.selectList(
                Wrappers.<StoreDO>lambdaQuery()
                        .select(StoreDO::getBrandId)
                        .in(StoreDO::getBrandId, brandIds)
        );

        if (CollUtil.isEmpty(relatedStores)) {
            return;
        }

        // 2. 提取已被门店关联的品牌ID
        Set<Integer> relatedBrandIds = relatedStores.stream()
                .map(StoreDO::getBrandId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());

        if (CollUtil.isEmpty(relatedBrandIds)) {
            return;
        }

        // 3. 查询品牌名称，用于友好提示
        List<BrandDO> brandList = brandMapper.selectBatchIds(relatedBrandIds);
        Map<Integer, String> brandNameMap = brandList.stream()
                .collect(Collectors.toMap(BrandDO::getId, BrandDO::getName, (a, b) -> a));

        String brandNames = relatedBrandIds.stream()
                .map(id -> brandNameMap.getOrDefault(id, String.valueOf(id)))
                .collect(Collectors.joining("、"));

        throw exception(
                BRAND_HAS_RELATED_STORE.getCode(),
                "品牌【" + brandNames + "】已关联门店，不能删除，请先解除关联后再删除"
        );
    }

    @Override
    public BrandDO getBrand(Integer id) {
        return brandMapper.selectById(id);
    }

    @Override
    public PageResult<BrandDO> getBrandPage(BrandPageReqVO pageReqVO) {
        return brandMapper.selectPage(pageReqVO);
    }

    @Override
    public List<BrandDO> getBrandList(Long storeId) {
        return brandMapper.selectListByStoreId(storeId);
    }

}
