package com.nexloko.lkl.framework.common.util.date;

import cn.hutool.core.date.LocalDateTimeUtil;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/**
 * 时间工具类
 *
 * @author jack
 */
public class DateUtils {

    /**
     * 时区 - 默认
     */
    public static final String TIME_ZONE_DEFAULT = "GMT+8";

    /**
     * 秒转换成毫秒
     */
    public static final long SECOND_MILLIS = 1000L;
    public static final long MINUTE_MILLIS = 60 * SECOND_MILLIS;
    public static final long HOUR_MILLIS = 60 * MINUTE_MILLIS;
    public static final long DAY_MILLIS = 24 * HOUR_MILLIS;

    /**
     * 常用格式
     */
    public static final String FORMAT_YEAR_MONTH_DAY = "yyyy-MM-dd";
    public static final String FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND = "yyyy-MM-dd HH:mm:ss";
    public static final String FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND_MILLISECOND = "yyyy-MM-dd HH:mm:ss.SSS";
    public static final String FORMAT_HOUR_MINUTE_SECOND = "HH:mm:ss";

    /**
     * 兼容旧代码常量命名
     */
    public static final String YYYY_MM_DD = FORMAT_YEAR_MONTH_DAY;
    public static final String YYYY_MM_DD_HH_MM_SS = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;
    public static final String YYYY_MM_DD_HH_MM_SS_SSS = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND_MILLISECOND;
    public static final String HH_MM_SS = FORMAT_HOUR_MINUTE_SECOND;

    private DateUtils() {
    }

    /**
     * 获取当前 Date
     */
    public static Date getNowDate() {
        return new Date();
    }

    /**
     * 获取当前 LocalDateTime
     */
    public static LocalDateTime getNowLocalDateTime() {
        return LocalDateTime.now();
    }

    /**
     * 将 LocalDateTime 转换成 Date
     *
     * @param date LocalDateTime
     * @return Date
     */
    public static Date of(LocalDateTime date) {
        if (date == null) {
            return null;
        }
        ZonedDateTime zonedDateTime = date.atZone(ZoneId.systemDefault());
        Instant instant = zonedDateTime.toInstant();
        return Date.from(instant);
    }

    /**
     * 将 Date 转换成 LocalDateTime
     *
     * @param date Date
     * @return LocalDateTime
     */
    public static LocalDateTime of(Date date) {
        if (date == null) {
            return null;
        }
        Instant instant = date.toInstant();
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    /**
     * 增加一段 Duration 后的时间
     */
    public static Date addTime(Duration duration) {
        if (duration == null) {
            return getNowDate();
        }
        return new Date(System.currentTimeMillis() + duration.toMillis());
    }

    /**
     * Date 是否过期
     */
    public static boolean isExpired(Date date) {
        return date != null && getNowDate().after(date);
    }

    /**
     * LocalDateTime 是否过期
     */
    public static boolean isExpired(LocalDateTime time) {
        return time != null && LocalDateTime.now().isAfter(time);
    }

    /**
     * 创建指定时间
     *
     * @param year  年
     * @param month 月
     * @param day   日
     * @return 指定时间
     */
    public static Date buildTime(int year, int month, int day) {
        return buildTime(year, month, day, 0, 0, 0);
    }

    /**
     * 创建指定时间
     *
     * @param year   年
     * @param month  月
     * @param day    日
     * @param hour   小时
     * @param minute 分钟
     * @param second 秒
     * @return 指定时间
     */
    public static Date buildTime(int year, int month, int day,
                                 int hour, int minute, int second) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.YEAR, year);
        calendar.set(Calendar.MONTH, month - 1);
        calendar.set(Calendar.DAY_OF_MONTH, day);
        calendar.set(Calendar.HOUR_OF_DAY, hour);
        calendar.set(Calendar.MINUTE, minute);
        calendar.set(Calendar.SECOND, second);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    /**
     * 比较两个 Date，取最大值
     */
    public static Date max(Date a, Date b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.compareTo(b) > 0 ? a : b;
    }

