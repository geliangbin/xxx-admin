package com.nexloko.lkl.module.hotel.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LockUtil2 {

    private static final Logger log = LoggerFactory.getLogger(LockUtil2.class);

    private static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
    private static final String DEFAULT_LOCK_CODE = "00";
    private static final String ACTIVATION_STORE_ID = "FFFFFFFFFFFF";
    private static final int TIME_PARAM_DIVISOR = 300;

    public static void main(String[] args) throws Exception {

        String header = "A4";
        String timeUTC = getUTCTime();
        String storeId = "CCE555AAF091";
        String deviceMac = "CCE555AAF091";
        String messageId = "123456";

        log.info("{}", cmdA0("A0", storeId, deviceMac, messageId));

        //a0 0000f7 6944c589 06eeb9 73 正确的

        //A0 000001 D55CB7EC CEC429 E8 042683

        String body = messageId + timeUTC + "0000000000000002";
//        String body = "0000f76944c589";
//        String body = "000001D55CB7ECCEC429E8";

        //a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d

        //a400002669463c9100000000000000020b08826d 正确的开锁

        //生成3字节校验密码
        String pwd = secret(header + body + deviceMac + "000000000002");
        log.info("密码是：{}", pwd);

        byte crc = calcCrc1(header, body + pwd);
        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        log.info("指令：{}", header + body + pwd + crcStr);

        //A0123456694560845CBF614F
        //A0 0000f86944e980074bc127 //正确的

        //A00000f86944e980

        //A0 000001D55CB7ECCEC429E8042683

        //0xA0,0x00,0x00,0x01,0xD5,0x5C,0xB7,0xEC,0xCE,0xC4,0x29,0xE8,0x04,0x26,0x83
        //0xA0,0x00,0x00,0x01,0xD5,0x5C,0xB7,0xEC,0xCE,0xC4,0x29,0xE8
        //A0000001D55CB7ECCEC4229E8

        /////////////////////////////////////这里是校验密码的

        String bleHex = "A0000001D55CB7ECCEC4229E8";

        //a00000f76944c58906eeb973

        //a00000f76944c58906eeb9

        offlineSecret("", "", "");
    }

    /**
     * 离线密码计算规则
     *
     * @param storeId   店标识
     * @param deviceMac 设备mac
     * @param lockCode  反锁标识  反锁可开:0x01，反锁不可开:0x00
     * @return 6位数密码
     * @throws Exception 异常
     */
    public static String offlineSecret(String storeId, String deviceMac, String lockCode) throws Exception {

//        deviceMac = "E2DDDA434D47";
//        storeId = "FFFFFFFFFFFF";

//        deviceMac = "CF8763D80E30";
//        storeId = "000000000002";

        String timeUTC = toTimeParamHex("");

        // 反锁可开:0x01，反锁不可开:0x00
        // 按当前逻辑保留：直接覆盖入参
        lockCode = DEFAULT_LOCK_CODE;

//        String body="F29A788E82F4FFFFFFFFFFFF0000589CEA";
        String body = deviceMac + storeId + lockCode + timeUTC;

        log.info("参数：{}", body);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] data = hexStringToBytes(body);
        byte[] md5Result = md5.digest(data);

        String md5HexString = toUpperHex(md5Result);
        log.info("MD5 Hex: {}", md5HexString);

        List<Integer> hmacs = new ArrayList<>();
        for (int i = 0; i < md5HexString.length(); i++) {
            hmacs.add((int) md5HexString.charAt(i));
        }

        String pwd = totp4(hmacs.stream().mapToInt(Integer::intValue).toArray());
        String result = convert(pwd);

        log.info("int数据：{}", pwd);
        log.info("密码：{}", result);

        return result;
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() != 11) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    /**
     * 门店标识字符池：26 个大写英文字母 + 10 个数字
     */
    private static final String STORE_CODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    /**
     * 默认门店标识长度
     * 原来是：时间戳10位 + 随机2位 = 12位
     * 这里保持 12 位随机码
     */
    private static final int DEFAULT_STORE_CODE_LENGTH = 12;

    /**
     * 安全随机数生成器
     */
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /**
     * 随机生成门店标识
     *
     * 示例：
     * 8K2P9XQ7M3AZ
     * A9Z3KQ81LP0X
     *
     * 规则：
     * 1. 只包含大写英文字母 A-Z
     * 2. 只包含数字 0-9
     * 3. 默认长度 12 位
     *
     * @return 门店标识
     */
    public static String getStoreId() {
        return getStoreId(DEFAULT_STORE_CODE_LENGTH);
    }

    /**
     * 按指定长度随机生成门店标识
     *
     * @param length 门店标识长度
     * @return 门店标识
     */
    public static String getStoreId(int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("门店标识长度必须大于 0");
        }

        StringBuilder code = new StringBuilder(length);

        for (int i = 0; i < length; i++) {
            int index = SECURE_RANDOM.nextInt(STORE_CODE_CHARS.length());
            code.append(STORE_CODE_CHARS.charAt(index));
        }

        return code.toString();
    }




    public static String secret(String cmd) throws Exception {
        byte[] data = hexStringToBytes(cmd);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] md5Result = md5.digest(data);

        String md5HexString = toUpperHex(md5Result);
