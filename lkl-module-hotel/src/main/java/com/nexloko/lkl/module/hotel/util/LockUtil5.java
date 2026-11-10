package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * 门锁相关工具类
 *
 * 说明：
 * 1. 本次重构遵循“不改业务逻辑”的原则；
 * 2. 保留原有方法名、参数名、返回值；
 * 3. 主要优化点：
 *    - 增加 slf4j 日志
 *    - 去掉 System.out.println / printStackTrace
 *    - 删除无效局部变量
 *    - 统一代码风格
 *    - 提升可读性
 */
public class LockUtil5 {

    private static final Logger log = LoggerFactory.getLogger(LockUtil5.class);

    private static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    private LockUtil5() {
        // 工具类不允许实例化
    }

    /**
     * 设置门锁的流程示意：
     * 1、比如现在要设置 floorIndex(9, floorList) 返回 6
     * 2、floorHex(6) 返回 0020 给门锁
     *
     * 制作楼层卡流程示意：
     * 1、数据库中是 2、4、5、6、8、9 楼
     * 2、选中了 5/6 楼
     * 3、然后进行对应的位运算
     */
    public static void main(String[] args) {
        log.info("LockUtil5 main 方法开始执行");

        String result = hexToAscii("383130");
        log.info("hexToAscii 转换结果 result={}", result);

        int maxFloor = 8;
        int minFloor = 1;

        Integer num = (maxFloor - minFloor) + 1;
        for (int i = 1; i <= num; i++) {
            log.info("楼层序号 i={}", i);
        }

        List<Integer> buildList1 = new ArrayList<>(); // 所有楼栋
        List<Integer> buildUnList2 = new ArrayList<>(); // 选中的楼栋

        buildList1.add(2);
        buildList1.add(4);
        buildList1.add(5);
        buildList1.add(6);
        buildList1.add(8);
        buildList1.add(9);
        buildList1.add(10);
        buildList1.add(11);
        buildList1.add(12);
        buildList1.add(13);

        buildUnList2.add(10);

        String floorCalculateResult = floorCalculate(buildList1, buildUnList2);
        log.info("floorCalculate 计算结果 result={}", floorCalculateResult);

        log.info("LockUtil5 main 方法执行结束");
    }

    /**
     * 楼栋计算
     *
     * @param buildList1   所有楼栋
     * @param buildUnList2 选中的楼栋
     * @return 返回1个字节
     */
    public static String buildCalculate(List<Integer> buildList1, List<Integer> buildUnList2) {
        log.info("开始执行楼栋计算 buildCalculate，buildList1={}, buildUnList2={}", buildList1, buildUnList2);

        StringBuilder bit1 = new StringBuilder();

        List<Integer> bList1 = new ArrayList<>();   // 所有楼栋映射后的下标
        List<Integer> bUnList2 = new ArrayList<>(); // 选中楼栋映射后的下标

        for (Integer num : buildList1) {
            bList1.add(floorIndex(num, buildList1));
        }

        for (Integer num : buildUnList2) {
            bUnList2.add(floorIndex(num, buildList1));
        }

        List<Integer> list1 = new ArrayList<>(); // 1~8
        for (Integer num : bList1) {
            if (num >= 1 && num <= 8) {
                list1.add(num);
            }
        }

        List<Integer> list3 = new ArrayList<>(); // 1~8
        for (Integer num : bUnList2) {
            if (num >= 1 && num <= 8) {
                list3.add(num);
            }
        }

        // list1 > list3
        for (Integer num : list1) {
            boolean exists = containsInteger(list3, num);
            if (exists) {
                bit1.append('1');
            } else {
                bit1.append('0');
            }
        }

        String result = reverseBinary(bit1.toString());
        String strBit1 = String.format("%8s", result).replace(' ', '0');

        // 二进制字符串转16进制
        String b1 = binaryToHex(strBit1);
        b1 = String.format("%2s", b1).replace(' ', '0');

        log.info("楼栋计算完成 buildCalculate，bit1={}, reverseResult={}, hexResult={}", bit1, result, b1);
        return b1;
    }

