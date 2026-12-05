package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDate;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 门店 Response VO")
@Data
@ExcelIgnoreUnannotated
public class StoreRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "5179")
    @ExcelProperty("id")
    private Integer id;

    @Schema(description = "不再使用，所属公司", example = "12585")
    @ExcelProperty("不再使用，所属公司")
    private Long groupId;

    @Schema(description = "所属品牌", example = "2120")
    @ExcelProperty("所属品牌")
    private Integer brandId;

    @Schema(description = "门店名称", example = "耐客斯")
    @ExcelProperty("门店名称")
    private String name;

    @Schema(description = "关联系统部门ID", example = "100")
    private Long deptId;

    @Schema(description = "标识")
    @ExcelProperty("标识")
    private String code;

    @Schema(description = "门店地址")
    @ExcelProperty("门店地址")
    private String address;

    @Schema(description = "所在省份")
    @ExcelProperty("所在省份")
    private String province;

    @Schema(description = "邮箱")
    @ExcelProperty("邮箱")
    private String email;

    @Schema(description = "所在城市")
    @ExcelProperty("所在城市")
    private String city;

    @Schema(description = "星级（1~5星）")
    @ExcelProperty("星级（1~5星）")
    private Integer starLevel;

    @Schema(description = "酒店类型（如经济型、商务型、度假型）", example = "2")
    @ExcelProperty("酒店类型（如经济型、商务型、度假型）")
    private Integer hotelType;

    @Schema(description = "总房间数", example = "21667")
    @ExcelProperty("总房间数")
    private Integer roomCount;

    @Schema(description = "开业日期")
    @ExcelProperty("开业日期")
    private LocalDate openDate;

    @Schema(description = "状态（0=启用，1=停用）", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("状态（0=启用，1=停用）")
    private Integer status;

    @Schema(description = "经度")
    @ExcelProperty("经度")
    private Double longitude;

    @Schema(description = "纬度")
    @ExcelProperty("纬度")
    private Double latitude;

    @Schema(description = "品牌标志图片链接", example = "https://www.iocoder.cn")
    @ExcelProperty("品牌标志图片链接")
    private String logoUrl;

    @Schema(description = "酒店图片上传张数限制", example = "3")
    @ExcelProperty("酒店图片上传张数限制")
    private Integer hotelImageLimit;

    @Schema(description = "联系电话")
    @ExcelProperty("联系电话")
    private String contactPhone;

    @Schema(description = "联系人")
    @ExcelProperty("联系人")
    private String contactPerson;

    @Schema(description = "客户服务热线")
    @ExcelProperty("客户服务热线")
    private String customerPhone;

    @Schema(description = "酒店描述", example = "随便")
    @ExcelProperty("酒店描述")
    private String description;

    @Schema(description = "wifi名称", example = "耐客斯")
    @ExcelProperty("wifi名称")
    private String wifiName;

    @Schema(description = "wifi密码")
    @ExcelProperty("wifi密码")
    private String wifiPWD;

    @Schema(description = "删除标志（0代表存在 2代表删除）", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("删除标志（0代表存在 2代表删除）")
    private Integer delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String createBy;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你说的对")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "是否开启门禁（1=是，0=否）")
    @ExcelProperty("是否开启门禁（1=是，0=否）")
    private Boolean isEntranceGuard;

    @Schema(description = "是否开启电梯（1=是，0=否）")
    @ExcelProperty("是否开启电梯（1=是，0=否）")
    private Boolean isElevator;

    @Schema(description = "是否开启健身房（1=是，0=否）")
    @ExcelProperty("是否开启健身房（1=是，0=否）")
    private Boolean isFitness;

    @Schema(description = "是否开启洗衣房（1=是，0=否）")
    @ExcelProperty("是否开启洗衣房（1=是，0=否）")
    private Boolean isLaundry;

    @Schema(description = "写卡扇区")
    @ExcelProperty("写卡扇区")
    private Integer cardSector;

    @Schema(description = "写卡扇区密码")
    @ExcelProperty("写卡扇区密码")
    private String cardSectorPwd;

    @Schema(description = "通卡基准id")
    @ExcelProperty("通卡基准id")
    private String baseIdGeneral;

    @Schema(description = "客户基准id")
    @ExcelProperty("客户基准id")
    private String baseIdCustomer;

    @Schema(description = "楼层基准id")
    @ExcelProperty("楼层基准id")
    private String baseIdFloor;

    @Schema(description = "楼栋基准id")
    @ExcelProperty("楼栋基准id")
    private String baseIdBuild;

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
