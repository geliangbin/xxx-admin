package com.nexloko.lkl.module.hotel.util;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.nexloko.lkl.module.hotel.util.LockUtil2.addHour;
import static com.nexloko.lkl.module.hotel.util.LockUtil2.getUTCTime;

public class LockUtil4 {


    //01 表示1栋
    //02 表示2栋
    //03 00000011 表示1、2栋
    //04 00000100 表示3栋
    //05 00000101 表示1、3栋
    //06 00000110 表示2、3 栋
    //07 00000111 表示 1、2、3 栋
    //08 00001000 表示4栋
    //09 00001001 表示1、4栋
    //10 00010000 表示5栋

    //1F 00011111 1、2、3、4、5栋
    //17 00010111 1、2、3、5栋
    //13 00010011 1、2、5 栋
    //0C 00001100 3、4 栋
    //13 00010011 1、2、5 栋

    //随机生成店标识
    public static String get12TimeStamp() {
        long seconds = System.currentTimeMillis() / 1000;
        int random = (int) (Math.random() * 100);

        return seconds + String.format("%02d", random);
    }

    /**
     * 16进制转10进制（long）
     */
    public static long hexToLong(String hex) {
        if (hex == null || hex.isEmpty()) {
            throw exception(HOTEL_LOCK_UTIL4_001);
        }
        return Long.parseLong(hex, 16);
    }


    /**
     * 1-16 中，发10 转 02  方法
     *
     * @return
     */
    public static String floorHex(Integer floorNum) {
        //Integer floorNum = 9;
        String bit1 = "";
        String bit2 = "";

        List<Integer> floorList1 = new ArrayList<>();
        List<Integer> floorList2 = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            floorList1.add(i);
        }
        for (int i = 1; i <= 8; i++) {
            int j = 8;
            floorList2.add(i + j);
        }


        if (8 >= floorNum) {

            for (Integer num : floorList1) {

                if (num == floorNum) {
                    bit1 += "1";
                } else {
                    bit1 += "0";
                }
            }


        } else {

            for (Integer num : floorList2) {

                if (num == floorNum) {
                    bit2 += "1";
                } else {
                    bit2 += "0";
                }
            }

        }

        String rs1 = reverseBinary(bit1);
        String fb1 = String.format("%8s", rs1).replace(' ', '0');
        String fBit1 = binaryToHex(fb1);
        fBit1 = String.format("%2s", fBit1).replace(' ', '0');


        String res2 = reverseBinary(bit2);
        String fb2 = String.format("%8s", res2).replace(' ', '0');
        String fBit2 = binaryToHex(fb2);
        fBit2 = String.format("%2s", fBit2).replace(' ', '0');

        String floor_num = fBit2 + fBit1;

