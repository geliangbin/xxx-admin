package com.nexloko.lkl.module.system.dal.mysql.helpdoc;

import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.helpdoc.HelpDocDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface HelpDocMapper extends BaseMapperX<HelpDocDO> {

    default PageResult<HelpDocDO> selectPage(HelpDocPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<HelpDocDO>()
                .likeIfPresent(HelpDocDO::getTitle, reqVO.getTitle())
                .eqIfPresent(HelpDocDO::getStatus, reqVO.getStatus())
                .orderByAsc(HelpDocDO::getSort)
                .orderByDesc(HelpDocDO::getId));
    }

    default List<HelpDocDO> selectEnabledList() {
        return selectList(new LambdaQueryWrapperX<HelpDocDO>()
                .eq(HelpDocDO::getStatus, CommonStatusEnum.ENABLE.getStatus())
                .orderByAsc(HelpDocDO::getSort)
                .orderByDesc(HelpDocDO::getId));
    }
}
