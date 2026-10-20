package com.nexloko.lkl.module.hotel.dal.mysql.evaluate;

import cn.hutool.core.util.StrUtil;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluatePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo.EvaluateRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 酒店评价 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface EvaluateMapper extends BaseMapperX<EvaluateDO> {

    /**
     * 管理后台分页：评价主表 + 门店 + 入住订单 + 房间。
     *
     * <p>前台最终要展示完整上下文，不能只返回 storeId/orderId/roomId，
     * 否则运营人员看到的都是一串 ID，不方便定位订单和房间。</p>
     */
    default PageResult<EvaluateRespVO> selectPage(EvaluatePageReqVO reqVO) {
        MPJLambdaWrapper<EvaluateDO> wrapper = buildAdminListWrapper(reqVO)
                .orderByDesc(EvaluateDO::getCreateTime)
                .orderByDesc(EvaluateDO::getId);

        return selectJoinPage(reqVO, EvaluateRespVO.class, wrapper);
    }

    /**
     * 管理后台详情。
     */
    default EvaluateRespVO selectDetailById(Long id) {
        if (id == null) {
            return null;
        }
        return selectJoinOne(EvaluateRespVO.class, buildAdminListWrapper(new EvaluatePageReqVO())
                .eq(EvaluateDO::getId, id)
                .last("LIMIT 1"));
    }

    /**
     * 构建管理后台联表查询。
     */
    default MPJLambdaWrapper<EvaluateDO> buildAdminListWrapper(EvaluatePageReqVO reqVO) {
        if (reqVO == null) {
            reqVO = new EvaluatePageReqVO();
        }

        MPJLambdaWrapper<EvaluateDO> wrapper = new MPJLambdaWrapper<EvaluateDO>()
                .selectAs(EvaluateDO::getId, EvaluateRespVO::getId)
                .selectAs(EvaluateDO::getStoreId, EvaluateRespVO::getStoreId)
                .selectAs(EvaluateDO::getOrderId, EvaluateRespVO::getOrderId)
                .selectAs(EvaluateDO::getRoomId, EvaluateRespVO::getRoomId)
                .selectAs(EvaluateDO::getSubmitPhone, EvaluateRespVO::getSubmitPhone)
                .selectAs(EvaluateDO::getImage, EvaluateRespVO::getImage)
                .selectAs(EvaluateDO::getName, EvaluateRespVO::getName)
                .selectAs(EvaluateDO::getContent, EvaluateRespVO::getContent)
                .selectAs(EvaluateDO::getStatus, EvaluateRespVO::getStatus)
                .selectAs(EvaluateDO::getScore, EvaluateRespVO::getScore)
                .selectAs(EvaluateDO::getCreateTime, EvaluateRespVO::getCreateTime)
                .selectAs(EvaluateDO::getUpdateTime, EvaluateRespVO::getUpdateTime)
                .selectAs(EvaluateDO::getUpdateBy, EvaluateRespVO::getUpdateBy)
                .selectAs(EvaluateDO::getCreator, EvaluateRespVO::getCreator)
                .selectAs(EvaluateDO::getUpdater, EvaluateRespVO::getUpdater)

                .selectAs(StoreDO::getName, EvaluateRespVO::getStoreName)
                .selectAs(StoreDO::getCode, EvaluateRespVO::getStoreCode)

                .selectAs(LiveOrderDO::getCode, EvaluateRespVO::getOrderCode)
                .selectAs(LiveOrderDO::getLiveInAt, EvaluateRespVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, EvaluateRespVO::getLiveOutAt)

                .selectAs(RoomDO::getName, EvaluateRespVO::getRoomName)
                .selectAs(RoomDO::getNum, EvaluateRespVO::getRoomNum)
                .selectAs(RoomDO::getNickNum, EvaluateRespVO::getRoomNickNum)

                .leftJoin(StoreDO.class, StoreDO::getId, EvaluateDO::getStoreId)
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getId, EvaluateDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, EvaluateDO::getStoreId))
                .leftJoin(RoomDO.class, on -> on
                        .eq(RoomDO::getId, EvaluateDO::getRoomId)
                        .eq(RoomDO::getStoreId, EvaluateDO::getStoreId))

                .eq(EvaluateDO::getDeleted, false)
                .eq(reqVO.getStoreId() != null, EvaluateDO::getStoreId, reqVO.getStoreId())
                .eq(reqVO.getOrderId() != null, EvaluateDO::getOrderId, reqVO.getOrderId())
                .like(StrUtil.isNotBlank(reqVO.getOrderCode()), LiveOrderDO::getCode, StrUtil.trim(reqVO.getOrderCode()))
                .eq(reqVO.getRoomId() != null, EvaluateDO::getRoomId, reqVO.getRoomId())
                .eq(StrUtil.isNotBlank(reqVO.getSubmitPhone()), EvaluateDO::getSubmitPhone, StrUtil.trim(reqVO.getSubmitPhone()))
                .like(StrUtil.isNotBlank(reqVO.getName()), EvaluateDO::getName, StrUtil.trim(reqVO.getName()))
                .like(StrUtil.isNotBlank(reqVO.getContent()), EvaluateDO::getContent, StrUtil.trim(reqVO.getContent()))
                .eq(reqVO.getStatus() != null, EvaluateDO::getStatus, reqVO.getStatus())
                .eq(reqVO.getScore() != null, EvaluateDO::getScore, reqVO.getScore())
                .le(reqVO.getScoreMax() != null, EvaluateDO::getScore, reqVO.getScoreMax())
                .ge(reqVO.getScoreMax() != null, EvaluateDO::getScore, 1)
                .ge(reqVO.getBeginCreateTime() != null, EvaluateDO::getCreateTime, reqVO.getBeginCreateTime())
                .le(reqVO.getEndCreateTime() != null, EvaluateDO::getCreateTime, reqVO.getEndCreateTime())
                .eq(StrUtil.isNotBlank(reqVO.getUpdateBy()), EvaluateDO::getUpdateBy, StrUtil.trim(reqVO.getUpdateBy()));

        if (StrUtil.isNotBlank(reqVO.getRoomKeyword())) {
            String keyword = StrUtil.trim(reqVO.getRoomKeyword());
            wrapper.and(w -> w
                    .like(RoomDO::getNickNum, keyword)
                    .or()
                    .like(RoomDO::getName, keyword)
                    .or()
                    .like(RoomDO::getNum, keyword));
        }

        return wrapper;
    }
}
