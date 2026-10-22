package com.nexloko.lkl.module.hotel.dal.mysql.dashboard;

import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 只对工单主表分组统计；聊天记录或消息通知不可当成独立工单。 */
@Mapper
public interface DashboardWorkOrderStatsMapper {
    @Select("SELECT type AS type, COUNT(*) AS cnt FROM h_room_extension " +
            "WHERE store_id = #{storeId} AND status = 0 AND deleted = 0 GROUP BY type")
    List<PendingTypeCount> selectPendingTypeCounts(@Param("storeId") Long storeId);

    @Data
    class PendingTypeCount {
        private Integer type;
        private Long cnt;
    }
}
