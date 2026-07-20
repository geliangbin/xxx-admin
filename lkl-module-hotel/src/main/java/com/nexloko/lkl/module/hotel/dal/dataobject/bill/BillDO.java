package com.nexloko.lkl.module.hotel.dal.dataobject.bill;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 酒店发票申请 DO。
 *
 * <p>兼容历史 h_bill 表中的 companyId、billFile、emailStatus、updateBy、updateTime
 * 等驼峰字段，同时保留新框架 BaseDO 的 create_time/update_time/updater/deleted 字段。</p>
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

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @TableField("store_id")
    private Long storeId;

    @TableField("dept_id")
    private Long deptId;

    private String phone;

    /** 企业单位、非企业单位、个人等。 */
    private String type;

    private String mail;

    /** PDF、OFD、XML 等。 */
    private String format;

    @TableField("companyId")
    private Long companyId;

    private String remark;

    /** 0=申请中，1=已开具，2=已拒绝，3=已取消。 */
    private Integer status;

    /** 历史字段：发票文件下载地址。 */
    @TableField("billFile")
    private String billFile;

    /** 0=未发送，1=已发送，2=发送失败。 */
    @TableField("emailStatus")
    private Integer emailStatus;

    /** 历史业务处理人字段。 */
    @TableField("updateBy")
    private String updateBy;

    /** 历史业务处理时间字段。 */
    @TableField("updateTime")
    private LocalDateTime processedTime;

    /** 拒绝原因。 */
    @TableField("rejectReason")
    private String rejectReason;
}
