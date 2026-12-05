package com.nexloko.lkl.module.system.dal.dataobject.helpdoc;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * 帮助中心文档 DO
 */
@TableName("system_help_doc")
@KeySequence("system_help_doc_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class HelpDocDO extends BaseDO {

    @TableId
    private Long id;

    /** 标题 */
    private String title;

    /** 文档链接 */
    private String url;

    /** 显示排序 */
    private Integer sort;

    /** 状态：0=启用，1=停用 */
    private Integer status;

    /** 备注 */
    private String remark;
}