    /**
     * 比较两个 LocalDateTime，取最大值
     */
    public static LocalDateTime max(LocalDateTime a, LocalDateTime b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    /**
     * 是否今天
     */
    public static boolean isToday(LocalDateTime date) {
        return date != null && LocalDateTimeUtil.isSameDay(date, LocalDateTime.now());
    }

    /**
     * 是否昨天
     */
    public static boolean isYesterday(LocalDateTime date) {
        return date != null && LocalDateTimeUtil.isSameDay(date, LocalDateTime.now().minusDays(1));
    }

    /**
     * 将 Date 转化为字符串
     */
    public static String parseDateToStr(String format, Date date) {
        if (format == null || format.trim().isEmpty()) {
            throw new IllegalArgumentException("日期格式不能为空");
        }
        if (date == null) {
            return null;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(format);
        sdf.setTimeZone(TimeZone.getTimeZone(TIME_ZONE_DEFAULT));
        return sdf.format(date);
    }

    /**
     * 将 LocalDateTime 转换为字符串
     */
    public static String parseDateToStr(String format, LocalDateTime dateTime) {
        if (format == null || format.trim().isEmpty()) {
            throw new IllegalArgumentException("日期格式不能为空");
        }
        if (dateTime == null) {
            return null;
        }
        return dateTime.format(DateTimeFormatter.ofPattern(format));
    }

    /**
     * 将字符串转换为 Date
     */
    public static Date parseStrToDate(String format, String text) {
        if (format == null || format.trim().isEmpty()) {
            throw new IllegalArgumentException("日期格式不能为空");
        }
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(format);
            sdf.setTimeZone(TimeZone.getTimeZone(TIME_ZONE_DEFAULT));
            return sdf.parse(text);
        } catch (ParseException e) {
            throw new IllegalArgumentException("时间解析失败，text=" + text + ", format=" + format, e);
        }
    }

    /**
     * 将字符串转换为 LocalDateTime
     */
    public static LocalDateTime parseStrToLocalDateTime(String format, String text) {
        if (format == null || format.trim().isEmpty()) {
            throw new IllegalArgumentException("日期格式不能为空");
        }
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        return LocalDateTime.parse(text, DateTimeFormatter.ofPattern(format));
    }

    /**
     * 获取某一天开始时间
     */
    public static Date beginOfDay(Date date) {
        if (date == null) {
            return null;
        }
        LocalDateTime localDateTime = of(date);
        LocalDateTime start = localDateTime.toLocalDate().atStartOfDay();
        return of(start);
    }

    /**
     * 获取某一天结束时间
     */
    public static Date endOfDay(Date date) {
        if (date == null) {
            return null;
        }
        LocalDateTime localDateTime = of(date);
        LocalDateTime end = localDateTime.toLocalDate().atTime(LocalTime.MAX);
        return of(end);
    }

    /**
     * 增加分钟
     */
    public static Date plusMinutes(Date date, long minutes) {
        if (date == null) {
            return null;
        }
        return new Date(date.getTime() + minutes * MINUTE_MILLIS);
    }

    /**
     * 增加小时
     */
    public static Date plusHours(Date date, long hours) {
        if (date == null) {
            return null;
        }
        return new Date(date.getTime() + hours * HOUR_MILLIS);
    }

    /**
     * 增加天数
     */
    public static Date plusDays(Date date, long days) {
        if (date == null) {
            return null;
        }
        return new Date(date.getTime() + days * DAY_MILLIS);
    }

    /**
     * 计算两个时间相差毫秒数
     */
    public static long betweenMillis(Date start, Date end) {
        if (start == null || end == null) {
            return 0L;
        }
        return end.getTime() - start.getTime();
    }

    /**
     * 计算两个时间相差秒数
     */
    public static long betweenSeconds(Date start, Date end) {
        return betweenMillis(start, end) / SECOND_MILLIS;
    }

    /**
     * 转时间戳
     */
    public static long toTimestamp(Date date) {
        return date == null ? 0L : date.getTime();
    }

    /**
     * 时间戳转 Date
     */
    public static Date fromTimestamp(Long timestamp) {
        return timestamp == null ? null : new Date(timestamp);
    }
}