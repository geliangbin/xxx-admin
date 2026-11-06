package com.nexloko.lkl.module.hotel.dal.dataobject.testrecord;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 工厂测试记录 DO
 *
 * @author 耐客斯
 */
@TableName("factory_test_record")
@KeySequence("factory_test_record_seq")
@Data
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FactoryTestRecordDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 类型（1=组装测试，2=现场安装）
     */
    private Integer type;
    /**
     * 门锁序列号/唯一编号
     */
    @TableField(value = "lockSn")
    private String lockSn;
    /**
     * 门锁型号
     */
    @TableField(value = "lockModel")
    private String lockModel;
    /**
     * 测试类型
     */
    @TableField(value = "lockType")
    private String lockType;
    /**
     * 测试结果：1=通过，0=不通过
     */
    @TableField(value = "testResult")
    private String testResult;
    /**
     * 测试人ID
     */
    @TableField(value = "testerId")
    private Long testerId;
    /**
     * 手机号码
     */
    @TableField(value = "testerPhone")
    private String testerPhone;
    /**
     * 测试人姓名
     */
    @TableField(value = "testerName")
    private String testerName;
    /**
     * 最后一次广播数据
     */
    @TableField(value = "lastBroadcast")
    private String lastBroadcast;
    /**
     * 描述
     */
    private String description;

    /**
     * 最后一次广播数据
     */
    @TableField(value = "createTime")
    private String createTime;


}
