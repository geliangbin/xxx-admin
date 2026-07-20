package com.nexloko.lkl.module.hotel.dal.dataobject.billcompany;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 发票抬头信息 DO。
 *
 * <p>历史表 h_bill_company 使用 taxNumber、companyPhone、bankName、bankCardNumber
 * 等驼峰字段，因此这里显式声明数据库字段名，避免 MyBatis-Plus 自动转下划线后查询失败。</p>
 */
@TableName("h_bill_company")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillCompanyDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String phone;

    private String name;

    @TableField("taxNumber")
    private String taxNumber;

    private String address;

    @TableField("companyPhone")
    private String companyPhone;

    @TableField("bankName")
    private String bankName;

    @TableField("bankCardNumber")
    private String bankCardNumber;

    /** 0=普通抬头，1=默认抬头 */
    private Integer status;

    @TableField("create_time")
    private LocalDateTime createTime;
}
