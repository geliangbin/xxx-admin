package com.nexloko.lkl.module.hotel.dal.mysql.store;

import com.nexloko.lkl.module.hotel.controller.admin.store.vo.CardLogConfigRespVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CardLogConfigMapper {

    @Options(useCache = false)
    @Select("SELECT id AS storeId, card_log_sector AS cardSector, card_log_sector_pwd AS cardSectorPwd, "
            + "card_log_config_version AS version FROM h_store WHERE id = #{storeId} AND deleted = 0")
    CardLogConfigRespVO selectConfig(@Param("storeId") Long storeId);

    @Select("SELECT card_log_sector FROM h_store WHERE id = #{storeId} AND deleted = 0 FOR UPDATE")
    Integer selectSectorForUpdate(@Param("storeId") Long storeId);

    @Update("UPDATE h_store SET card_log_sector = #{sector,jdbcType=INTEGER}, "
            + "card_log_sector_pwd = #{password,jdbcType=CHAR}, card_log_config_version = card_log_config_version + 1 "
            + "WHERE id = #{storeId} AND deleted = 0 AND card_log_config_version = #{version}")
    int updateIfCurrent(@Param("storeId") Long storeId, @Param("sector") Integer sector,
                        @Param("password") String password, @Param("version") Integer version);
}