//        log.info("MD5 Hex: {}", md5HexString);

        //0F58F6A46431FDAC47756890CF96A9A6
        //0F58F6A46431FDAC47756890CF96A9A6 //正确的

        List<Integer> hmacs = new ArrayList<>();
        for (int i = 0; i < md5HexString.length(); i++) {
            hmacs.add((int) md5HexString.charAt(i));
        }

        return totp4(hmacs.stream().mapToInt(Integer::intValue).toArray());
    }

    public static String cmdA2(String header, String storeId, String deviceMac, String messageId, String mode, String content) throws Exception {
        String timeUTC = getUTCTime();
        String body = messageId + timeUTC;
        body = messageId + timeUTC + mode + content;

        //a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d
        //a400002669463c9100000000000000020b08826d 正确的开锁

        // 这里09 激活，需要先把店标识给FFFFFFFFFFFF
        if (mode.contains("09")) {
            storeId = ACTIVATION_STORE_ID;
        }

        String pwd = LockUtil2.secret(header + body + deviceMac + storeId);
//        log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
//        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA0(String header, String storeId, String deviceMac, String messageId) throws Exception {
//        String header = "A0";
//        String storeId = "000000000002";
//        String deviceMac = "CCE555AAF091";
//        String messageId = "123456";

        String timeUTC = getUTCTime();
        String body = messageId + timeUTC;

        // 指令头（1B)
        // 指令序号（3B）
        // 内容（4B)
        // 校验密码(3B）
        // 校验位1B

        // 生成3字节校验密码
//        String pwd = secret(header+body+deviceMac+storeId);
//        log.info("密码是：{}", pwd);
//
//        byte crc = calcCrc1(header, body + pwd);
//        log.info("CRC = {}", String.format("%02X", crc));
//        String crcStr = String.format("%02X", crc);

//        String header = "A4";
//        String timeUTC = getUTCTime();
//        String deviceMac = device.getDeviceMac();
//        String messageId = "123456";

        body = messageId + timeUTC + "";

        //a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d
        //a400002669463c9100000000000000020b08826d 正确的开锁

        String pwd = LockUtil2.secret(header + body + deviceMac + storeId);
//        log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
//        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA1(String header, String storeId, String deviceMac, String messageId, String fun) throws Exception {
        String timeUTC = getUTCTime();
        String body = messageId + timeUTC + fun;

        String pwd = LockUtil2.secret(header + body + deviceMac + "" + storeId);
        log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static byte[] hexStringToBytes(String hex) {
        int len = hex.length();
        byte[] result = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            result[i / 2] = (byte) Integer.parseInt(hex.substring(i, i + 2), 16);
        }
        return result;
    }

    /**
     * Ruby totp函数的Java实现
     * <p>
     * def totp(hmac)
     * offset = hmac[0] & 0x3F
     * offset = offset % (hmac.length - 5)
     * bin_code = ((hmac[offset] & 0x7f) << 24) | (hmac[offset+1] & 0xff) << 16 | (hmac[offset+2] & 0xff) << 8 | (hmac[offset+3] & 0xff)
     * bin_code % (10 ** 6)
     * end
     */
    public static String totp4(int[] hmac) {
        int offset = hmac[0] & 0x3F;

        if (hmac.length > 5) {
            offset = offset % (hmac.length - 5);
        } else {
            throw new IllegalArgumentException("hmac数组长度必须大于5");
        }

        int binCode = ((hmac[offset] & 0x7f) << 24)
                | ((hmac[offset + 1] & 0xff) << 16)
                | ((hmac[offset + 2] & 0xff) << 8)
                | (hmac[offset + 3] & 0xff);

        Integer result = binCode % (int) Math.pow(10, 6);
        return String.format("%06X", result);
    }

    /**
     * 根据字符串计算校验密码
     *
     * @param hexStr 校验密码前的数据，例如 "A00000f86944e980"
     * @return 校验密码，6位十六进制形式
     * @throws Exception 异常
     */
    public static int calcCheckPwd(String hexStr) throws Exception {
        byte[] data = new byte[hexStr.length() / 2];
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) Integer.parseInt(hexStr.substring(i * 2, i * 2 + 2), 16);
        }

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] md5Bytes = md5.digest(data);

        int offset = md5Bytes[0] & 0x3F;
        offset = offset % (md5Bytes.length - 5);

        int binCode = ((md5Bytes[offset] & 0x7F) << 24)
                | ((md5Bytes[offset + 1] & 0xFF) << 16)
                | ((md5Bytes[offset + 2] & 0xFF) << 8)
                | (md5Bytes[offset + 3] & 0xFF);

        return binCode % 1000000;
    }

    /**
     * 计算 BLE 校验密码
     */
    public static String calcCrcPwd(String macAdd, String bodyHex, String storeId) throws Exception {
        byte[] data = hexToBytes(macAdd);
        byte[] mac = hexToBytes(bodyHex);
        byte[] shopId = hexToBytes(storeId);

        byte[] all = new byte[data.length + mac.length + shopId.length];
        System.arraycopy(data, 0, all, 0, data.length);
        System.arraycopy(mac, 0, all, data.length, mac.length);
        System.arraycopy(shopId, 0, all, data.length + mac.length, shopId.length);

        MessageDigest md5;
        try {
            md5 = MessageDigest.getInstance("MD5");
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
        byte[] md5Bytes = md5.digest(all);

        String md5Hex = bytesToHex(md5Bytes);
        int checkPwd = md5Hex.hashCode();

        log.info("MD5(HEX) = {}", md5Hex);
        log.info("校验密码(int) = {}", checkPwd);

        byte[] checkPwd3 = new byte[3];
        checkPwd3[0] = (byte) ((checkPwd >> 16) & 0xFF);
        checkPwd3[1] = (byte) ((checkPwd >> 8) & 0xFF);
        checkPwd3[2] = (byte) (checkPwd & 0xFF);

        log.info("校验密码(3B) = {}", String.format("%02X%02X%02X", checkPwd3[0], checkPwd3[1], checkPwd3[2]));

        String result = String.format("%02X%02X%02X", checkPwd3[0], checkPwd3[1], checkPwd3[2]);
        log.info("校验密码(3B) = {}", result);
        return result;
    }

    /**
     * 计算 BLE CRC  校验位
     *
     * @param cmdHex  指令，16进制字符串，例如 "A0"
     * @param bodyHex 包内容，16进制字符串，例如 "0000f76944c58906eeb9"
     * @return CRC 1字节
     * @throws Exception 异常
     */
    public static byte calcCrc1(String cmdHex, String bodyHex) throws Exception {
        byte[] cmdBytes = hexToBytes(cmdHex);
        byte[] bodyBytes = hexToBytes(bodyHex);

        byte[] allBytes = new byte[cmdBytes.length + bodyBytes.length];
        System.arraycopy(cmdBytes, 0, allBytes, 0, cmdBytes.length);
        System.arraycopy(bodyBytes, 0, allBytes, cmdBytes.length, bodyBytes.length);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] md5Bytes = md5.digest(allBytes);

        String md5Hex = bytesToHex(md5Bytes).toUpperCase(Locale.ROOT);

        int sum = 0;
        for (int i = 0; i < md5Hex.length(); i++) {
            sum += md5Hex.charAt(i);
        }

        return (byte) (sum % 0xFF);
    }

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] result = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            result[i / 2] = (byte) Integer.parseInt(hex.substring(i, i + 2), 16);
        }
        return result;
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b));
        }
        return sb.toString();
    }

    private static String toUpperHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02X", b & 0xFF));
        }
        return sb.toString();
    }

    /**
     * @param date1 yyyy-MM-dd HH:mm:ss
     * @param hour  小时
     * @return yyyy-MM-dd HH:mm:ss
     * @throws Exception 异常
     */
    public static String subHour(String date1, Integer hour) throws Exception {
        SimpleDateFormat df = new SimpleDateFormat(DATE_TIME_PATTERN);

        Date updateDate = df.parse(date1);

        Calendar c1 = Calendar.getInstance();
        Calendar c2 = Calendar.getInstance();
        Calendar c3 = Calendar.getInstance();
        c1.setTime(updateDate);
        c2.setTime(updateDate);
        c3.setTime(updateDate);
        c3.add(Calendar.HOUR, hour);
        c2.add(Calendar.HOUR, -hour);

        Date date = c2.getTime();
        return df.format(date);
    }

    public static String subMinute(String date1, Integer minute) throws Exception {
        SimpleDateFormat df = new SimpleDateFormat(DATE_TIME_PATTERN);

        Date updateDate = df.parse(date1);

        Calendar c1 = Calendar.getInstance();
        Calendar c2 = Calendar.getInstance();
        Calendar c3 = Calendar.getInstance();
        c1.setTime(updateDate);
        c2.setTime(updateDate);
        c3.setTime(updateDate);
        c3.add(Calendar.MINUTE, minute);
        c2.add(Calendar.MINUTE, +minute);

        Date date = c2.getTime();
//        log.info("{}", df.format(date));

        return df.format(date);
    }

    public static String getUTCTime() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        String timeStr = now.format(DATE_TIME_FORMATTER);

        timeStr = subHour(timeStr, 8);
