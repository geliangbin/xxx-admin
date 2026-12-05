package com.nexloko.lkl.module.hotel.dal.dataobject.store;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDate;

/**
 * 门店 DO
 *
 * @author 耐克斯
 */
@TableName("h_store")
@KeySequence("h_store_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoreDO extends BaseDO {

    /**
     * id
     */
    @TableId
    private Long id;

    /**
     * 不再使用，所属公司
     */
    private Long groupId;

    /**
     * 所属品牌
     */
    private Integer brandId;

    /**
     * 门店名称
     */
    private String name;

    /**
     * 关联系统部门 ID
     *
     * 说明：
     * 1. 每个门店在创建时都会同步创建一个 system_dept；
     * 2. h_store.dept_id 保存该门店对应的部门 ID；
     * 3. 后台用户 system_users.dept_id 选择该部门后，就可以按门店维度管理用户。
     */
    @TableField("dept_id")
    private Long deptId;

    /**
     * 标识
     */
    private String code;

    /**
     * 门店地址
     */
    private String address;

    /**
     * 所在省份
     */
    private String province;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 所在城市
     */
    private String city;

    /**
     * 星级（1~5星）
     */
    private Integer starLevel;

    /**
     * 酒店类型（如经济型、商务型、度假型）
     */
    private Integer hotelType;

    /**
     * 总房间数
     */
    private Integer roomCount;

    /**
     * 开业日期
     */
    private LocalDate openDate;

    /**
     * 状态（0=启用，1=停用）
     */
    private Integer status;

    /**
     * 经度
     */
    private Double longitude;

    /**
     * 纬度
     */
    private Double latitude;

    /**
     * 品牌标志图片链接
     */
    private String logoUrl;

    /**
     * 酒店图片上传张数限制。
     *
     * <p>用于限制每个门店在“门店管理 - 图片”里最多能维护多少张轮播图片；
     * C端小程序首页也会按该配置最多展示对应张数。</p>
     */
    @TableField("hotel_image_limit")
    private Integer hotelImageLimit;

    /**
     * 联系电话
     */
    private String contactPhone;

    /**
     * 联系人
     */
    private String contactPerson;

    /**
     * 客户服务热线
     */
    private String customerPhone;

    /**
     * 酒店描述
     */
    private String description;

    /**
     * wifi名称
     */
    @TableField("wifiName")
    private String wifiName;

    /**
     * wifi密码
     */
    @TableField("wifiPWD")
    private String wifiPWD;

    /**
     * 删除标志（0代表存在 2代表删除）
     */
    @TableField("del_flag")
    private Integer delFlag;

    /**
     * 创建者
     */
    @TableField("create_by")
    private String createBy;

    /**
     * 更新者
     */
    @TableField("update_by")
    private String updateBy;

    /**
     * 备注
     */
    private String remark;

    /**
     * 是否开启门禁（1=是，0=否）
     */
    @TableField("isEntranceGuard")
    private Boolean isEntranceGuard;

    /**
     * 是否开启电梯（1=是，0=否）
     */
    @TableField("isElevator")
    private Boolean isElevator;

    /**
     * 是否开启健身房（1=是，0=否）
     */
    @TableField("isFitness")
    private Boolean isFitness;

    /**
     * 是否开启洗衣房（1=是，0=否）
     */
    @TableField("isLaundry")
    private Boolean isLaundry;

    /**
     * 写卡扇区
     */
    @TableField("cardSector")
    private Integer cardSector;

    /**
     * 写卡扇区密码
     */
    @TableField("cardSectorPwd")
    private String cardSectorPwd;

    /**
     * 上一次的写卡扇区密码（改密时保留旧密码，供旧卡重制认证候选使用）。
     * 仅在新旧密码不同时更新；密码未变时保持原值。
     */
    @TableField("preCardSectorPwd")
    private String preCardSectorPwd;

    /**
     * 通卡基准id
     */
    @TableField("baseIdGeneral")
    private String baseIdGeneral;

    /**
     * 客户基准id
     */
    @TableField("baseIdCustomer")
    private String baseIdCustomer;

    /**
     * 楼层基准id
     */
    @TableField("baseIdFloor")
    private String baseIdFloor;

    /**
     * 楼栋基准id
     */
    @TableField("baseIdBuild")
    private String baseIdBuild;

    /**
     * 租戶ID
     */
    private Integer tenantId;


    @TableField("province_code")
    private String provinceCode;

    @TableField("province_name")
    private String provinceName;

    @TableField("city_code")
    private String cityCode;

    @TableField("city_name")
    private String cityName;

    @TableField("district_code")
    private String districtCode;

    @TableField("district_name")
    private String districtName;

    @TableField("full_address")
    private String fullAddress;

    /**
     * 翼数酒店ID，对应对方开放平台 hotel_id。
     */
    @TableField("beancomm_hotel_id")
    private Long beancommHotelId;

    /**
     * 翼数酒店名称。
     */
    @TableField("beancomm_hotel_name")
    private String beancommHotelName;

    /**
     * 翼数同步状态：0未绑定 1已绑定 2同步失败 3部分成功。
     */
    @TableField("beancomm_sync_status")
    private Integer beancommSyncStatus;

    /**
     * 翼数同步信息/失败原因。
     */
    @TableField("beancomm_sync_msg")
    private String beancommSyncMsg;

    /**
     * 翼数最近同步时间。
     */
    @TableField("beancomm_sync_time")
    private java.time.LocalDateTime beancommSyncTime;

}