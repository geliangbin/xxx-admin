package com.nexloko.lkl.module.hotel.service.bill;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import com.nexloko.lkl.module.hotel.dal.mysql.bill.BillMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BILL_NOT_EXISTS;

/**
 * 酒店发票管理 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class BillServiceImpl implements BillService {

    @Resource
    private BillMapper billMapper;

    @Override
    public Long createBill(BillSaveReqVO createReqVO) {
        // 插入
        BillDO bill = BeanUtils.toBean(createReqVO, BillDO.class);
        billMapper.insert(bill);

        // 返回
        return bill.getId();
    }

    @Override
    public void updateBill(BillSaveReqVO updateReqVO) {
        // 校验存在
        validateBillExists(updateReqVO.getId());
        // 更新
        BillDO updateObj = BeanUtils.toBean(updateReqVO, BillDO.class);
        billMapper.updateById(updateObj);
    }

    @Override
    public void deleteBill(Long id) {
        // 校验存在
        validateBillExists(id);
        // 删除
        billMapper.deleteById(id);
    }

    @Override
        public void deleteBillListByIds(List<Long> ids) {
        // 删除
        billMapper.deleteByIds(ids);
        }


    private void validateBillExists(Long id) {
        if (billMapper.selectById(id) == null) {
            throw exception(BILL_NOT_EXISTS);
        }
    }

    @Override
    public BillDO getBill(Long id) {
        return billMapper.selectById(id);
    }

    @Override
    public PageResult<BillDO> getBillPage(BillPageReqVO pageReqVO) {
        return billMapper.selectPage(pageReqVO);
    }

}