//        timeStr = subMinute(timeStr, 5);

//        String timeStr = "2025-12-18 05:29:25";

        LocalDateTime ldt = LocalDateTime.parse(timeStr, DATE_TIME_FORMATTER);
        long unixSeconds = ldt.toEpochSecond(ZoneOffset.UTC);
        String hex1 = String.format("%08X", unixSeconds);

//        log.info("Unix秒 = {}", unixSeconds);
//        log.info("HEX = {}", hex1);

        //A2 696216 FA0900000000000207157863
        //A0 696216 FA066EB792

        String hex = hex1;
        long unixSeconds1 = Long.parseUnsignedLong(hex, 16);
        Instant instant = Instant.ofEpochSecond(unixSeconds1);

        String utcTime = DateTimeFormatter
                .ofPattern(DATE_TIME_PATTERN)
                .withZone(ZoneOffset.UTC)
                .format(instant);

//        log.info("Unix秒 = {}", unixSeconds);
        log.info("UTC时间 = {}", utcTime);

        return hex1;
    }

    /**
     * @param timeStr yyyy-MM-dd HH:mm:ss
     * @return 返回12位 UTC 时间
     * @throws Exception 异常
     */
    public static String getUTCDateTime(String timeStr) throws Exception {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
//        LocalDateTime now = LocalDateTime.now();
//        String timeStr = now.format(formatter);

//        LocalDateTime now =
//                LocalDateTime.parse(timeStr, formatter);

        timeStr = subHour(timeStr, 8);
//        timeStr = subMinute(timeStr, 5);

//        String timeStr = "2025-12-18 05:29:25";

        LocalDateTime ldt = LocalDateTime.parse(timeStr, formatter);
        long unixSeconds = ldt.toEpochSecond(ZoneOffset.UTC);
        String hex1 = String.format("%08X", unixSeconds);

//        log.info("Unix秒 = {}", unixSeconds);
//        log.info("HEX = {}", hex1);

        //A2 696216 FA0900000000000207157863
        //A0 696216 FA066EB792

        String hex = hex1;
        long unixSeconds1 = Long.parseUnsignedLong(hex, 16);
        Instant instant = Instant.ofEpochSecond(unixSeconds1);

        String utcTime = DateTimeFormatter
                .ofPattern(DATE_TIME_PATTERN)
                .withZone(ZoneOffset.UTC)
                .format(instant);

//        log.info("Unix秒 = {}", unixSeconds);
        log.info("UTC时间 = {}", utcTime);

        return hex1;
    }

    /**
     * 4字节Hex去掉高字节，转成6位数字字符串
     *
     * @param hex 例如：0x00014EC2
     * @return 例如：085698
     */
    public static String convert(String hex) {
        hex = hex.replace("0x", "").replace("0X", "");
        int value = Integer.parseInt(hex, 16);
        int low3Bytes = value & 0x00FFFFFF;
        int decimal = low3Bytes;
        return String.format("%06d", decimal);
    }

    public static String getUTCTime2() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        String timeStr = now.format(DATE_TIME_FORMATTER);