        return floor_num;
    }


    public static void main(String[] args) throws Exception {

        Integer floorNum = 8;
        String bit1 = "";
        String bit2 = "";

        List<Integer> floorList1 = new ArrayList<>();
        List<Integer> floorList2 = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            floorList1.add(i);
        }
        for (int i = 1; i <= 8; i++) {
            int j = 8;
            floorList2.add(i + j);
        }


        if (8 >= floorNum) {

            for (Integer num : floorList1) {

                if (num == floorNum) {
                    bit1 += "1";
                } else {
                    bit1 += "0";
                }
            }


        } else {

            for (Integer num : floorList2) {

                if (num == floorNum) {
                    bit2 += "1";
                } else {
                    bit2 += "0";
                }
            }

        }

        String rs1 = reverseBinary(bit1);
        String fb1 = String.format("%8s", rs1).replace(' ', '0');
        String fBit1 = binaryToHex(fb1);
        fBit1 = String.format("%2s", fBit1).replace(' ', '0');


        String res2 = reverseBinary(bit2);
        String fb2 = String.format("%8s", res2).replace(' ', '0');
        String fBit2 = binaryToHex(fb2);
        fBit2 = String.format("%2s", fBit2).replace(' ', '0');

        String floor_num = fBit2 + fBit1;


        String b1 = binaryToHex("00000001");//1
        String b2 = binaryToHex("00000010");//2
        String b3 = binaryToHex("00000100");//3
        String b4 = binaryToHex("00001000");//4
        String b5 = binaryToHex("00010000");//5
        String b6 = binaryToHex("00100000");//6
        String b7 = binaryToHex("01000000");//7
        String b8 = binaryToHex("10000000");//8


        String b9 = binaryToHex("00000001");//9
        String b10 = binaryToHex("00000010");//10

        String b15 = binaryToHex("01000000");//10
        String b16 = binaryToHex("00110000");//10



        //接收数据：B1 69B9069B 00048F 04 01 01 000002 FF FFFFFFFF 01


        String cmd = "B169B9069B00048F040101000002FFFFFFFFFF01";
        String utcTime = cmd.substring(2, 10);
        String message = cmd.substring(10, 16);
        String actionMode = cmd.substring(16, 18);
        String build = cmd.substring(18, 20);
        String floor = cmd.substring(20, 22);
        String storeId = cmd.substring(22, 28);
        String mode = cmd.substring(28, 30);
        String content = cmd.substring(30, 38);
        String result = cmd.substring(38, 40);


        //000120021208260522000009C5010169B7D54BE2213FF35ECF
        //System.out.println(hexToLong("69B7D54B"));

        String timeUTC = getUTCTime();

        //System.out.println(LockUtil4.reverseTimeConverter(timeUTC));

        //0001 20 02 12 08 26 05 22 0000 09C5 01 01 69B7D54B E2213FF35ECF

        String data = "000120021208260522000009C5010169B7D54BE2213FF35ECF";
        // 激活状态
        String activation = data.substring(0, 4);
        //协议版本
        String protocol = data.substring(4, 6);
        //硬件版本
        String hardware = data.substring(6, 8);
        //固件版本
        String firmware = data.substring(8, 10);

        //锁体状态
        String lickStatus = data.substring(10, 12);
        //电量
        String power = data.substring(12, 14);
        int decimal = Integer.parseInt(power, 16);

        //读卡扇区
        String readCardRegion = data.substring(14, 16);
        //校验位
        String crc = data.substring(16, 18);
        //存储历史当前序列号
        String messageId = data.substring(18, 22);
        //存储历史当前块序号
        String recordMessageId = data.substring(22, 26);
        //楼栋
        String building = data.substring(26, 28);

        String mac = data.substring(38, data.length());



        String strBit1 = binaryToHex("00010000");


        testFloorBit("15");
        testFloorBit("17");
        testFloorBit("13");
        testFloorBit("0C");


        String input = testFloorBit("10");