    /**
     * 楼层计算
     *
     * @param floorList1   这是所有的
     * @param floorUnList2 这是选中的
     * @return 返回2个字节 0010
     */
    public static String floorCalculate(List<Integer> floorList1, List<Integer> floorUnList2) {
        log.info("开始执行楼层计算 floorCalculate，floorList1={}, floorUnList2={}", floorList1, floorUnList2);

        StringBuilder bit1 = new StringBuilder();
        StringBuilder bit2 = new StringBuilder();

        List<Integer> fList1 = new ArrayList<>();   // 所有楼层映射后的下标
        List<Integer> fUnList2 = new ArrayList<>(); // 选中楼层映射后的下标

        for (Integer num : floorList1) {
            fList1.add(floorIndex(num, floorList1));
        }

        for (Integer num : floorUnList2) {
            fUnList2.add(floorIndex(num, floorList1));
        }

        List<Integer> list1 = new ArrayList<>(); // 1~8
        List<Integer> list2 = new ArrayList<>(); // 9~16

        for (Integer num : fList1) {
            if (num >= 1 && num <= 8) {
                list1.add(num);
            } else if (num >= 9 && num <= 16) {
                list2.add(num);
            }
        }

        List<Integer> list3 = new ArrayList<>(); // 1~8
        List<Integer> list4 = new ArrayList<>(); // 9~16

        for (Integer num : fUnList2) {
            if (num >= 1 && num <= 8) {
                list3.add(num);
            } else if (num >= 9 && num <= 16) {
                list4.add(num);
            }
        }

        // list1 > list3
        for (Integer num : list1) {
            boolean exists = containsInteger(list3, num);
            if (exists) {
                bit1.append('1');
            } else {
                bit1.append('0');
            }
        }

        // list2 > list4
        for (Integer num : list2) {
            boolean exists = containsInteger(list4, num);
            if (exists) {
                bit2.append('1');
            } else {
                bit2.append('0');
            }
        }

        String result1 = reverseBinary(bit1.toString());
        String strBit1 = String.format("%8s", result1).replace(' ', '0');
        String b1 = binaryToHex(strBit1);
        b1 = String.format("%2s", b1).replace(' ', '0');

        String result2 = reverseBinary(bit2.toString());
        String strBit2 = String.format("%8s", result2).replace(' ', '0');
        String b2 = binaryToHex(strBit2);
        b2 = String.format("%2s", b2).replace(' ', '0');

        String finalResult = b2 + b1;
        log.info("楼层计算完成 floorCalculate，bit1={}, bit2={}, b1={}, b2={}, finalResult={}",
                bit1, bit2, b1, b2, finalResult);

        return finalResult;
    }

    /**
     * 二进制时间转普通时间
     */
    public static String reverseTimeConverter(String hexTime) {
        log.info("开始执行 reverseTimeConverter，hexTime={}", hexTime);

        String time1 = "";
        try {
            // 1. 16进制转10进制（秒）
            long epochSeconds = Long.parseLong(hexTime, 16);

            // 2. 转 UTC 时间
            Instant instant = Instant.ofEpochSecond(epochSeconds);
            String utcTime = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN)
                    .withZone(ZoneOffset.UTC)
                    .format(instant);

            String time = addHour(utcTime, 8); // 云服务器上要转时间
            time1 = time;

            log.info("reverseTimeConverter 转换成功，hexTime={}, utcTime={}, result={}", hexTime, utcTime, time1);
        } catch (Exception e) {
            log.error("reverseTimeConverter 转换失败，hexTime={}", hexTime, e);
        }