//        timeStr = subHour(timeStr, 8);
//        timeStr = subMinute(timeStr, 5);

        timeStr = "2025-03-17 16:53:30";
//        timeStr = subMinute(timeStr, 5);

        LocalDateTime ldt = LocalDateTime.parse(timeStr, DATE_TIME_FORMATTER);
        long unixSeconds = ldt.toEpochSecond(ZoneOffset.UTC);

        Instant instant = Instant.ofEpochSecond(unixSeconds);
        String utcTime = DateTimeFormatter
                .ofPattern(DATE_TIME_PATTERN)
                .withZone(ZoneOffset.UTC)
                .format(instant);

        log.info("UTC时间：{}", utcTime);

        String hex1 = String.format("%08X", unixSeconds);

        log.info("Unix秒 = {}", unixSeconds);
        log.info("HEX = {}", hex1);

        //A2 696216 FA0900000000000207157863
        //A0 696216 FA066EB792

        // 16进制 UTC 时间
//        String hex = hex1;

//        // 1. 转十进制（Unix 秒）
//        long unixSeconds1 = Long.parseUnsignedLong(hex, 16);
//
//        // 2. 转 UTC 时间
//        Instant instant = Instant.ofEpochSecond(unixSeconds1);
//
//        // 3. 格式化
//        String utcTime = DateTimeFormatter
//                .ofPattern("yyyy-MM-dd HH:mm:ss")
//                .withZone(ZoneOffset.UTC)
//                .format(instant);
//
//        log.info("Unix秒 = {}", unixSeconds);
//        log.info("UTC时间 = {}", utcTime);

        return hex1;
    }

    /**
     * yyyy-MM-dd HH:mm:ss → 4字节时间参数 Hex
     *
     * @param dateTimeStr 例如：2025-03-17 16:53:30
     * @return 例如：0x00589CEA
     */
    public static String toTimeParamHex(String dateTimeStr) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
        LocalDateTime now = LocalDateTime.now();
        String timeStr = now.format(formatter);

        dateTimeStr = timeStr;

        LocalDateTime dateTime = LocalDateTime.parse(dateTimeStr, formatter);

        long unixTime = dateTime.toEpochSecond(ZoneOffset.ofHours(8));
        long timeParam = unixTime / TIME_PARAM_DIVISOR;
