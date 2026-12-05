package com.nexloko.lkl.module.hotel.dal.dataobject.testrecord;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 门锁测试记录 DO
 *
 * @author jack
 */
@TableName("lock_test_record")
@KeySequence("lock_test_record_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TestRecordDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 门锁序列号/唯一编号
     */
    @TableField("lockSn")
    private String lockSn;
    /**
     * 门锁型号
     */
    @TableField("lockModel")
    private String lockModel;
    /**
     * 测试类型
     */
    @TableField("lockType")
    private String lockType;
    /**
     * 测试结果：1=通过，0=不通过
     */
    @TableField("testResult")
    private Integer testResult;
    /**
     * 失败原因
     */
    @TableField("failReason")
    private String failReason;
    /**
     * 测试人ID
     */
    @TableField("testerId")
    private Long testerId;
    /**
     * 手机号码
     */
    @TableField("testerPhone")
    private String testerPhone;
    /**
     * 测试人姓名
     */
    @TableField("testerName")
    private String testerName;
    /**
     * 测试时间
     */
    @TableField("testTime")
    private LocalDateTime testTime;
    /**
     * 数据上传时间
     */

    @TableField("uploadTime")
    private LocalDateTime uploadTime;
    /**
     * 备注
     */
    private String remark;
    /**
     * 最后一次广播数据
     */
    @TableField("lastBroadcast")
    private String lastBroadcast;
    /**
     * 描述
     */
    private String description;


}