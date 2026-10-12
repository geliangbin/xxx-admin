package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/** 复用小程序/酒店已有 h_room.deviceNumber 序号字段，无需新增协议配置表。 */
@Mapper
public interface SelfRemoteLockSequenceMapper {
    @Update("UPDATE h_room SET `deviceNumber` = LPAD(LAST_INSERT_ID(" +
        "CASE WHEN `deviceNumber` IS NULL OR `deviceNumber` = '' THEN 1 " +
        " WHEN `deviceNumber` REGEXP '^[0-9]{1,6}$' THEN " +
        " CASE WHEN CAST(`deviceNumber` AS UNSIGNED) >= 999999 THEN 1 " +
        " ELSE CAST(`deviceNumber` AS UNSIGNED) + 1 END ELSE 0 END" +
        "),6,'0') WHERE id=#{roomId} AND store_id=#{storeId} AND deleted=0 " +
        "AND (`deviceNumber` IS NULL OR `deviceNumber`='' OR `deviceNumber` REGEXP '^[0-9]{1,6}$')")
    int increment(@Param("storeId") Long storeId,@Param("roomId") Long roomId);

    /** 必须在与 UPDATE 相同的 Spring 事务/MySQL 连接上读取。 */
    @Select("SELECT LAST_INSERT_ID()")
    Long currentConnectionSequence();
}