//        String hex = String.format("0x%08X", timeParam);
        String hex = String.format("%08X", timeParam);

        log.info("时间：{}", dateTimeStr);
        log.info("Unix 时间：{}", unixTime);
        log.info("时间参数：{}", timeParam);
        log.info("4 byte Hex：{}", hex);

        return hex;
    }

    public static String getTime() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
//        log.info("当前时间: {}", now.format(formatter));

        long unixTimestamp = Instant.now().getEpochSecond();
//        long unixTimestamp = 1742201610L; //案例的时间

//        log.info("Unix时间戳(秒): {}", unixTimestamp);

        long timeParam = unixTimestamp / TIME_PARAM_DIVISOR;
//        log.info("时间参数: {}", timeParam);

        int intValue = (int) timeParam;
//        log.info("int值: {} (0x{})", intValue, Integer.toHexString(intValue).toUpperCase());

        return Integer.toHexString(intValue).toUpperCase() + "";
    }

    public static String timeConverter() {
        return "";
    }

    // 二进制转时间
    public static String reverseTimeConverter() {
        String hex = "0059D45A";

        int timeParam = Integer.parseUnsignedInt(hex, 16);
        long unixTime = (long) timeParam * TIME_PARAM_DIVISOR;

        LocalDateTime dateTime = LocalDateTime.ofInstant(
                Instant.ofEpochSecond(unixTime),
                ZoneId.of("Asia/Shanghai")
        );

        log.info("时间参数 = {}", timeParam);
        log.info("UnixTime = {}", unixTime);
        log.info("时间 = {}", dateTime);
        return "";
    }
}