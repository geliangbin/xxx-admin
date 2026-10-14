package com.nexloko.lkl.module.hotel.service.iot.remote;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Locale;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;

/**
 * 自有门锁协议V1 20B A4帧；仅供协议实验室验证通过后启用。
 * 不得与翼数RCU的10B A4格式混用。所有时效/校验数据只在服务端生成。
 */
public final class BleA4UnlockCodec {
    private BleA4UnlockCodec() {}

    /** A4 + seq(3B) + expiryUTC(4B) + building(1B=0) + floor(2B=0) + baseId(4B=verified configured baseId) + mode(1B) + OTP(3B) + CRC(1B) */
    public static byte[] build(String childMac, String markerHex, long sequence, long nowUtc, int validSeconds, boolean emergency,
                               long baseId, int buildingMask, int floorMask) {
        if (sequence < 1 || sequence > 0xFFFFFFL) throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        if (nowUtc <= 0 || nowUtc + validSeconds > 0xFFFFFFFFL || validSeconds < 1 || validSeconds > 30)
            throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        if (baseId < 0 || baseId > 0xFFFFFFFFL || buildingMask < 0 || buildingMask > 255 || floorMask < 0 || floorMask > 0xFFFF)
            throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        byte[] lockMac = decode12(childMac);
        byte[] marker = decode12(markerHex);
        byte[] frame = new byte[20];
        frame[0] = (byte)0xA4;
        writeN(frame,1,sequence,3);
        writeN(frame,4,nowUtc + validSeconds,4);
        // A4 byte8、byte9~10、byte11~14：楼栋/楼层权限位、通卡基准ID；严禁把UTC填作基准ID。
        frame[8] = (byte) buildingMask;
        writeN(frame, 9, floorMask, 2);
        writeN(frame, 11, baseId, 4);
        frame[15]=(byte)(emergency ? 0x01 : 0x02);
        byte[] input = new byte[16+6+6];
        System.arraycopy(frame,0,input,0,16);
        System.arraycopy(lockMac,0,input,16,6);
        System.arraycopy(marker,0,input,22,6);
        // 关键勘误：协议PDF第6~7页的TOTP处理对象是 MD5 -> 大写32个HEX字符的ASCII字节，
        // 并非16B原始digest。官方示例：A0000001D55CB7ECCE C429E8 -> 0x042683。
        writeN(frame,16, dynamicSixDigits(md5(input)), 3);
        byte[] crcDigest=md5(Arrays.copyOf(frame,19));
        String md5Hex=hex(crcDigest);
        int sum=0;
        for (byte x:md5Hex.getBytes(StandardCharsets.US_ASCII)) sum+=x&0xFF;
        frame[19]=(byte)(sum%0xFF);
        return frame;
    }
    /**
     * BLE A0(12B) 门锁对时。严禁使用网关 F1/0A 的 UTC+8 线协议：
     * BLE A0 所需的是标准 Unix UTC epoch seconds，参考 profileapi LockUtil2.cmdA0。
     * A0 + seq(3B) + utc(4B) + dynamicCode(3B) + crc(1B)
     */
    public static byte[] buildTimeSync(String childMac, String markerHex, long sequence, long nowUtc) {
        if (sequence < 1 || sequence > 0xFFFFFFL || nowUtc < 1 || nowUtc > 0xFFFFFFFFL) {
            throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        }
        byte[] lockMac = decode12(childMac);
        byte[] marker = decode12(markerHex);
        byte[] frame = new byte[12];
        frame[0] = (byte) 0xA0;
        writeN(frame, 1, sequence, 3);
        writeN(frame, 4, nowUtc, 4);
        byte[] input = new byte[8 + 6 + 6];
        System.arraycopy(frame, 0, input, 0, 8);
        System.arraycopy(lockMac, 0, input, 8, 6);
        System.arraycopy(marker, 0, input, 14, 6);
        writeN(frame, 8, dynamicSixDigits(md5(input)), 3);
        byte[] asciiDigest = hex(md5(Arrays.copyOf(frame, 11))).getBytes(StandardCharsets.US_ASCII);
        int sum = 0;
        for (byte b : asciiDigest) sum += b & 0xFF;
        frame[11] = (byte) (sum % 0xFF);
        return frame;
    }

    /** 复现文档第6页TOTP示例：MD5(A0000001D55CB7ECCE C429E8)->042683。 */
    static int dynamicSixDigits(byte[] md5Digest) {
        if(md5Digest==null || md5Digest.length!=16)throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        byte[] asciiMd5 = hex(md5Digest).getBytes(StandardCharsets.US_ASCII);
        int offset=(asciiMd5[0]&0x3F)%(asciiMd5.length-5);
        long dynamic = ((long)(asciiMd5[offset]&0x7F)<<24)
            | ((long)(asciiMd5[offset+1]&0xFF)<<16)
            | ((long)(asciiMd5[offset+2]&0xFF)<<8)
            | (asciiMd5[offset+3]&0xFFL);
        return (int)(dynamic%1_000_000L);
    }

    private static byte[] md5(byte[] data){
        try{return MessageDigest.getInstance("MD5").digest(data);}catch(NoSuchAlgorithmException ex){throw exception(REMOTE_UNLOCK_PROTOCOL_BUILD_FAILED);}
    }
    private static void writeN(byte[] out,int offset,long value,int size){
        for(int i=size-1;i>=0;i--){out[offset+i]=(byte)(value&255);value>>>=8;}
    }
    private static byte[] decode12(String value){
        if(value==null || !value.matches("(?i)^[0-9a-f]{12}$")) throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        byte[] out=new byte[6];for(int i=0;i<6;i++)out[i]=(byte)Integer.parseInt(value.substring(i*2,i*2+2),16);return out;
    }
    public static String hex(byte[] bytes){
        StringBuilder out=new StringBuilder(bytes.length*2);
        for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02X",b&0xFF));
        return out.toString();
    }
}
