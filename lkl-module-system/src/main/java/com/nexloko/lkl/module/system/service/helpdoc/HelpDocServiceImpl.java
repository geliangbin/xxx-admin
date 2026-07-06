package com.nexloko.lkl.module.system.service.helpdoc;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.helpdoc.vo.HelpDocSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.helpdoc.HelpDocDO;
import com.nexloko.lkl.module.system.dal.mysql.helpdoc.HelpDocMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

@Service
@Validated
public class HelpDocServiceImpl implements HelpDocService {

    @Resource
    private HelpDocMapper helpDocMapper;

    @Override
    public Long createHelpDoc(HelpDocSaveReqVO createReqVO) {
        HelpDocDO helpDoc = BeanUtils.toBean(createReqVO, HelpDocDO.class);
        helpDocMapper.insert(helpDoc);
        return helpDoc.getId();
    }

    @Override
    public void updateHelpDoc(HelpDocSaveReqVO updateReqVO) {
        HelpDocDO helpDoc = BeanUtils.toBean(updateReqVO, HelpDocDO.class);
        helpDocMapper.updateById(helpDoc);
    }

    @Override
    public void deleteHelpDoc(Long id) {
        helpDocMapper.deleteById(id);
    }

    @Override
    public HelpDocDO getHelpDoc(Long id) {
        return helpDocMapper.selectById(id);
    }

    @Override
    public PageResult<HelpDocDO> getHelpDocPage(HelpDocPageReqVO pageReqVO) {
        return helpDocMapper.selectPage(pageReqVO);
    }

    @Override
    public List<HelpDocDO> getEnabledHelpDocList() {
        return helpDocMapper.selectEnabledList();
    }
}
