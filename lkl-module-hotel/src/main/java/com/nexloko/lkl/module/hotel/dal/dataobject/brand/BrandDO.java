package com.nexloko.lkl.module.hotel.dal.dataobject.brand;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 品牌 DO
 *
 * @author 耐克斯
 */
@TableName("h_brand")
@KeySequence("h_brand_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BrandDO extends BaseDO {

    /**
     * id
     */
    @TableId
    private Integer id;
    /**
     * 不再使用，所属集团ID
     */
    private Long groupId;
    /**
     * 所属门店ID
     */
    private Long storeId;
    /**
     * 不再使用，所属集团
     */
    private String groupName;
    /**
     * 名称
     */
    private String name;
    /**
     * 不再使用，编码
     */
    private String code;
    /**
     * 不再使用，所属区域
     */
    private String region;
    /**
     * 不再使用，logo
     */
    private String logo;
    /**
     * 描述
     */
    private String description;
    /**
     * 状态（0=正常，1=停用）
     */
    private Integer status;
    /**
     * 删除标志（0代表存在，2代表删除）
     */
    private Integer delFlag;
    /**
     * 创建者
     */
    private String createBy;
    /**
     * 更新者
     */
    private String updateBy;
    /**
     * 备注
     */
    private String remark;
    /**
     * 不再使用，管理员用户ID
     */
    private Integer managerId;


}
