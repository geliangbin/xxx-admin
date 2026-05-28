package com.nexloko.lkl.module.hotel.dal.dataobject.bill;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 酒店发票管理 DO
 *
 * @author 耐克斯
 */
@TableName("h_bill")
@KeySequence("h_bill_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 门店ID
     */
    private Long storeId;
    /**
     * 处理部门ID，一般为财务部
     */
    private Long deptId;
    /**
     * 用户手机号码
     */
    private String phone;
    /**
     * 发票类型
     */
    private String type;
    /**
     * 接收邮箱
     */
    private String mail;
    /**
     * 发票格式
     */
    private String format;
    /**
     * 公司id
     */
    private Long companyId;
    /**
     * 备注
     */
    private String remark;
    /**
     * 状态（0=申请中，1=已开发票）
     */
    private Boolean status;


}
