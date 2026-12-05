package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 酒店门店写卡配置工具类。
 *
 * <p>统一管理 NFC 写卡/读卡使用的门店级参数，避免 PC 前端、B 端小程序或其它业务代码
 * 再各自写死扇区、扇区密码、baseId 生成规则。</p>
 */
public final class CardWriteConfigUtil {

    private CardWriteConfigUtil() {
    }

    /** 默认写卡业务扇区，兼容历史固定值。 */
    public static final int DEFAULT_CARD_SECTOR = 5;

    /** 默认扇区密码，兼容历史本地发卡器参数。 */
    public static final String DEFAULT_CARD_SECTOR_PWD = "FFFFFFFFFFFF";

    /** baseId 固定 4 字节 HEX，也就是 8 位十六进制。 */
    public static final int BASE_ID_HEX_LENGTH = 8;

    /**
     * 取得门店配置中的写卡扇区；未配置时使用默认 5 扇区。
     */
    public static int resolveCardSector(StoreDO store) {
        return normalizeCardSector(store == null ? null : store.getCardSector());
    }

    /**
     * 取得门店配置中的写卡扇区密码；未配置时使用默认密码。
     */
    public static String resolveCardSectorPwd(StoreDO store) {
        return normalizeSectorPwd(store == null ? null : store.getCardSectorPwd());
    }

    /**
     * 规范化写卡扇区。
     *
     * <p>M1 S50 通常为 0~15 扇区，历史业务默认写 5 扇区。为避免误配置厂商保留/未知扇区，
     * 这里限制在 1~15；为空时使用默认 5。</p>
     */
    public static int normalizeCardSector(Integer sector) {
        if (sector == null) {
            return DEFAULT_CARD_SECTOR;
        }
        if (sector < 1 || sector > 15) {
            throw exception(HOTEL_CARD_WRITE_CONFIG_018);
        }
        return sector;
    }

    /**
     * USB / M1 KeyA 固定为6字节、12位HEX。仅兼容历史全F的16位出厂值，
     * 不截断其它16位值，也不静默删除非法字符，避免把错误密码写入实体卡。
     */
    public static String normalizeSectorPwd(String pwd) {
        String hex = pwd == null ? "" : pwd.trim().toUpperCase(Locale.ROOT);
        if (hex.isEmpty() || "FFFFFFFFFFFFFFFF".equals(hex)) {
            return DEFAULT_CARD_SECTOR_PWD;
        }
        if (!hex.matches("[0-9A-F]{12}")) {
            throw exception(HOTEL_CARD_WRITE_CONFIG_019);
        }
        return hex;
    }

    /**
     * 规范化 baseId；为空时返回 null，由上层决定是否生成。
     */
    public static String normalizeBaseId(String baseId) {
        String hex = cleanHex(baseId);
        if (hex.length() == 0) {
            return null;
        }
        if (hex.length() != BASE_ID_HEX_LENGTH) {
            throw exception(HOTEL_CARD_WRITE_CONFIG_020);
        }
        return hex;
    }

    /**
     * 生成新的 baseId。
     *
     * <p>沿用现有算法：把当前时间转换为门锁协议使用的 UTC 4 字节 HEX。</p>
     */
    public static String generateBaseId() {
        try {
            return LockUtil2.getUTCDateTime(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        } catch (Exception e) {
            throw exceptionWithCause(HOTEL_CARD_WRITE_CONFIG_021, e);
        }
    }

    /**
     * 去掉 0x、空格、冒号、横杠等分隔符，只保留 HEX 并转大写。
     */
    public static String cleanHex(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
    }
}
