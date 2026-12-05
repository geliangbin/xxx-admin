package com.nexloko.lkl.module.hotel.service.iot.remote;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.REMOTE_UNLOCK_PROTOCOL_INVALID;
/** 从 C4/01 contentHex = lockMac(6B) + BLE原始报文 中安全提取执行结果。 */
public final class BleLockReplyCodec {
    private BleLockReplyCodec() {}
    public static final class B0 {
        private final int instruction, resultCode, dataSource;
        private final long sequence, deviceUtcSeconds;
        public int getInstruction(){return instruction;}
        public long getSequence(){return sequence;}
        public int getResultCode(){return resultCode;}
        public int getDataSource(){return dataSource;}
        public long getDeviceUtcSeconds(){return deviceUtcSeconds;}
        private B0(int instruction,long sequence,int resultCode,int dataSource,long deviceUtcSeconds){
            this.instruction=instruction;this.sequence=sequence;this.resultCode=resultCode;this.dataSource=dataSource;
            this.deviceUtcSeconds=deviceUtcSeconds;
        }
    }
    public static B0 decodeB0(String contentHex,String expectedLockMac){
        if(contentHex==null || expectedLockMac==null || !expectedLockMac.matches("(?i)[0-9a-f]{12}")
                || !contentHex.matches("(?i)[0-9a-f]+") || contentHex.length()!=50) return null;
        byte[] content=parseHex(contentHex);
        if(!BleA4UnlockCodec.hex(java.util.Arrays.copyOfRange(content,0,6)).equalsIgnoreCase(expectedLockMac))return null;
        if((content[6]&255)!=0xB0) return null;
        // 文档P16 B0=0xB0(1)+cmd(1)+seq(3)+来源(1)+结果(1)+电量(1)+版本(1)+UTC(4)+MAC(6)；共19B
        byte[] replyMac=java.util.Arrays.copyOfRange(content,19,25);
        if(!BleA4UnlockCodec.hex(replyMac).equalsIgnoreCase(expectedLockMac))return null;
        long sequence=((long)(content[8]&255)<<16)|((long)(content[9]&255)<<8)|(content[10]&255);
        long deviceUtc = ((long)(content[15]&255)<<24) | ((long)(content[16]&255)<<16)
                | ((long)(content[17]&255)<<8) | (content[18]&255L);
        return new B0(content[7]&255,sequence,content[12]&255,content[11]&255,deviceUtc);
    }
    public static byte[] parseHex(String hex){
        if(hex==null || (hex.length()&1)!=0 || !hex.matches("(?i)[0-9a-f]+"))throw exception(REMOTE_UNLOCK_PROTOCOL_INVALID);
        byte[] out=new byte[hex.length()/2];for(int i=0;i<out.length;i++)out[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);return out;
    }
}