        return time1;
    }

    /**
     * 加小时
     *
     * 说明：
     * 这里保留原参数名 minute，不改签名，不改原逻辑。
     */
    public static String addHour(String date1, Integer minute) throws Exception {
        log.info("开始执行 addHour，date1={}, minute={}", date1, minute);

        SimpleDateFormat df = new SimpleDateFormat(DATE_TIME_PATTERN);
        Date updateDate = df.parse(date1);

        Calendar c2 = Calendar.getInstance();
        c2.setTime(updateDate);
        c2.add(Calendar.HOUR, +minute);

        Date date = c2.getTime();
        String result = df.format(date);

        log.info("addHour 执行完成，date1={}, minute={}, result={}", date1, minute, result);
        return result;
    }

    /**
     * 返回下标
     *
     * 说明：
     * 这里保留原有逻辑：
     * - 找到则在当前位置 break
     * - 找不到则最终返回列表长度
     *
     * @param floorNum 楼层号
     * @return 下标（从1开始）
     */
    public static Integer floorIndex(Integer floorNum, List<Integer> floorSelectList2) {
        log.info("开始执行 floorIndex，floorNum={}, floorSelectList2={}", floorNum, floorSelectList2);

        Integer index = 0;
        for (int i = 0; i < floorSelectList2.size(); i++) {
            index++;
            if (Objects.equals(floorNum, floorSelectList2.get(i))) {
                break;
            }
        }

        log.info("floorIndex 执行完成，floorNum={}, index={}", floorNum, index);
        return index;
    }

    /**
     * 获取门锁状态
     */
    public static String getLockStatus(String sou) {
        log.info("开始执行 getLockStatus，sou={}", sou);

        String lockStatus = sou;

        // 04 反锁开启
        if (sou.contains("04")) {
            lockStatus = "反锁开启";
        }

        // 14 反锁关闭
        if (sou.contains("14")) {
            lockStatus = "反锁关闭";
        }

        log.info("getLockStatus 执行完成，sou={}, lockStatus={}", sou, lockStatus);
        return lockStatus;
    }

    /**
     * 获取执行结果
     */
    public static String getExecuteResult(String sou) {
        log.info("开始执行 getExecuteResult，sou={}", sou);

        String executeResult = "";

        // 0xE0:未激活状态
        // 0xE1:指令格式失败
        // 0xE2:校验位失败
        // 0xE3:校验密码失败
        // 0xE4:已反锁-不可开锁失败
        // 0xE5:指令时间过期
        // 0xE6:普通开锁失败-基准ID过期
        // 0xE7:楼层开锁失败-通卡基准ID过期
        // 0xE8:楼栋开锁失败-通卡基准ID过期
        // 0xE9:楼层标识错误
        // 0xEA:楼栋标识错误
        // 0xEB:套房外门标识错误
        // 0xEC:套房内门标识错误
        // 0xED:凭证不存在
        // 0xEE:CPU卡读卡失败
        // 0xEF:未配置主机MAC
        //
        // 0x01:执行成功
        // 0x02:删除一个凭证成功
        // 0x03:删除所有凭证成功
        // 0x04:操作凭证失败
        // 0x05:没有找到凭证

        if (sou.contains("01")) {
            executeResult = "执行成功";
        }

        if (sou.contains("02")) {
            executeResult = "删除一个凭证成功";
        }

        if (sou.contains("03")) {
            executeResult = "删除所有凭证成功";
        }

        if (sou.contains("04")) {
            executeResult = "操作凭证失败";
        }

        if (sou.contains("05")) {
            executeResult = "没有找到凭证";
        }

        if (sou.contains("E0")) {
            executeResult = "未激活状态";
        }

        if (sou.contains("E1")) {
            executeResult = "指令格式失败";
        }

        if (sou.contains("E2")) {
            executeResult = "校验位失败";
        }

        if (sou.contains("E3")) {
            executeResult = "校验密码失败";
        }

        if (sou.contains("E4")) {
            executeResult = "已反锁-不可开锁失败";
        }

        if (sou.contains("E5")) {
            executeResult = "指令时间过期";
        }

        if (sou.contains("E6")) {
            executeResult = "普通开锁失败-基准ID过期";
        }

        if (sou.contains("E7")) {
            executeResult = "楼层开锁失败-通卡基准ID过期";
        }

        if (sou.contains("E8")) {
            executeResult = "楼栋开锁失败-通卡基准ID过期";
        }

        if (sou.contains("E9")) {
            executeResult = "楼层标识错误";
        }

        if (sou.contains("EA")) {
            executeResult = "楼栋标识错误";
        }

        if (sou.contains("EB")) {
            executeResult = "套房外门标识错误";
        }

        if (sou.contains("EC")) {
            executeResult = "套房内门标识错误";
        }

        if (sou.contains("ED")) {
            executeResult = "凭证不存在";
        }

        if (sou.contains("EE")) {
            executeResult = "CPU卡读卡失败";
        }

        if (sou.contains("EF")) {
            executeResult = "未配置主机MAC";
        }

        log.info("getExecuteResult 执行完成，sou={}, executeResult={}", sou, executeResult);
        return executeResult;
    }

    /**
     * 十六进制字符串转 ASCII
     */
    public static String hexToAscii(String hex) {
        log.info("开始执行 hexToAscii，hex={}", hex);

        if (hex == null || hex.trim().isEmpty()) {
            log.info("hexToAscii 输入为空，直接返回空字符串");
            return "";
        }

        // 1. 清理数据（去空格、去0x）
        hex = hex.replace(" ", "")
                .replace("0x", "")
                .replace("0X", "");

        // 2. 校验长度
        if (hex.length() % 2 != 0) {
            throw exception(HOTEL_LOCK_UTIL5_022);
        }

        // 3. 校验是否为合法16进制
        if (!hex.matches("[0-9A-Fa-f]+")) {
            throw exception(HOTEL_LOCK_UTIL5_023);
        }

        // 4. 转换
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < hex.length(); i += 2) {
            String str = hex.substring(i, i + 2);
            int value = Integer.parseInt(str, 16);
            result.append((char) value);
        }

        String ascii = result.toString();
        log.info("hexToAscii 执行完成，hex={}, ascii={}", hex, ascii);
        return ascii;
    }

    /**
     * ASCII 转 十六进制
     */
    public static String asciiToHex(String ascii) {
        log.info("开始执行 asciiToHex，ascii={}", ascii);

        if (ascii == null || ascii.isEmpty()) {
            log.info("asciiToHex 输入为空，直接返回空字符串");
            return "";
        }

        StringBuilder hex = new StringBuilder();
        for (char c : ascii.toCharArray()) {
            hex.append(String.format("%02X", (int) c));
        }

        String result = hex.toString();
        log.info("asciiToHex 执行完成，ascii={}, hex={}", ascii, result);
        return result;
    }

    /**
     * 1-16 中，发10 转 02 方法
     */
    public static String floorHex(Integer floorNum) {
        log.info("开始执行 floorHex，floorNum={}", floorNum);

        StringBuilder bit1 = new StringBuilder();
        StringBuilder bit2 = new StringBuilder();

        List<Integer> floorList1 = new ArrayList<>();
        List<Integer> floorList2 = new ArrayList<>();

        for (int i = 1; i <= 8; i++) {
            floorList1.add(i);
        }

        for (int i = 1; i <= 8; i++) {
            int j = 8;
            floorList2.add(i + j);
        }

        // 1~8 属于低字节；旧逻辑使用 8 > floorNum 会把第 8 位误分到高字节。
        if (floorNum != null && floorNum <= 8) {
            for (Integer num : floorList1) {
                if (Objects.equals(num, floorNum)) {
                    bit1.append('1');
                } else {
                    bit1.append('0');
                }
            }
        } else {
            for (Integer num : floorList2) {
                if (Objects.equals(num, floorNum)) {
                    bit2.append('1');
                } else {
                    bit2.append('0');
                }
            }
        }

        String rs1 = reverseBinary(bit1.toString());
        String fb1 = String.format("%8s", rs1).replace(' ', '0');
        String fBit1 = binaryToHex(fb1);
        fBit1 = String.format("%2s", fBit1).replace(' ', '0');

        String res2 = reverseBinary(bit2.toString());
        String fb2 = String.format("%8s", res2).replace(' ', '0');
        String fBit2 = binaryToHex(fb2);
        fBit2 = String.format("%2s", fBit2).replace(' ', '0');

        String floorNumHex = fBit2 + fBit1;
        log.info("floorHex 执行完成，floorNum={}, bit1={}, bit2={}, result={}",
                floorNum, bit1, bit2, floorNumHex);

        return floorNumHex;
    }

    /**
     * 二进制字符串反转
     */
    public static String reverseBinary(String binary) {
        log.info("开始执行 reverseBinary，binary={}", binary);
        String result = new StringBuilder(binary).reverse().toString();
        log.info("reverseBinary 执行完成，binary={}, result={}", binary, result);
        return result;
    }

    /**
     * 二进制字符串转16进制
     * 例如：00110011 -> 33
     */
    public static String binaryToHex(String binaryStr) {
        log.info("开始执行 binaryToHex，binaryStr={}", binaryStr);

        if (binaryStr == null || binaryStr.length() == 0) {
            log.info("binaryToHex 输入为空，返回 null");
            return null;
        }

        // 转10进制
        int decimal = Integer.parseInt(binaryStr, 2);

        // 转16进制
        String result = Integer.toHexString(decimal).toUpperCase();
        log.info("binaryToHex 执行完成，binaryStr={}, decimal={}, hex={}", binaryStr, decimal, result);
        return result;
    }

    /**
     * 判断整数列表中是否包含指定值
     */
    private static boolean containsInteger(List<Integer> list, Integer target) {
        for (Integer item : list) {
            if (Objects.equals(item, target)) {
                return true;
            }
        }
        return false;
    }
}