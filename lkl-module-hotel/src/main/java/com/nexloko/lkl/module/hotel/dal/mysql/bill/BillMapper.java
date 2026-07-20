package com.nexloko.lkl.module.hotel.dal.mysql.bill;

import cn.hutool.core.util.StrUtil;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.billcompany.BillCompanyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import org.apache.ibatis.annotations.Mapper;

/** 酒店发票 Mapper。 */
@Mapper
public interface BillMapper extends BaseMapperX<BillDO> {

    default PageResult<BillRespVO> selectAdminPage(BillPageReqVO reqVO) {
        return selectJoinPage(reqVO, BillRespVO.class,
                buildAdminWrapper(reqVO)
                        .orderByDesc(BillDO::getCreateTime)
                        .orderByDesc(BillDO::getId));
    }

    default BillRespVO selectAdminDetail(Long id, Long storeId) {
        if (id == null) {
            return null;
        }
        BillPageReqVO reqVO = new BillPageReqVO();
        reqVO.setStoreId(storeId);
        return selectJoinOne(BillRespVO.class,
                buildAdminWrapper(reqVO)
                        .eq(BillDO::getId, id)
                        .last("LIMIT 1"));
    }

    default MPJLambdaWrapper<BillDO> buildAdminWrapper(BillPageReqVO reqVO) {
        if (reqVO == null) {
            reqVO = new BillPageReqVO();
        }

        MPJLambdaWrapper<BillDO> wrapper = new MPJLambdaWrapper<BillDO>()
                .selectAs(BillDO::getId, BillRespVO::getId)
                .selectAs(BillDO::getStoreId, BillRespVO::getStoreId)
                .selectAs(BillDO::getDeptId, BillRespVO::getDeptId)
                .selectAs(BillDO::getPhone, BillRespVO::getPhone)
                .selectAs(BillDO::getType, BillRespVO::getType)
                .selectAs(BillDO::getMail, BillRespVO::getMail)
                .selectAs(BillDO::getFormat, BillRespVO::getFormat)
                .selectAs(BillDO::getCompanyId, BillRespVO::getCompanyId)
                .selectAs(BillDO::getRemark, BillRespVO::getRemark)
                .selectAs(BillDO::getStatus, BillRespVO::getStatus)
                .selectAs(BillDO::getBillFile, BillRespVO::getBillFile)
                .selectAs(BillDO::getEmailStatus, BillRespVO::getEmailStatus)
                .selectAs(BillDO::getUpdateBy, BillRespVO::getUpdateBy)
                .selectAs(BillDO::getProcessedTime, BillRespVO::getProcessedTime)
                .selectAs(BillDO::getRejectReason, BillRespVO::getRejectReason)
                .selectAs(BillDO::getCreateTime, BillRespVO::getCreateTime)
                .selectAs(BillDO::getUpdateTime, BillRespVO::getUpdateTime)

                .selectAs(BillCompanyDO::getName, BillRespVO::getCompanyName)
                .selectAs(BillCompanyDO::getTaxNumber, BillRespVO::getTaxNumber)
                .selectAs(BillCompanyDO::getAddress, BillRespVO::getCompanyAddress)
                .selectAs(BillCompanyDO::getCompanyPhone, BillRespVO::getCompanyPhone)
                .selectAs(BillCompanyDO::getBankName, BillRespVO::getBankName)
                .selectAs(BillCompanyDO::getBankCardNumber, BillRespVO::getBankCardNumber)

                .selectAs(RoomExtensionDO::getId, BillRespVO::getRequestId)
                .selectAs(RoomExtensionDO::getOrderId, BillRespVO::getOrderId)
                .selectAs(RoomExtensionDO::getRoomId, BillRespVO::getRoomId)

                .selectAs(StoreDO::getName, BillRespVO::getStoreName)
                .selectAs(StoreDO::getCode, BillRespVO::getStoreCode)
                .selectAs(LiveOrderDO::getCode, BillRespVO::getOrderCode)
                .selectAs(RoomDO::getName, BillRespVO::getRoomName)
                .selectAs(RoomDO::getNum, BillRespVO::getRoomNum)
                .selectAs(RoomDO::getNickNum, BillRespVO::getRoomNickNum)

                .leftJoin(BillCompanyDO.class, BillCompanyDO::getId, BillDO::getCompanyId)
                .leftJoin(RoomExtensionDO.class, on -> on
                        .eq(RoomExtensionDO::getBillId, BillDO::getId)
                        .eq(RoomExtensionDO::getStoreId, BillDO::getStoreId))
                .leftJoin(StoreDO.class, StoreDO::getId, BillDO::getStoreId)
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getId, RoomExtensionDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, BillDO::getStoreId))
                .leftJoin(RoomDO.class, on -> on
                        .eq(RoomDO::getId, RoomExtensionDO::getRoomId)
                        .eq(RoomDO::getStoreId, BillDO::getStoreId))

                .eq(BillDO::getDeleted, false)
                .eq(reqVO.getStoreId() != null, BillDO::getStoreId, reqVO.getStoreId())
                .eq(reqVO.getDeptId() != null, BillDO::getDeptId, reqVO.getDeptId())
                .eq(reqVO.getRequestId() != null, RoomExtensionDO::getId, reqVO.getRequestId())
                .eq(reqVO.getOrderId() != null, RoomExtensionDO::getOrderId, reqVO.getOrderId())
                .like(StrUtil.isNotBlank(reqVO.getOrderCode()), LiveOrderDO::getCode, StrUtil.trim(reqVO.getOrderCode()))
                .eq(reqVO.getRoomId() != null, RoomExtensionDO::getRoomId, reqVO.getRoomId())
                .eq(StrUtil.isNotBlank(reqVO.getPhone()), BillDO::getPhone, StrUtil.trim(reqVO.getPhone()))
                .eq(StrUtil.isNotBlank(reqVO.getType()), BillDO::getType, StrUtil.trim(reqVO.getType()))
                .like(StrUtil.isNotBlank(reqVO.getMail()), BillDO::getMail, StrUtil.trim(reqVO.getMail()))
                .eq(StrUtil.isNotBlank(reqVO.getFormat()), BillDO::getFormat, StrUtil.trim(reqVO.getFormat()))
                .like(StrUtil.isNotBlank(reqVO.getCompanyName()), BillCompanyDO::getName, StrUtil.trim(reqVO.getCompanyName()))
                .eq(reqVO.getStatus() != null, BillDO::getStatus, reqVO.getStatus())
                .eq(reqVO.getEmailStatus() != null, BillDO::getEmailStatus, reqVO.getEmailStatus())
                .between(reqVO.getCreateTime() != null && reqVO.getCreateTime().length == 2,
                        BillDO::getCreateTime,
                        reqVO.getCreateTime() != null && reqVO.getCreateTime().length > 0 ? reqVO.getCreateTime()[0] : null,
                        reqVO.getCreateTime() != null && reqVO.getCreateTime().length > 1 ? reqVO.getCreateTime()[1] : null);

        if (StrUtil.isNotBlank(reqVO.getRoomKeyword())) {
            String keyword = StrUtil.trim(reqVO.getRoomKeyword());
            wrapper.and(w -> w.like(RoomDO::getNickNum, keyword)
                    .or().like(RoomDO::getName, keyword)
                    .or().like(RoomDO::getNum, keyword));
        }
        return wrapper;
    }
}
