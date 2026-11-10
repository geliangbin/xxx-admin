package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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

        // a0 0000f7 6944c589 06eeb9 73 正确的

        // A0 000001 D55CB7EC CEC429 E8 042683

        String body = messageId + timeUTC + "0000000000000002";
        // String body = "0000f76944c589";
        // String body = "000001D55CB7ECCEC429E8";

        // a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d

        // a400002669463c9100000000000000020b08826d 正确的开锁

        // 生成3字节校验密码
        String pwd = secret(header + body + deviceMac + "000000000002");
        log.info("密码是：{}", pwd);

        byte crc = calcCrc1(header, body + pwd);
        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        log.info("指令：{}", header + body + pwd + crcStr);

        // A0123456694560845CBF614F
        // A0 0000f86944e980074bc127 //正确的

        // A00000f86944e980

        // A0 000001D55CB7ECCEC429E8042683

        // 0xA0,0x00,0x00,0x01,0xD5,0x5C,0xB7,0xEC,0xCE,0xC4,0x29,0xE8,0x04,0x26,0x83
        // 0xA0,0x00,0x00,0x01,0xD5,0x5C,0xB7,0xEC,0xCE,0xC4,0x29,0xE8
        // A0000001D55CB7ECCEC4229E8

        ///////////////////////////////////// 这里是校验密码的

        String bleHex = "A0000001D55CB7ECCEC4229E8";

        // a00000f76944c58906eeb973

        // a00000f76944c58906eeb9

        offlineSecret("", "", "");
    }

    /**
     * 离线密码计算规则（默认5分钟有效期）
     *
     * @param storeId   店标识
     * @param deviceMac 设备mac
     * @param lockCode  反锁标识 反锁可开:0x01，反锁不可开:0x00
     * @return 6位数密码
     * @throws Exception 异常
     */
    public static String offlineSecret(String storeId, String deviceMac, String lockCode) throws Exception {
        return offlineSecret(storeId, deviceMac, lockCode, TIME_PARAM_DIVISOR);
    }

    /**
     * 离线密码计算规则（自定义有效期）
     *
     * @param storeId      店标识
     * @param deviceMac    设备mac
     * @param lockCode     反锁标识 反锁可开:0x01，反锁不可开:0x00
     * @param validSeconds 时间粒度（秒），默认300（5分钟），传600为10分钟，传900为15分钟
     * @return 6位数密码
     * @throws Exception 异常
     */
    public static String offlineSecret(String storeId, String deviceMac, String lockCode, int validSeconds)
            throws Exception {

        // deviceMac = "E2DDDA434D47";
        // storeId = "FFFFFFFFFFFF";

        // deviceMac = "CF8763D80E30";
        // storeId = "000000000002";

        String timeUTC = toTimeParamHex("", validSeconds);

        // 反锁可开:0x01，反锁不可开:0x00
        // 按当前逻辑保留：直接覆盖入参
        lockCode = DEFAULT_LOCK_CODE;

        // String body="F29A788E82F4FFFFFFFFFFFF0000589CEA";
        String body = deviceMac + storeId + lockCode + timeUTC;

        log.info("参数：validSeconds={}, body={}", validSeconds, body);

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

    // 随机生成店标识
    public static String getStoreId() {
        long seconds = System.currentTimeMillis() / 1000;
        int random = (int) (Math.random() * 100);
        return seconds + String.format("%02d", random);
    }

    /**
     * 十六进制字符串规范化：去掉 0x、空格、冒号、横杠等分隔符，并转大写。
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

    /**
     * 左补 0 到固定字节长度。
     */
    public static String leftPadHex(String value, int byteLen, String fieldName) {
        String hex = cleanHex(value);
        int targetLen = byteLen * 2;
        if (hex.length() > targetLen) {
            throw exception(HOTEL_LOCK_UTIL2_024, fieldName, byteLen, value);
        }
        while (hex.length() < targetLen) {
            hex = "0" + hex;
        }
        return hex;
    }

    /**
     * 右补 0 到固定十六进制字符长度（與前端 zeroPadding 一致）。
     */
    public static String rightPadHex(String value, int totalLen) {
        if (value == null) {
            value = "";
        }
        String hex = cleanHex(value);
        StringBuilder sb = new StringBuilder(hex);
        while (sb.length() < totalLen) {
            sb.append("0");
        }
        return sb.toString();
    }

    /**
     * 规范化 6B 门店店标识。未激活/空值时按协议默认 FFFFFFFFFFFF。
     */
    public static String normalizeStoreIdHex(String storeId) {
        String hex = cleanHex(storeId);
        if (hex.length() == 0) {
            return ACTIVATION_STORE_ID;
        }
        if (hex.length() != 12) {
            throw exception(HOTEL_LOCK_UTIL2_025, storeId);
        }
        return hex;
    }

    /**
     * 规范化 6B 设备 MAC。
     */
    public static String normalizeDeviceMacHex(String deviceMac) {
        String hex = cleanHex(deviceMac);
        if (hex.length() != 12) {
            throw exception(HOTEL_LOCK_UTIL2_026, deviceMac);
        }
        return hex;
    }

    /**
     * 生成当前 UTC 秒对应的 4B HEX。
     */
    public static String getCurrentUTCTimeHex() {
        return getFutureUTCTime(0);
    }

    /**
     * 生成当前 UTC + N 秒对应的 4B HEX。
     * A4 开锁/关锁指令的“有效期 UTC 时间”应当是未来时间，建议 5~10 秒，避免服务器/门锁时钟误差导致 E5 过期。
     */
    public static String getFutureUTCTime(int afterSeconds) {
        long epochSecond = Instant.now().getEpochSecond() + Math.max(0, afterSeconds);
        return String.format("%08X", epochSecond);
    }

    /**
     * A4 门锁指令。
     * 格式：A4 + 指令序号3B + 有效期UTC4B + 楼栋1B + 楼层2B + 基准ID4B + 功能模式1B + 校验密码3B + CRC1B。
     */
    public static String cmdA4(String storeId,
            String deviceMac,
            String messageId,
            String validUtcTime,
            String building,
            String floor,
            String baseId,
            String functionMode) throws Exception {
        String header = "A4";
        String hotelUuid = normalizeStoreIdHex(storeId);
        String mac = normalizeDeviceMacHex(deviceMac);
        String body = leftPadHex(messageId, 3, "A4指令序号")
                + leftPadHex(validUtcTime, 4, "A4有效期UTC时间")
                + leftPadHex(building, 1, "A4楼栋标识")
                + leftPadHex(floor, 2, "A4楼层标识")
                + leftPadHex(baseId, 4, "A4基准ID")
                + leftPadHex(functionMode, 1, "A4功能模式");

        String pwd = LockUtil2.secret(header + body + mac + hotelUuid);
        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        String crcStr = String.format("%02X", crc & 0xFF);
        return header + body + pwd + crcStr;
    }

    /**
     * A4 干接点开门指令。
     *
     * 协议格式：10B / 20 HEX
     * A4(1B) + 指令序号(3B) + 有效期UTC时间(4B) + 功能模式(1B) + 校验位(1B)。
     *
     * 功能模式：
     * 0D = 开锁-干接点普通权限
     * 0E = 开锁-干接点应急权限
     */
    public static String cmdA4DryContactOpen10(String messageId,
            String validUtcTime,
            String functionMode) throws Exception {
        String header = "A4";
        String body = leftPadHex(messageId, 3, "A4指令序号")
                + leftPadHex(validUtcTime, 4, "A4有效期UTC时间")
                + leftPadHex(functionMode, 1, "A4干接点开门功能模式");
        byte crc = LockUtil2.calcCrc1(header, body);
        String crcStr = String.format(Locale.ROOT, "%02X", crc & 0xFF);
        return header + body + crcStr;
    }

    /**
     * 翼数网关 A0 对时小指令。
     * 9B / 18 HEX：A0 + 指令序号(3B) + 当前UTC(4B) + 校验位(1B)。
     *
     * <p>
     * 关键：校验位必须沿用当前项目已经验证通过的 calcCrc1，不能改成逐字节异或。
     * 否则网关可能返回成功，但门锁端会丢弃指令或无 B4 执行回包。
     * </p>
     */
    public static String cmdA0GatewayTimeSync9(String messageId, String utcTime) throws Exception {
        String header = "A0";
        String body = leftPadHex(messageId, 3, "A0指令序号")
                + leftPadHex(utcTime, 4, "A0当前UTC时间");
        byte crc = LockUtil2.calcCrc1(header, body);
        String crcStr = String.format(Locale.ROOT, "%02X", crc & 0xFF);
        return header + body + crcStr;
    }

    /**
     * 翼数网关 A2 设置小指令。
     * 字段合计 12B / 24 HEX：A2 + 指令序号(3B) + 模式(1B) + 内容(6B) + 校验位(1B)。
     * 文档标题写“10B”，但表格字段长度相加为 12B，这里按字段定义生成。
     *
     * <p>
     * 校验位同样使用 calcCrc1，与 A4 已验证小指令保持一致。
     * </p>
     */
    public static String cmdA2GatewaySetting10(String messageId, String mode, String content) throws Exception {
        String header = "A2";
        String body = leftPadHex(messageId, 3, "A2指令序号")
                + leftPadHex(mode, 1, "A2设置模式")
                + leftPadHex(content, 6, "A2设置内容");
        byte crc = LockUtil2.calcCrc1(header, body);
        String crcStr = String.format(Locale.ROOT, "%02X", crc & 0xFF);
        return header + body + crcStr;
    }

    /**
     * 动态生成 A4 开锁指令。默认功能模式 02。
     * 
     * @param functionMode 功能模式，不传或为空时默认 "02"
     */
    public static String buildA4OpenLockCommand(String storeId,
            String deviceMac,
            String messageId,
            String baseId,
            String building,
            String floor,
            int validSeconds,
            String functionMode) throws Exception {
        String mode = StrUtil.blankToDefault(functionMode, "02");
        return cmdA4(storeId, deviceMac, messageId, getFutureUTCTime(validSeconds), building, floor, baseId, mode);
    }

    /**
     * 动态生成 A4 关锁指令。默认功能模式 04；如果厂商后续确认关锁功能码不是 04，只需要改这里或在调用方传入 functionMode。
     */
    public static String buildA4CloseLockCommand(String storeId,
            String deviceMac,
            String messageId,
            String baseId,
            String building,
            String floor,
            int validSeconds) throws Exception {
        return cmdA4(storeId, deviceMac, messageId, getFutureUTCTime(validSeconds), building, floor, baseId, "04");
    }

    public static String secret(String cmd) throws Exception {
        byte[] data = hexStringToBytes(cmd);

        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] md5Result = md5.digest(data);

        String md5HexString = toUpperHex(md5Result);
        // log.info("MD5 Hex: {}", md5HexString);

        // 0F58F6A46431FDAC47756890CF96A9A6
        // 0F58F6A46431FDAC47756890CF96A9A6 //正确的

        List<Integer> hmacs = new ArrayList<>();
        for (int i = 0; i < md5HexString.length(); i++) {
            hmacs.add((int) md5HexString.charAt(i));
        }

        return totp4(hmacs.stream().mapToInt(Integer::intValue).toArray());
    }

    public static String cmdA2(String header, String storeId, String deviceMac, String messageId, String mode,
            String content) throws Exception {
        String timeUTC = getUTCTime();
        String body = messageId + timeUTC;
        body = messageId + timeUTC + mode + content;

        // a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d
        // a400002669463c9100000000000000020b08826d 正确的开锁

        // 09 激活模式时，校验密码需要用 FFFFFFFF 计算（设备出厂状态）
        String pwdStoreId = mode.contains("09") ? "FFFFFFFFFFFF" : storeId;

        String pwd = LockUtil2.secret(header + body + deviceMac + pwdStoreId);
        // log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        // log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA0(String header, String storeId, String deviceMac, String messageId) throws Exception {
        // String header = "A0";
        // String storeId = "000000000002";
        // String deviceMac = "CCE555AAF091";
        // String messageId = "123456";

        String timeUTC = getUTCTime();
        String body = messageId + timeUTC;

        // 指令头（1B)
        // 指令序号（3B）
        // 内容（4B)
        // 校验密码(3B）
        // 校验位1B

        // 生成3字节校验密码
        // String pwd = secret(header+body+deviceMac+storeId);
        // log.info("密码是：{}", pwd);
        //
        // byte crc = calcCrc1(header, body + pwd);
        // log.info("CRC = {}", String.format("%02X", crc));
        // String crcStr = String.format("%02X", crc);

        // String header = "A4";
        // String timeUTC = getUTCTime();
        // String deviceMac = device.getDeviceMac();
        // String messageId = "123456";

        body = messageId + timeUTC + "";

        // a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d
        // a400002669463c9100000000000000020b08826d 正确的开锁

        String pwd = LockUtil2.secret(header + body + deviceMac + storeId);
        // log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        // log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA1(String header, String storeId, String deviceMac, String messageId, String fun)
            throws Exception {
        String timeUTC = getUTCTime();
        String body = messageId + timeUTC + fun;

        // 0x0E强制恢复出厂设置时，需要使用出厂校验密码规则（店标识用0xFFFFFFFFFFFF）
        String actualStoreId = "0E".equalsIgnoreCase(fun) ? ACTIVATION_STORE_ID : storeId;
        String pwd = LockUtil2.secret(header + body + deviceMac + "" + actualStoreId);
        log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA1(String header, String storeId, String deviceMac, String messageId, String fun,
            Integer validSeconds) throws Exception {
        String timeUTC = getFutureUTCTime(validSeconds);
        String body = messageId + timeUTC + fun;

        // 0x0E强制恢复出厂设置时，需要使用出厂校验密码规则（店标识用0xFFFFFFFFFFFF）
        String actualStoreId = "0E".equalsIgnoreCase(fun) ? ACTIVATION_STORE_ID : storeId;
        String pwd = LockUtil2.secret(header + body + deviceMac + "" + actualStoreId);
        log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA2(String header, String storeId, String deviceMac, String messageId, String mode,
            String content, Integer validSeconds) throws Exception {
        String timeUTC = getFutureUTCTime(validSeconds);
        String body = messageId + timeUTC;
        body = messageId + timeUTC + mode + content;

        // a4 000026 69463c91 00 00 00000000 00 02 0b0882 6d
        // a400002669463c9100000000000000020b08826d 正确的开锁

        // 09 激活模式时，校验密码需要用 FFFFFFFF 计算（设备出厂状态）
        String pwdStoreId = mode.contains("09") ? "FFFFFFFFFFFF" : storeId;

        String pwd = LockUtil2.secret(header + body + deviceMac + pwdStoreId);
        // log.info("密码是：{}", pwd);

        byte crc = LockUtil2.calcCrc1(header, body + pwd);
        // log.info("CRC = {}", String.format("%02X", crc));
        String crcStr = String.format("%02X", crc);

        String cmd = header + body + pwd + crcStr;
        log.info("指令：{}", cmd);
        return cmd;
    }

    public static String cmdA3(String cardUuid) throws Exception {
        // A3升级卡指令规则：
        // 1. 内容格式：DFU (3B) + 卡的UUID (4B) = 7字节
        // 2. MD5计算：对7字节计算MD5得到16字节
        // 3. 最终格式：0xA3 + MD5结果的前15字节 = 16字节

        if (StrUtil.isBlank(cardUuid) || cardUuid.length() < 8) {
            throw exception(HOTEL_LOCK_UTIL2_027);
        }

        // 构建7字节数组：DFU + UUID
        byte[] data = new byte[7];
        data[0] = 0x44; // 'D'
        data[1] = 0x46; // 'F'
        data[2] = 0x55; // 'U'

        // UUID是8位十六进制，即4字节
        String uuidHex = cardUuid.length() > 8 ? cardUuid.substring(0, 8) : cardUuid;
        for (int i = 0; i < 4; i++) {
            data[3 + i] = (byte) Integer.parseInt(uuidHex.substring(i * 2, i * 2 + 2), 16);
        }

        // 计算MD5
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] md5Result = md.digest(data);

        // 构建A3指令：0xA3 + MD5结果的前15字节
        byte[] a3Command = new byte[16];
        a3Command[0] = 0x0A; // 指令头 0xA3 的高字节？不对，应该是 0xA3

        // 等等，0xA3是一个字节，不是两个字节
        // 让我重新理解：A3指令是16个字节
        // 第一个字节是0xA3，后面15字节是MD5结果的前15字节

        a3Command[0] = (byte) 0xA3;

        // 复制MD5结果的前15字节
        System.arraycopy(md5Result, 0, a3Command, 1, 15);

        // 转换为十六进制字符串
        StringBuilder sb = new StringBuilder();
        for (byte b : a3Command) {
            sb.append(String.format("%02X", b));
        }

        String cmd = sb.toString();
        log.info("A3升级卡指令：UUID={}, 指令={}", cardUuid, cmd);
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
     * bin_code = ((hmac[offset] & 0x7f) << 24) | (hmac[offset+1] & 0xff) << 16 |
     * (hmac[offset+2] & 0xff) << 8 | (hmac[offset+3] & 0xff)
     * bin_code % (10 ** 6)
     * end
     */
    public static String totp4(int[] hmac) {
        int offset = hmac[0] & 0x3F;

        if (hmac.length > 5) {
            offset = offset % (hmac.length - 5);
        } else {
            throw exception(HOTEL_LOCK_UTIL2_028);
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
            throw exceptionWithCause(HOTEL_LOCK_UTIL2_029, e);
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
     * 计算 BLE CRC 校验位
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

    /**
     * 计算扇区新密码（用于写卡后更新扇区密钥）
     * 算法规则：MD5(店标识 + 卡UUID)，取最后6字节作为新的A、B密钥
     * 
     * @param storeIdHex  店标识（HEX字符串），例如 "1234567890AB"
     * @param cardUuidHex 卡UUID（HEX字符串），例如 "7B6E715A"
     * @return 12位HEX字符串（6字节），例如 "8E5F716D" -> "8E5F716D8E5F" 不对，应该是取MD5最后6字节
     */
    public static String calcSectorKey(String storeIdHex, String cardUuidHex) throws Exception {
        // 将HEX字符串转换为字节数组
        byte[] storeIdBytes = hexToBytes(storeIdHex);
        byte[] cardUuidBytes = hexToBytes(cardUuidHex);

        // 拼接数据
        byte[] allBytes = new byte[storeIdBytes.length + cardUuidBytes.length];
        System.arraycopy(storeIdBytes, 0, allBytes, 0, storeIdBytes.length);
        System.arraycopy(cardUuidBytes, 0, allBytes, storeIdBytes.length, cardUuidBytes.length);

        // MD5计算
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] md5Bytes = md5.digest(allBytes);

        // 取最后6字节
        byte[] last6Bytes = new byte[6];
        System.arraycopy(md5Bytes, md5Bytes.length - 6, last6Bytes, 0, 6);

        // 转换为HEX字符串
        String result = bytesToHex(last6Bytes).toUpperCase(Locale.ROOT);
        log.info("扇区新密码计算: storeId={}, cardUuid={}, md5={}, newKey={}",
                storeIdHex, cardUuidHex, bytesToHex(md5Bytes).toUpperCase(Locale.ROOT), result);
        return result;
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
        // log.info("{}", df.format(date));

        return df.format(date);
    }

    public static String getUTCTime() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        String timeStr = now.format(DATE_TIME_FORMATTER);

        timeStr = subHour(timeStr, 8);
        // timeStr = subMinute(timeStr, 5);

        // String timeStr = "2025-12-18 05:29:25";

        LocalDateTime ldt = LocalDateTime.parse(timeStr, DATE_TIME_FORMATTER);
        long unixSeconds = ldt.toEpochSecond(ZoneOffset.UTC);
        String hex1 = String.format("%08X", unixSeconds);

        // log.info("Unix秒 = {}", unixSeconds);
        // log.info("HEX = {}", hex1);

        // A2 696216 FA0900000000000207157863
        // A0 696216 FA066EB792

        String hex = hex1;
        long unixSeconds1 = Long.parseUnsignedLong(hex, 16);
        Instant instant = Instant.ofEpochSecond(unixSeconds1);

        String utcTime = DateTimeFormatter
                .ofPattern(DATE_TIME_PATTERN)
                .withZone(ZoneOffset.UTC)
                .format(instant);

        // log.info("Unix秒 = {}", unixSeconds);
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
        // LocalDateTime now = LocalDateTime.now();
        // String timeStr = now.format(formatter);

        // LocalDateTime now =
        // LocalDateTime.parse(timeStr, formatter);

        timeStr = subHour(timeStr, 8);
        // timeStr = subMinute(timeStr, 5);

        // String timeStr = "2025-12-18 05:29:25";

        LocalDateTime ldt = LocalDateTime.parse(timeStr, formatter);
        long unixSeconds = ldt.toEpochSecond(ZoneOffset.UTC);
        String hex1 = String.format("%08X", unixSeconds);

        // log.info("Unix秒 = {}", unixSeconds);
        // log.info("HEX = {}", hex1);

        // A2 696216 FA0900000000000207157863
        // A0 696216 FA066EB792

        String hex = hex1;
        long unixSeconds1 = Long.parseUnsignedLong(hex, 16);
        Instant instant = Instant.ofEpochSecond(unixSeconds1);

        String utcTime = DateTimeFormatter
                .ofPattern(DATE_TIME_PATTERN)
                .withZone(ZoneOffset.UTC)
                .format(instant);

        // log.info("Unix秒 = {}", unixSeconds);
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

        // timeStr = subHour(timeStr, 8);
        // timeStr = subMinute(timeStr, 5);

        timeStr = "2025-03-17 16:53:30";
        // timeStr = subMinute(timeStr, 5);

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

        // A2 696216 FA0900000000000207157863
        // A0 696216 FA066EB792

        // 16进制 UTC 时间
        // String hex = hex1;

        // // 1. 转十进制（Unix 秒）
        // long unixSeconds1 = Long.parseUnsignedLong(hex, 16);
        //
        // // 2. 转 UTC 时间
        // Instant instant = Instant.ofEpochSecond(unixSeconds1);
        //
        // // 3. 格式化
        // String utcTime = DateTimeFormatter
        // .ofPattern("yyyy-MM-dd HH:mm:ss")
        // .withZone(ZoneOffset.UTC)
        // .format(instant);
        //
        // log.info("Unix秒 = {}", unixSeconds);
        // log.info("UTC时间 = {}", utcTime);

        return hex1;
    }

    /**
     * yyyy-MM-dd HH:mm:ss → 4字节时间参数 Hex（默认5分钟粒度）
     *
     * @param dateTimeStr 例如：2025-03-17 16:53:30
     * @return 例如：0x00589CEA
     */
    public static String toTimeParamHex(String dateTimeStr) {
        return toTimeParamHex(dateTimeStr, TIME_PARAM_DIVISOR);
    }

    /**
     * yyyy-MM-dd HH:mm:ss → 4字节时间参数 Hex（自定义时间粒度）
     *
     * @param dateTimeStr 例如：2025-03-17 16:53:30
     * @param timeDivisor 时间粒度（秒），例如：300=5分钟，600=10分钟
     * @return 例如：0x00589CEA
     */
    public static String toTimeParamHex(String dateTimeStr, int timeDivisor) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
        LocalDateTime now = LocalDateTime.now();
        String timeStr = now.format(formatter);

        dateTimeStr = timeStr;

        LocalDateTime dateTime = LocalDateTime.parse(dateTimeStr, formatter);

        long unixTime = dateTime.toEpochSecond(ZoneOffset.ofHours(8));
        long timeParam = unixTime / timeDivisor;
        // String hex = String.format("0x%08X", timeParam);
        String hex = String.format("%08X", timeParam);

        log.info("时间：{}, 时间粒度：{}秒", dateTimeStr, timeDivisor);
        log.info("Unix 时间：{}", unixTime);
        log.info("时间参数：{}", timeParam);
        log.info("4 byte Hex：{}", hex);

        return hex;
    }

    public static String getTime() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
        // log.info("当前时间: {}", now.format(formatter));

        long unixTimestamp = Instant.now().getEpochSecond();
        // long unixTimestamp = 1742201610L; //案例的时间

        // log.info("Unix时间戳(秒): {}", unixTimestamp);

        long timeParam = unixTimestamp / TIME_PARAM_DIVISOR;
        // log.info("时间参数: {}", timeParam);

        int intValue = (int) timeParam;
        // log.info("int值: {} (0x{})", intValue,
        // Integer.toHexString(intValue).toUpperCase());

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
                ZoneId.of("Asia/Shanghai"));

        log.info("时间参数 = {}", timeParam);
        log.info("UnixTime = {}", unixTime);
        log.info("时间 = {}", dateTime);
        return "";
    }

    public static String addHour(String date1, Integer minute) throws Exception {

        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        Date updateDate = df.parse(date1);

        Calendar c1 = Calendar.getInstance();
        Calendar c2 = Calendar.getInstance();
        Calendar c3 = Calendar.getInstance();
        c1.setTime(updateDate);// 要判断的日期
        c2.setTime(updateDate);// 初始日期
        c3.setTime(updateDate);// 也给初始日期 把分钟加五
        c3.add(Calendar.HOUR, minute);
        c2.add(Calendar.HOUR, +minute);// 减去五分钟

        Date date = c2.getTime();
        // System.out.println(df.format(date));

        return df.format(date);
    }
}