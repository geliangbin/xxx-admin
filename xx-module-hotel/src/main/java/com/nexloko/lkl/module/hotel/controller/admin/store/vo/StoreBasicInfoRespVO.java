package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 门店基本信息 Response VO")
@Data
public class StoreBasicInfoRespVO {

    @Schema(description = "门店ID", example = "1")
    private Long id;

    @Schema(description = "所属品牌ID", example = "1")
    private Integer brandId;

    @Schema(description = "门店名称", example = "银杏大厦")
    private String name;

    @Schema(description = "关联系统部门ID", example = "100")
    private Long deptId;

    @Schema(description = "门店标识", example = "STORE001")
    private String code;

    @Schema(description = "门店地址", example = "示例路 1 号")
    private String address;

    @Schema(description = "所在省份", example = "广东省")
    private String province;

    @Schema(description = "所在城市", example = "深圳市")
    private String city;

    @Schema(description = "邮箱", example = "hotel@example.com")
    private String email;

    @Schema(description = "星级（1~5星）", example = "4")
    private Integer starLevel;

    @Schema(description = "酒店类型", example = "2")
    private Integer hotelType;

    @Schema(description = "总房间数", example = "100")
    private Integer roomCount;

    @Schema(description = "开业日期")
    private LocalDate openDate;

    @Schema(description = "状态（0=启用，1=停用）", example = "0")
    private Integer status;

    @Schema(description = "经度", example = "113.123456")
    private Float longitude;

    @Schema(description = "纬度", example = "23.123456")
    private Float latitude;

    @Schema(description = "品牌标志图片链接", example = "https://files.example.com/xxx.png")
    private String logoUrl;

    @Schema(description = "酒店图片上传张数限制", example = "3")
    private Integer hotelImageLimit;

    @Schema(description = "联系电话", example = "10000000000")
    private String contactPhone;

    @Schema(description = "联系人", example = "示例联系人")
    private String contactPerson;

    @Schema(description = "客户服务热线", example = "400-888-8888")
    private String customerPhone;

    @Schema(description = "酒店描述", example = "1234")
    private String description;

    @Schema(description = "wifi名称", example = "nexloko803")
    private String wifiName;

    @Schema(description = "wifi密码", example = "66668888")
    private String wifiPWD;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "是否开启门禁（1=是，0=否）", example = "1")
    private Integer isEntranceGuard;

    @Schema(description = "是否开启电梯（1=是，0=否）", example = "1")
    private Integer isElevator;

    @Schema(description = "是否开启健身房（1=是，0=否）", example = "0")
    private Integer isFitness;

    @Schema(description = "是否开启洗衣房（1=是，0=否）", example = "1")
    private Integer isLaundry;

    @Schema(description = "写卡扇区", example = "1")
    private Integer cardSector;

    @Schema(description = "写卡扇区密码")
    private String cardSectorPwd;

    @Schema(description = "通卡基准id")
    private String baseIdGeneral;

    @Schema(description = "客户基准id")
    private String baseIdCustomer;

    @Schema(description = "楼层基准id")
    private String baseIdFloor;

    @Schema(description = "楼栋基准id")
    private String baseIdBuild;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "物业ID")
    private Integer tenantId;

    @Schema(description = "省编码", example = "440000")
    private String provinceCode;

    @Schema(description = "省名称", example = "广东省")
    private String provinceName;

    @Schema(description = "市编码", example = "440300")
    private String cityCode;

    @Schema(description = "市名称", example = "深圳市")
    private String cityName;

    @Schema(description = "区县编码", example = "440305")
    private String districtCode;

    @Schema(description = "区县名称", example = "南山区")
    private String districtName;

    @Schema(description = "完整地址", example = "广东省深圳市南山区科技园 1 栋 101")
    private String fullAddress;
}