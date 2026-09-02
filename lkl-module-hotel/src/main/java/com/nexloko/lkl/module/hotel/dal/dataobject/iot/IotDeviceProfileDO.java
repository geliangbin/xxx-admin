package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/** h_device 的管理扩展档案。硬身份仍以 h_device 为唯一主表。 */
@TableName("iot_device_profile")
@Data
@EqualsAndHashCode(callSuper = true)
public class IotDeviceProfileDO extends BaseDO {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private Long productId;
    private String nickname;
    private String picUrl;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Long areaId;
    private String area;
    private String address;
    private String configJson;
}
