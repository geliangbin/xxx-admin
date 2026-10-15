package com.nexloko.lkl.module.hotel.service.iot.remote;
import lombok.Data;
@Data
public class SelfRemoteLockAvailability {
    private boolean self;
    private boolean beancomm;
    /** 真实会话快照；不决定“设备”入口是否存在。 */
    private boolean selfOnline;
    private boolean beancommOnline;
}
