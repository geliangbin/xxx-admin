package com.nexloko.lkl.module.infra.dal.dataobject.file;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("infra_file")
public class FileDO extends BaseDO {

    @TableId
    private Long id;

    /**
     * 文件客户端编码，如 dev-local / prod-oss
     */
    private String clientCode;

    /**
     * 原始文件名
     */
    private String name;

    /**
     * 存储路径
     */
    private String path;

    /**
     * 访问地址
     */
    private String url;

    /**
     * MIME 类型
     */
    private String type;

    /**
     * 文件大小
     */
    private Long size;
}