//        String input = "10";

        // 转 bit 位数组
        int[] bits = binaryStringToBitArray(input);


        // 转目标编号
        int number = binaryStringToNumber(input);


        // 测试 bitmask -> 楼栋
        int bitmask = 0x10; // 选中了1、2栋
        List<Integer> list = bitmaskToBuildings(bitmask);

        // 测试楼栋 -> bitmask
        List<Integer> newBuildings = Arrays.asList(1, 3, 4); // JDK 1.8 写法
        int newBitmask = buildingsToBitmask(newBuildings);


        String binary = String.format("%8s",
                        Integer.toBinaryString(3))
                .replace(' ', '0');


        // 二进制转int
        int value = Integer.parseInt(binary, 2);

        // int转16进制
        String hex = Integer.toHexString(value).toUpperCase();


        //00110011


        //B1694A6F3900038EFFFF00000002150012345601

        if (data.substring(0, 2).contains("B1")) {


            //指令头（1B）	发生时间（4B）	当前存储日志的序号（3B）	物理动作模式（1B）	楼栋标识（1B）
            // "楼层标识 （1B)"	店标识后3B（3B）	操作模式（1B）	内容（4B）	执行结果（1B)

            //B1 694A6F39 00038E FF FF 00 000002 15 00123456 01


        }

    }

    public static String reverseBinary(String binary) {
        return new StringBuilder(binary).reverse().toString();
    }

    /**
     * 二进制字符串转16进制
     * 例如：00110011 -> 33
     */
    public static String binaryToHex(String binaryStr) {

        if (binaryStr == null || binaryStr.length() == 0) {
            return null;
        }

        // 转10进制
        int decimal = Integer.parseInt(binaryStr, 2);

        // 转16进制
        return Integer.toHexString(decimal).toUpperCase();
    }

    /**
     * 将 bitmask 转成楼栋列表
     *
     * @param bitmask 整数表示选择的楼栋
     * @return List<Integer> 选中的楼栋号
     */
    public static List<Integer> bitmaskToBuildings(int bitmask) {
        List<Integer> buildings = new ArrayList<>();
        int building = 1;
        while (bitmask != 0) {
            if ((bitmask & 1) == 1) {
                buildings.add(building);
            }
            bitmask >>= 1; // 右移一位，检查下一栋
            building++;
        }
        return buildings;
    }

    /**
     * 将楼栋列表转换成 bitmask
     *
     * @param buildings List<Integer> 楼栋号列表
     * @return int bitmask
     */
    public static int buildingsToBitmask(List<Integer> buildings) {
        int bitmask = 0;
        for (int building : buildings) {
            if (building > 0) {
                bitmask |= (1 << (building - 1));
            }
        }
        return bitmask;
    }


    /**
     * hex字符串转byte数组<br/>
     * 2个hex转为一个byte
     *
     * @param src
     * @return
     */
    public static byte[] hex2Bytes(String src) {

        byte[] res = new byte[src.length() / 2];
        char[] chs = src.toCharArray();
        for (int i = 0, c = 0; i < chs.length; i += 2, c++) {
            res[c] = (byte) (Integer.parseInt(new String(chs, i, 2), 16));
        }

        return res;
    }

    public static String testFloorBit(String input) {
        //String input = "04";
        // 步骤1：将输入的字符串转换为hex
        byte[] number = hex2Bytes(input);
        // 步骤2：转换为二进制字符串，并去除前缀"0b"
        String binaryStr = Integer.toBinaryString(number[0]);
        // 步骤3：补0到8位（左侧补0）
        String eightBitBinary = String.format("%08d", Long.parseLong(binaryStr));

        // 步骤4：输出结果


        return eightBitBinary;
    }


    /**
     * 二进制字符串转 bit 位数组
     *
     * @param binaryStr 8位二进制字符串，例如 "00000100"
     * @return int数组，每个元素是0或1
     */
    public static int[] binaryStringToBitArray(String binaryStr) {
        if (binaryStr == null || binaryStr.length() != 8) {
            throw exception(HOTEL_LOCK_UTIL4_002);
        }

        int[] bits = new int[8];
        for (int i = 0; i < 8; i++) {
            char c = binaryStr.charAt(i);
            if (c == '0') bits[i] = 0;
            else if (c == '1') bits[i] = 1;
            else throw exception(HOTEL_LOCK_UTIL4_003);
        }
        return bits;
    }

    /**
     * 二进制字符串按编号规则转成目标编号（value - 1）
     *
     * @param binaryStr 8位二进制字符串，例如 "00000100"
     * @return 编号 int
     */
    public static int binaryStringToNumber(String binaryStr) {
        int value = Integer.parseInt(binaryStr, 2); // 转十进制
        return value - 1; // 按规则 -1
    }


    public static String getSource(String sou) {
        String code = normalizeHexByte(sou);
        if (code == null) {
            return "未知来源";
        }

        Map<String, String> sourceMap = new LinkedHashMap<>();
        sourceMap.put("C0", "手机蓝牙");
        sourceMap.put("C1", "制作房卡");
        sourceMap.put("C2", "楼层卡");
        sourceMap.put("C3", "楼栋卡");
        sourceMap.put("C4", "通卡");
        sourceMap.put("C5", "M1卡ID凭证设置");
        sourceMap.put("C6", "身份证ID设置");
        sourceMap.put("C7", "专属密码凭证设置");
        sourceMap.put("C8", "二维码凭证");
        sourceMap.put("C9", "RCU远程");
        sourceMap.put("CA", "套房卡");
        sourceMap.put("CB", "离线制卡标识");
        sourceMap.put("CC", "多卡开门");
        sourceMap.put("CD", "临时制卡");

        return sourceMap.getOrDefault(code, "未知来源(" + code + ")");
    }


    public static String getActionResult(String str) {

        String mo = "";

        //Ox01:执行成功
        //OxE0:未激活状态
        //OxE1:指令格式失败
        //OxE2:校验位失败
        //OxE3:校验密码失败
        //OxE4:已反锁-不可开锁失败
        //OxE5:指令时间过期
        //OxE6:普通开锁失败-基准ID过期
        //OxE7:楼层开锁失败-通卡基准ID过期
        //OxE8:楼栋开锁失败-通卡基准ID过期
        //OxE9:楼层标识错误
        //OxEA:楼栋标识错误
        //OxEB:套房外门标识错误
        //OxEC:套房内门标识错误
        //OxED:凭证不存在
        //OxEE:CPU卡读卡失败
        //OxEF:未配置主机MAC
        //OxF0:扇区密码错误
        //OxF1:房号不匹配--离线制
        //OxF2:房号对应MAC不匹配
        //OxF3:离线基准ID过期

        if (str.contains("01")) {
            mo = "执行成功";
        }
        if (str.contains("E0")) {
            mo = "未激活状态";
        }
        if (str.contains("E1")) {
            mo = "指令格式失败";
        }
        if (str.contains("E2")) {
            mo = "校验位失败";
        }
        if (str.contains("E3")) {
            mo = "校验密码失败";
        }
        if (str.contains("E4")) {
            mo = "已反锁-不可开锁失败";
        }
        if (str.contains("E5")) {
            mo = "指令时间过期";
        }
        if (str.contains("E6")) {
            mo = "普通开锁失败-基准ID过期";
        }
        if (str.contains("E7")) {
            mo = "楼层开锁失败-通卡基准ID过期";
        }
        if (str.contains("E8")) {
            mo = "楼栋开锁失败-通卡基准ID过期";
        }
        if (str.contains("E9")) {
            mo = "楼层标识错误";
        }
        if (str.contains("EA")) {
            mo = "楼栋标识错误";
        }
        if (str.contains("EB")) {
            mo = "套房外门标识错误";
        }
        if (str.contains("EC")) {
            mo = "套房内门标识错误";
        }
        if (str.contains("ED")) {
            mo = "凭证不存在";
        }
        if (str.contains("EE")) {
            mo = "CPU卡读卡失败";
        }
        if (str.contains("EF")) {
            mo = "未配置主机MAC";
        }
        if (str.contains("F0")) {
            mo = "扇区密码错误";
        }
        if (str.contains("F1")) {
            mo = "房号不匹配--离线制";
        }
        if (str.contains("F2")) {
            mo = "房号对应MAC不匹配";
        }
        if (str.contains("F3")) {
            mo = "离线基准ID过期";
        }

        return mo;
    }


    public static String getOperationMode(String str) {
        String mo = "";

        //Ox10:客户卡刷卡
        //Ox11:其他卡刷卡
        //Ox12:楼层卡刷卡
        //Ox13:楼栋卡刷卡
        //Ox14:身份证刷卡
        //Ox15:蓝牙开锁
        //Ox16:密码按键开锁
        //Ox17:扫码开锁
        //Ox18:干接点开锁
        //Ox19:测试A卡
        //Ox1A:测试B卡开锁
        //Ox1B:离线制卡开锁
        //OxFF:代表执行的是物理动作，后面内容4B将会填充OXFFFFFFFF

        if (str.contains("10")) {
            mo = "客户卡刷卡";
        }
        if (str.contains("11")) {
            mo = "其他卡刷卡";
        }
        if (str.contains("12")) {
            mo = "楼层卡刷卡";
        }
        if (str.contains("13")) {
            mo = "楼栋卡刷卡";
        }
        if (str.contains("14")) {
            mo = "身份证刷卡";
        }
        if (str.contains("15")) {
            mo = "蓝牙开锁";
        }
        if (str.contains("16")) {
            mo = "密码按键开锁";
        }
        if (str.contains("17")) {
            mo = "扫码开锁";
        }
        if (str.contains("18")) {
            mo = "干接点开锁";
        }
        if (str.contains("19")) {
            mo = "测试A卡";
        }
        if (str.contains("1A")) {
            mo = "测试B卡开锁";
        }
        if (str.contains("1B")) {
            mo = "离线制卡开锁";
        }
        if (str.contains("FF")) {
            mo = "代表执行的是物理动作";
        }

        return mo;
    }


    public static String getActionMode(String str) {
        String mo = "";

        //Ox01:外开门
        //0x02:内开门
        //0x03:钥匙开门
        //0x04:关门成功
        //Ox05:反锁开启
        //Ox06:反锁关闭
        //Ox07:斜舌出
        //Ox08:斜舌进去
        //0x09:低于40%电量报警
        //Ox0A:低于20%电量报警
        //Ox0B:假锁预警
        //Ox0C:离合延时关闭电机
        //Ox0D:离合自动关闭电机
        //Ox0E:离合电机开启
        //OxFF:代表非物理动作

        if (str.contains("09")) {
            mo = "低于40%电量报警";
        }
        if (str.contains("0A")) {
            mo = "低于20%电量报警";
        }
        if (str.contains("0B")) {
            mo = "假锁预警";
        }
        if (str.contains("0C")) {
            mo = "离合延时关闭电机";
        }
        if (str.contains("0D")) {
            mo = "离合自动关闭电机";
        }
        if (str.contains("0E")) {
            mo = "离合电机开启";
        }
        if (str.contains("FF")) {
            mo = "代表非物理动作";
        }

        if (str.contains("01")) {
            mo = "外开门";
        }
        if (str.contains("02")) {
            mo = "内开门";
        }
        if (str.contains("03")) {
            mo = "钥匙开门";
        }
        if (str.contains("04")) {
            mo = "关门成功";
        }
        if (str.contains("05")) {
            mo = "反锁开启";
        }
        if (str.contains("06")) {
            mo = "反锁关闭";
        }
        if (str.contains("07")) {
            mo = "斜舌出";
        }
        if (str.contains("08")) {
            mo = "斜舌进去";
        }


        return mo;
    }


    public static String getExecuteResult(String sou) {
        String code = normalizeHexByte(sou);
        if (code == null) {
            return "未知执行结果";
        }

        Map<String, String> resultMap = new LinkedHashMap<>();
        resultMap.put("01", "执行成功");
        resultMap.put("02", "删除一个凭证成功");
        resultMap.put("03", "删除所有凭证成功");
        resultMap.put("04", "操作凭证失败");
        resultMap.put("05", "没有找到凭证");
        resultMap.put("06", "指令操作码没有找到");

        resultMap.put("E0", "未激活状态");
        resultMap.put("E1", "指令格式失败");
        resultMap.put("E2", "校验位失败");
        resultMap.put("E3", "校验密码失败");
        resultMap.put("E4", "已反锁-不可开锁失败");
        resultMap.put("E5", "指令时间过期");
        resultMap.put("E6", "普通开锁失败-基准ID过期");
        resultMap.put("E7", "楼层开锁失败-通卡基准ID过期");
        resultMap.put("E8", "楼栋开锁失败-通卡基准ID过期");
        resultMap.put("E9", "楼层标识错误");
        resultMap.put("EA", "楼栋标识错误");
        resultMap.put("EB", "套房外门标识错误");
        resultMap.put("EC", "套房内门标识错误");
        resultMap.put("ED", "凭证不存在");
        resultMap.put("EE", "CPU卡读卡失败");
        resultMap.put("EF", "未配置主机MAC");
        resultMap.put("F0", "扇区密码错误");
        resultMap.put("F1", "房号不匹配-离线制卡");
        resultMap.put("F2", "房号对应MAC不匹配");
        resultMap.put("F3", "离线基准ID过期");
        resultMap.put("F4", "未到入住时间");
        resultMap.put("F5", "多门卡开锁失败-基准ID过期");
        resultMap.put("F6", "多门卡开锁失败-不在时间段内");
        resultMap.put("F7", "临时卡开锁失败-基准ID过期");

        return resultMap.getOrDefault(code, "未知执行结果(" + code + ")");
    }

    private static String normalizeHexByte(String value) {
        if (value == null) {
            return null;
        }
        String code = value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase(Locale.ROOT);
        if (code.length() < 2) {
            return null;
        }
        return code.substring(code.length() - 2);
    }

    //二进制转时间
    public static String reverseTimeConverter(String hexTime) {

//        String hexTime = "694A644F";

        String time1 = "";

        try {
            // 1. 16进制转10进制（秒）
            long epochSeconds = Long.parseLong(hexTime, 16);

            // 2. 转 UTC 时间
            Instant instant = Instant.ofEpochSecond(epochSeconds);

            String utcTime = DateTimeFormatter
                    .ofPattern("yyyy-MM-dd HH:mm:ss")
                    .withZone(ZoneOffset.UTC)
                    .format(instant);

            String time = addHour(utcTime, 8);// 云服务器上要转时间
//            time1 = subMinute(time, 5);
            time1 = time;
        } catch (Exception e) {
            e.printStackTrace();
        }

        return time1;
    }

    public static String subHour(String date1, Integer minute) throws Exception {

        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        Date updateDate = df.parse(date1);

        Calendar c1 = Calendar.getInstance();
        Calendar c2 = Calendar.getInstance();
        Calendar c3 = Calendar.getInstance();
        c1.setTime(updateDate);//要判断的日期
        c2.setTime(updateDate);//初始日期
        c3.setTime(updateDate);//也给初始日期 把分钟加五
        c3.add(Calendar.HOUR, minute);
        c2.add(Calendar.HOUR, +minute);//减去五分钟

        Date date = c2.getTime();

        return df.format(date);
    }

    public static String subMinute(String date1, Integer minute) throws Exception {

        SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        Date updateDate = df.parse(date1);

        Calendar c1 = Calendar.getInstance();
        Calendar c2 = Calendar.getInstance();
        Calendar c3 = Calendar.getInstance();
        c1.setTime(updateDate);//要判断的日期
        c2.setTime(updateDate);//初始日期
        c3.setTime(updateDate);//也给初始日期 把分钟加五
        c3.add(Calendar.MINUTE, minute);
        c2.add(Calendar.MINUTE, -minute);//减去五分钟

        Date date = c2.getTime();
        return df.format(date);
    }


}
