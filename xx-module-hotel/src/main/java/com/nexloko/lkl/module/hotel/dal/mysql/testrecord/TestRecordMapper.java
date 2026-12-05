package com.nexloko.lkl.module.hotel.dal.mysql.testrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.TestRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.TestRecordDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 门锁测试记录 Mapper
 *
 * @author jack
 */
@Mapper
public interface TestRecordMapper extends BaseMapperX<TestRecordDO> {

    default PageResult<TestRecordDO> selectPage(TestRecordPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<TestRecordDO>()
                // 字符串查询，列表页一般更适合模糊匹配
                .likeIfPresent(TestRecordDO::getLockSn, reqVO.getLockSn())
                .likeIfPresent(TestRecordDO::getLockModel, reqVO.getLockModel())
                .eqIfPresent(TestRecordDO::getLockType, reqVO.getLockType())
                .eqIfPresent(TestRecordDO::getTestResult, reqVO.getTestResult())
                .likeIfPresent(TestRecordDO::getFailReason, reqVO.getFailReason())
                .eqIfPresent(TestRecordDO::getTesterId, reqVO.getTesterId())
                .likeIfPresent(TestRecordDO::getTesterPhone, reqVO.getTesterPhone())
                .likeIfPresent(TestRecordDO::getTesterName, reqVO.getTesterName())

                // 时间范围查询
                .betweenIfPresent(TestRecordDO::getTestTime, reqVO.getTestTime())
                .betweenIfPresent(TestRecordDO::getUploadTime, reqVO.getUploadTime())
                .betweenIfPresent(TestRecordDO::getCreateTime, reqVO.getCreateTime())

                // 其他文本字段
                .likeIfPresent(TestRecordDO::getRemark, reqVO.getRemark())
                .likeIfPresent(TestRecordDO::getLastBroadcast, reqVO.getLastBroadcast())
                .likeIfPresent(TestRecordDO::getDescription, reqVO.getDescription())

                // 排序
                .orderByDesc(TestRecordDO::getId));
    }

}