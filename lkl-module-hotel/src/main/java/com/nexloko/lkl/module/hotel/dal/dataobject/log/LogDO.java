package com.nexloko.lkl.module.hotel.dal.dataobject.log;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 日志记录 DO
 *
 * @author jack
 */
@TableName("lock_log")
@KeySequence("lock_log_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogDO extends BaseDO {

    /**
     * MongoDB 文档 ID，非 MySQL 字段，仅用于前端兜底展示 / row-key。
     */
    @TableField(exist = false)
    private String mongoId;

    /**
     * 租户 ID，MongoDB 查询返回时使用，非 MySQL 实体字段。
     */
    @TableField(exist = false)
    private Long tenantId;

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 酒店id
     */

    private Long storeId;
    /**
     * 设备id
     */
    @TableField("deviceId")
    private Long deviceId;
    /**
     * 房间号
     */
    private String room;
    /**
     * 类型（1=后台生成，2=设备回调）
     */
    private Integer type;
    /**
     * 日志信息
     */

    @TableField("contentStr")
    private String contentStr;
    /**
     * 命令头
     */
    private String cmd;
    /**
     * 下发指令头
     */

    @TableField("sendCmd")
    private String sendCmd;
    /**
     * 消息id
     */

    @TableField("messageId")
    private String messageId;
    /**
     * 数据来源
     */
    private String source;
    /**
     * 执行结果
     */
    @TableField("executeResult")
    private String executeResult;
    /**
     * 电量
     */
    private String power;
    /**
     * 固件版本
     */
    private String version;
    /**
     * 上报时间
     */

    @TableField("sendTime")
    private LocalDateTime sendTime;
    /**
     * 设备mac
     */
    @TableField("deviceMac")
    private String deviceMac;
    /**
     * 店标识
     */
    private String storeCode;
    /**
     * 激活状态
     */
    private String activation;
    /**
     * 协议版本
     */
    private String protocol;
    /**
     * 硬件版本
     */
    private String hardware;
    /**
     * 固件版本
     */
    private String firmware;
    /**
     * 读卡扇区
     */
    @TableField("readCardRegion")
    private String readCardRegion;
    /**
     * 校验位
     */
    private String crc;
    /**
     * 存储历史当前块序号
     */

    @TableField("recordMessageId")
    private String recordMessageId;
    /**
     * 楼栋
     */
    private String building;
    /**
     * 楼层
     */
    private String floor;
    /**
     * 功能模式
     */
    @TableField("functionMode")
    private String functionMode;
    /**
     * 内容
     */
    private String content;
    /**
     * 基准id
     */
    @TableField("baseId")
    private String baseId;
    /**
     * 上次用户
     */
    private String phone;
    /**
     * 描述
     */
    private String description;

}