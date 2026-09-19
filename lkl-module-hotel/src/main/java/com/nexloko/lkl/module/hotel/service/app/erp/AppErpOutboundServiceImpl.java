package com.nexloko.lkl.module.hotel.service.app.erp;

import com.nexloko.lkl.module.erp.dal.dataobject.acceptance.ErpAcceptanceDO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import com.nexloko.lkl.module.erp.dal.dataobject.sign.ErpSignDO;
import com.nexloko.lkl.module.erp.service.acceptance.ErpAcceptanceService;
import com.nexloko.lkl.module.erp.service.outbound.ErpOutboundService;
import com.nexloko.lkl.module.erp.service.sign.ErpSignService;
import com.nexloko.lkl.module.hotel.controller.app.erp.outbound.vo.AppErpUnionRespVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 酒店端 ERP - 出库单 / 签收 / 验收 统一列表 Service 实现
 */
@Slf4j
@Service
public class AppErpOutboundServiceImpl implements AppErpOutboundService {

    @Resource
    private ErpOutboundService erpOutboundService;

    @Resource
    private ErpSignService erpSignService;

    @Resource
    private ErpAcceptanceService erpAcceptanceService;

    @Override
    public List<AppErpUnionRespVO> getUnionListByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }
        List<AppErpUnionRespVO> result = new ArrayList<>();

        // 出库单
        for (ErpOutboundDO o : erpOutboundService.getOutboundListByStoreId(storeId)) {
            AppErpUnionRespVO v = new AppErpUnionRespVO();
            v.setType("outbound");
            v.setId(o.getId());
            v.setNo(o.getOutboundNo());
            v.setOrderId(o.getOrderId());
            v.setOrderNo(o.getOrderNo());
            v.setStoreId(o.getStoreId());
            v.setStoreName(o.getStoreName());
            v.setStatus(o.getStatus());
            v.setBizDate(o.getOutboundDate());
            v.setRemark(o.getRemark());
            v.setAttachments(o.getAttachments());
            v.setCreateTime(o.getCreateTime());
            result.add(v);
        }

        // 签收
        for (ErpSignDO s : erpSignService.getSignListByStoreId(storeId)) {
            AppErpUnionRespVO v = new AppErpUnionRespVO();
            v.setType("sign");
            v.setId(s.getId());
            v.setNo(s.getDeliveryNo() != null ? s.getDeliveryNo() : s.getOrderNo());
            v.setOrderId(s.getOrderId());
            v.setOrderNo(s.getOrderNo());
            v.setStoreId(s.getStoreId());
            v.setStoreName(s.getStoreName());
            v.setStatus(s.getStatus());
            v.setBizDate(s.getSignDate());
            v.setRemark(s.getRemark());
            v.setAttachments(s.getAttachments());
            v.setCreateTime(s.getCreateTime());
            result.add(v);
        }

        // 验收
        for (ErpAcceptanceDO a : erpAcceptanceService.getAcceptanceListByStoreId(storeId)) {
            AppErpUnionRespVO v = new AppErpUnionRespVO();
            v.setType("acceptance");
            v.setId(a.getId());
            v.setNo(a.getOrderNo());
            v.setOrderId(a.getOrderId());
            v.setOrderNo(a.getOrderNo());
            v.setStoreId(a.getStoreId());
            v.setStoreName(a.getStoreName());
            v.setStatus(a.getStatus());
            v.setBizDate(a.getAcceptanceDate());
            v.setRemark(a.getRemark());
            v.setAttachments(a.getAttachments());
            v.setCreateTime(a.getCreateTime());
            result.add(v);
        }

        // 按创建时间倒序，最新在前
        result.sort(Comparator.comparing(AppErpUnionRespVO::getCreateTime,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

}
