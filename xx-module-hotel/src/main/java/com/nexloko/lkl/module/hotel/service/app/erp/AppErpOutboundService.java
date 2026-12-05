package com.nexloko.lkl.module.hotel.service.app.erp;

import com.nexloko.lkl.module.hotel.controller.app.erp.outbound.vo.AppErpUnionRespVO;

import java.util.List;

/**
 * 酒店端 ERP - 出库单 / 签收 / 验收 统一列表 Service
 *
 * <p>按门店聚合该门店下的出库单、签收记录、验收记录，返回带附件的统一列表，
 * 按创建时间倒序，最新在前。每条通过 {@code type} 区分业务类型。</p>
 */
public interface AppErpOutboundService {

    /**
     * 按门店获取出库单 / 签收 / 验收 统一列表（含附件）
     *
     * @param storeId 门店编号，对应 h_store.id；为空时返回空列表
     * @return 统一列表，按 createTime 倒序
     */
    List<AppErpUnionRespVO> getUnionListByStoreId(Long storeId);

}
