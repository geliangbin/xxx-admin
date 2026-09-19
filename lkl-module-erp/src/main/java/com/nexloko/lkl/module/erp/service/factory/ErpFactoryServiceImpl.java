package com.nexloko.lkl.module.erp.service.factory;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactoryPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactorySaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.factory.ErpFactoryDO;
import com.nexloko.lkl.module.erp.dal.mysql.factory.ErpFactoryMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.FACTORY_NOT_EXISTS;

/**
 * ERP 工厂 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpFactoryServiceImpl implements ErpFactoryService {

    @Resource
    private ErpFactoryMapper factoryMapper;

    @Override
    public Long createFactory(ErpFactorySaveReqVO createReqVO) {
        ErpFactoryDO factory = ErpFactoryDO.builder()
                .name(createReqVO.getName())
                .contact(createReqVO.getContact())
                .phone(createReqVO.getPhone())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .storeId(ErpStoreContext.getStoreId())
                .build();
        factoryMapper.insert(factory);
        return factory.getId();
    }

    @Override
    public void updateFactory(ErpFactorySaveReqVO updateReqVO) {
        validateFactoryExists(updateReqVO.getId());
        ErpFactoryDO updateObj = ErpFactoryDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .contact(updateReqVO.getContact())
                .phone(updateReqVO.getPhone())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .build();
        factoryMapper.updateById(updateObj);
    }

    @Override
    public void deleteFactory(Long id) {
        validateFactoryExists(id);
        factoryMapper.deleteById(id);
    }

    private void validateFactoryExists(Long id) {
        if (factoryMapper.selectById(id) == null) {
            throw exception(FACTORY_NOT_EXISTS);
        }
    }

    @Override
    public ErpFactoryDO getFactory(Long id) {
        return factoryMapper.selectById(id);
    }

    @Override
    public PageResult<ErpFactoryDO> getFactoryPage(ErpFactoryPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return factoryMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpFactoryDO> getFactoryList() {
        return factoryMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}