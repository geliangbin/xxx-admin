package com.nexloko.lkl.module.system.service.helpdoc;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.helpdoc.HelpDocDO;

import javax.validation.Valid;
import java.util.List;

public interface HelpDocService {

    Long createHelpDoc(@Valid HelpDocSaveReqVO createReqVO);

    void updateHelpDoc(@Valid HelpDocSaveReqVO updateReqVO);

    void deleteHelpDoc(Long id);

    HelpDocDO getHelpDoc(Long id);

    PageResult<HelpDocDO> getHelpDocPage(HelpDocPageReqVO pageReqVO);

    List<HelpDocDO> getEnabledHelpDocList();
}
