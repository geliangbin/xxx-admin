package com.nexloko.lkl.module.hotel.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;

/**
 * 酒店模块错误码定义
 *
 * <p>
 * 统一格式：
 * 1_002_模块编号_错误序号
 * </p>
 *
 * <p>
 * 模块编号说明：
 * 001 = 入住订单操作日志
 * 002 = 品牌
 * 003 = 广告
 * 004 = 楼层
 * 005 = 门店
 * 006 = 楼栋
 * 007 = 房型
 * 008 = 写卡器
 * 009 = 制卡记录 / 卡片分析
 * 010 = 版本升级
 * 011 = 权益券类型
 * 012 = 核销券
 * 013 = 门锁测试记录
 * 014 = 房间
 * 015 = 酒店评价
 * 016 = 床位类型
 * 017 = 房间类型-床位类型关联
 * 018 = 入住单
 * 019 = 续房 / 工单
 * 020 = 入住单-客人关联
 * 021 = 消息
 * 022 = 房间打扫记录
 * 023 = 入住人 / 客人
 * 024 = 送物聊天记录
 * </p>
 */
public interface ErrorCodeConstants {

    // =====================================================================================
    // 000 小程序认证模块 1_002_000_xxx
    // =====================================================================================

    ErrorCode AUTH_LOGIN_USER_NOT_EXISTS = new ErrorCode(1_002_000_100, "用户不存在，请先在后台创建用户");

    // =====================================================================================
    // 001 入住订单操作日志模块 1_002_001_xxx
    // =====================================================================================

    ErrorCode OPERATION_LOG_NOT_EXISTS = new ErrorCode(1_002_001_001, "入住订单操作日志不存在");

    // =====================================================================================
    // 002 品牌模块 1_002_002_xxx
    // =====================================================================================

    ErrorCode BRAND_NOT_EXISTS = new ErrorCode(1_002_002_001, "品牌不存在");

    ErrorCode BRAND_CREATE_FAILED = new ErrorCode(1_002_002_002, "新增品牌失败，请稍后重试");

    ErrorCode BRAND_UPDATE_FAILED = new ErrorCode(1_002_002_003, "修改品牌失败，请稍后重试");

    ErrorCode BRAND_DELETE_FAILED = new ErrorCode(1_002_002_004, "删除品牌失败，请稍后重试");

    ErrorCode BRAND_BATCH_DELETE_FAILED = new ErrorCode(1_002_002_005, "批量删除品牌失败，请稍后重试");

    ErrorCode BRAND_NAME_EXISTS = new ErrorCode(1_002_002_006, "品牌名称已存在，请勿重复添加");

    ErrorCode BRAND_HAS_RELATED_STORE = new ErrorCode(1_002_002_007, "品牌已关联门店，不能删除");

    // =====================================================================================
    // 003 广告模块 1_002_003_xxx
    // =====================================================================================

    ErrorCode ADVERTISE_NOT_EXISTS = new ErrorCode(1_002_003_001, "广告管理不存在");

    ErrorCode ADVERTISE_IMAGE_LIMIT_REACHED = new ErrorCode(1_002_003_002, "酒店图片张数达到了张数限制");

    // =====================================================================================
    // 004 楼层模块 1_002_004_xxx
    // =====================================================================================

    ErrorCode FLOOR_NOT_EXISTS = new ErrorCode(1_002_004_001, "楼层不存在");

    ErrorCode FLOOR_NUMBER_EXISTS = new ErrorCode(1_002_004_002, "该楼栋下楼层号已存在，请勿重复添加");

    ErrorCode FLOOR_BATCH_START_GREATER_THAN_END = new ErrorCode(1_002_004_003, "起始楼层不能大于结束楼层");

    ErrorCode FLOOR_BATCH_EMPTY = new ErrorCode(1_002_004_004, "没有可添加的楼层，请检查楼层范围或排除楼层设置");

    ErrorCode FLOOR_BATCH_EXISTS = new ErrorCode(1_002_004_005, "部分楼层已存在，不能重复添加");

    ErrorCode FLOOR_BATCH_ADD_FAILED = new ErrorCode(1_002_004_006, "批量添加楼层失败，请稍后重试");

    ErrorCode FLOOR_CREATE_FAILED = new ErrorCode(1_002_004_007, "新增楼层失败，请稍后重试");

    ErrorCode FLOOR_UPDATE_FAILED = new ErrorCode(1_002_004_008, "修改楼层失败，请稍后重试");

    ErrorCode FLOOR_DELETE_FAILED = new ErrorCode(1_002_004_009, "删除楼层失败，请稍后重试");

    ErrorCode FLOOR_BATCH_DELETE_FAILED = new ErrorCode(1_002_004_010, "批量删除楼层失败，请稍后重试");
    ErrorCode FLOOR_CODE_GENERATE_FAILED = new ErrorCode(1_002_004_011, "楼层唯一编码生成失败，请稍后重试");

    // =====================================================================================
    // 005 门店模块 1_002_005_xxx
    // =====================================================================================

    ErrorCode STORE_NOT_EXISTS = new ErrorCode(1_002_005_001, "门店不存在");

    ErrorCode STORE_CREATE_FAILED = new ErrorCode(1_002_005_002, "新增门店失败，请稍后重试");

    ErrorCode STORE_UPDATE_FAILED = new ErrorCode(1_002_005_003, "修改门店失败，请稍后重试");

    ErrorCode STORE_DELETE_FAILED = new ErrorCode(1_002_005_004, "删除门店失败，请稍后重试");

    ErrorCode STORE_BATCH_DELETE_FAILED = new ErrorCode(1_002_005_005, "批量删除门店失败，请稍后重试");

    ErrorCode STORE_NAME_EXISTS = new ErrorCode(1_002_005_006, "门店名称已存在，请勿重复添加");

    ErrorCode STORE_HAS_RELATED_BUILD = new ErrorCode(1_002_005_007, "门店已绑定楼栋，不能删除");

    ErrorCode STORE_NAME_TOO_LONG_FOR_DEPT = new ErrorCode(1_002_005_008, "门店名称长度不能超过30个字符，因为需要同步到系统部门");

    ErrorCode STORE_DEPT_SYNC_FAILED = new ErrorCode(1_002_005_009, "门店同步系统部门失败，请稍后重试");

    ErrorCode STORE_HAS_RELATED_USER = new ErrorCode(1_002_005_010, "门店部门下已有用户，不能删除");

    ErrorCode STORE_ID_REQUIRED = new ErrorCode(1_020_000_001, "请选择门店");

    ErrorCode STORE_IMAGE_LIMIT_INVALID = new ErrorCode(1_002_005_011, "酒店图片上传张数限制配置不正确");

    ErrorCode STORE_CARD_CONFIG_PERMISSION_DENIED = new ErrorCode(1_002_005_012, "当前账号没有门店写卡配置权限");

    ErrorCode STORE_CARD_CONFIG_BASE_ID_TYPE_INVALID = new ErrorCode(1_002_005_013, "门店写卡配置基准ID类型不正确");

    ErrorCode STORE_BRAND_REQUIRED = new ErrorCode(1_002_005_014, "请选择所属品牌");

    ErrorCode STORE_BRAND_NOT_EXISTS = new ErrorCode(1_002_005_015, "所属品牌不存在或已删除，请重新选择");

    ErrorCode STORE_BRAND_DISABLED = new ErrorCode(1_002_005_016, "所属品牌已停用，不能新建或切换到该品牌");

    // ========== 楼栋 1-014-001-000 ==========
    ErrorCode BUILD_STORE_ID_REQUIRED = new ErrorCode(1_014_001_000, "请选择所属门店");

    // =====================================================================================
    // 006 楼栋模块 1_002_006_xxx
    // =====================================================================================

    ErrorCode BUILD_NOT_EXISTS = new ErrorCode(1_002_006_001, "楼栋不存在");

    ErrorCode BUILD_CREATE_FAILED = new ErrorCode(1_002_006_002, "新增楼栋失败，请稍后重试");

    ErrorCode BUILD_UPDATE_FAILED = new ErrorCode(1_002_006_003, "修改楼栋失败，请稍后重试");

    ErrorCode BUILD_DELETE_FAILED = new ErrorCode(1_002_006_004, "删除楼栋失败，请稍后重试");

    ErrorCode BUILD_BATCH_DELETE_FAILED = new ErrorCode(1_002_006_005, "批量删除楼栋失败，请稍后重试");

    ErrorCode BUILD_NAME_EXISTS = new ErrorCode(1_002_006_006, "楼栋名称已存在，请勿重复添加");

    ErrorCode BUILD_HAS_RELATED_FLOOR = new ErrorCode(1_002_006_007, "楼栋已绑定楼层，不能删除");
    ErrorCode BUILD_CODE_GENERATE_FAILED = new ErrorCode(1_002_006_008, "楼栋唯一编码生成失败，请稍后重试");
    ErrorCode BUILD_BIT_NUMBER_RANGE_ERROR = new ErrorCode(1_002_006_009, "楼栋映射编号必须是 1~8 的数字，例如 01、02、08");
    ErrorCode BUILD_BIT_NUMBER_DUPLICATE = new ErrorCode(1_002_006_010, "当前门店下楼栋映射编号已存在，请使用 01~08 中未占用的编号");
    ErrorCode BUILD_BIT_NUMBER_NOT_AVAILABLE = new ErrorCode(1_002_006_011, "当前门店下 1~8 的楼栋映射编号已用完，不能再新增楼栋");

    // =====================================================================================
    // 007 房型模块 1_002_007_xxx
    // =====================================================================================

    ErrorCode ROOM_TYPE_NOT_EXISTS = new ErrorCode(1_002_007_001, "房型不存在");

    ErrorCode ROOM_TYPE_CREATE_FAILED = new ErrorCode(1_002_007_002, "新增房型失败，请稍后重试");

    ErrorCode ROOM_TYPE_UPDATE_FAILED = new ErrorCode(1_002_007_003, "修改房型失败，请稍后重试");

    ErrorCode ROOM_TYPE_DELETE_FAILED = new ErrorCode(1_002_007_004, "删除房型失败，请稍后重试");

    ErrorCode ROOM_TYPE_BATCH_DELETE_FAILED = new ErrorCode(1_002_007_005, "批量删除房型失败，请稍后重试");

    ErrorCode ROOM_TYPE_NAME_EXISTS = new ErrorCode(1_002_007_006, "房型名称已存在，请勿重复添加");

    ErrorCode ROOM_TYPE_CODE_EXISTS = new ErrorCode(1_002_007_007, "房型编码已存在，请勿重复添加");

    // =====================================================================================
    // 008 写卡器模块 1_002_008_xxx
    // =====================================================================================

    ErrorCode WRITE_CARD_NOT_EXISTS = new ErrorCode(1_002_008_001, "酒店写卡器不存在");

    ErrorCode WRITE_CARD_CREATE_FAILED = new ErrorCode(1_002_008_002, "新增酒店写卡器失败，请稍后重试");

    ErrorCode WRITE_CARD_UPDATE_FAILED = new ErrorCode(1_002_008_003, "修改酒店写卡器失败，请稍后重试");

    ErrorCode WRITE_CARD_DELETE_FAILED = new ErrorCode(1_002_008_004, "删除酒店写卡器失败，请稍后重试");

    ErrorCode WRITE_CARD_BATCH_DELETE_FAILED = new ErrorCode(1_002_008_005, "批量删除酒店写卡器失败，请稍后重试");

    ErrorCode WRITE_CARD_DEVICE_MAC_EXISTS = new ErrorCode(1_002_008_006, "发卡器 MAC 已存在，请勿重复添加");

    ErrorCode WRITE_CARD_HAS_RELATED_DATA = new ErrorCode(1_002_008_007, "当前酒店写卡器已被其他业务引用，不能删除");

    ErrorCode WRITE_CARD_DEVICE_MAC_REQUIRED = new ErrorCode(1_002_008_008, "发卡器 MAC 不能为空");

    // =====================================================================================
    // 009 制卡记录 / 卡片分析模块 1_002_009_xxx
    // =====================================================================================

    ErrorCode CARD_RECORD_NOT_EXISTS = new ErrorCode(1_002_009_001, "酒店制卡记录不存在");

    ErrorCode CARD_RECORD_CREATE_FAILED = new ErrorCode(1_002_009_002, "新增酒店制卡记录失败，请稍后重试");

    ErrorCode CARD_RECORD_UPDATE_FAILED = new ErrorCode(1_002_009_003, "修改酒店制卡记录失败，请稍后重试");

    ErrorCode CARD_RECORD_DELETE_FAILED = new ErrorCode(1_002_009_004, "删除酒店制卡记录失败，请稍后重试");

    ErrorCode CARD_RECORD_BATCH_DELETE_FAILED = new ErrorCode(1_002_009_005, "批量删除酒店制卡记录失败，请稍后重试");

    ErrorCode CARD_RECORD_DUPLICATE = new ErrorCode(1_002_009_006, "当前卡片记录已存在，请勿重复添加");

    ErrorCode CARD_RECORD_STATUS_UPDATE_FAILED = new ErrorCode(1_002_009_007, "更新卡片状态失败，请稍后重试");

    ErrorCode CARD_RECORD_NOT_ALLOW_UPDATE = new ErrorCode(1_002_009_008, "发卡记录属于业务流水，不允许手工修改");

    ErrorCode CARD_RECORD_NOT_ALLOW_DELETE = new ErrorCode(1_002_009_009, "发卡记录属于业务流水，不允许手工删除");

    // ---------- 卡片分析参数校验 ----------

    ErrorCode CARD_ANALYSIS_CARD_NUMBER_REQUIRED = new ErrorCode(1_002_009_020, "未读到卡号，请将卡片放稳后重新分析");

    ErrorCode CARD_ANALYSIS_CMD_REQUIRED = new ErrorCode(1_002_009_021, "未收到门锁刷卡日志数据，请将卡片放稳后重新分析");

    ErrorCode CARD_ANALYSIS_CMD1_REQUIRED = new ErrorCode(1_002_009_022, "未收到卡片的门锁数据，请将卡片放稳后重新分析");

    ErrorCode CARD_ANALYSIS_CMD_FORMAT_ERROR = new ErrorCode(1_002_009_023, "cmd 格式不正确");

    ErrorCode CARD_ANALYSIS_CMD1_FORMAT_ERROR = new ErrorCode(1_002_009_024, "cmd1 格式不正确");

    ErrorCode CARD_ANALYSIS_CARD_RECORD_NOT_EXISTS = new ErrorCode(1_002_009_025, "没有卡片信息");

    ErrorCode CARD_ANALYSIS_ROOM_NOT_EXISTS = new ErrorCode(1_002_009_026, "卡片关联的房间不存在");

    ErrorCode CARD_ANALYSIS_LIVE_ORDER_NOT_EXISTS = new ErrorCode(1_002_009_027, "卡片关联的入住单不存在");

    ErrorCode CARD_ANALYSIS_PARSE_FAILED = new ErrorCode(1_002_009_028, "卡片解析失败，请检查卡片数据");

    // =====================================================================================
    // 010 版本升级模块 1_002_010_xxx
    // =======================================go==============================================

    ErrorCode VERSION_NOT_EXISTS = new ErrorCode(1_002_010_001, "版本升级不存在");

    ErrorCode VERSION_ID_REQUIRED = new ErrorCode(1_002_010_002, "版本升级ID不能为空");

    ErrorCode VERSION_IDS_REQUIRED = new ErrorCode(1_002_010_003, "版本升级ID列表不能为空");

    ErrorCode VERSION_DUPLICATE = new ErrorCode(1_002_010_004, "相同产品分类、产品、硬件型号、协议版本、固件版本的版本记录已存在");
    ErrorCode VERSION_CATEGORY_INVALID = new ErrorCode(1_002_010_005, "产品分类不存在、已删除或已禁用");
    ErrorCode VERSION_PRODUCT_INVALID = new ErrorCode(1_002_010_006, "产品不存在、已删除或已禁用");
    ErrorCode VERSION_MODEL_INVALID = new ErrorCode(1_002_010_007, "硬件型号不存在、已删除或已禁用");
    ErrorCode VERSION_PRODUCT_CATEGORY_NOT_MATCH = new ErrorCode(1_002_010_008, "所选产品不属于所选产品分类");
    ErrorCode VERSION_PRODUCT_MODEL_NOT_MATCH = new ErrorCode(1_002_010_009, "所选硬件型号与产品绑定的硬件型号不一致");
    ErrorCode VERSION_HARDWARE_MODEL_NOT_FOUND = new ErrorCode(1_002_010_010,
            "硬件型号【{}】未在 h_device_model 中匹配到启用型号，不能创建版本");
    ErrorCode VERSION_HARDWARE_MODEL_AMBIGUOUS = new ErrorCode(1_002_010_011,
            "硬件型号【{}】在 h_device_model 中匹配到多个不同产品，请先整理型号主数据");
    ErrorCode VERSION_RELEASE_ALREADY_EXISTS = new ErrorCode(1_002_010_012,
            "硬件型号【{}】已存在 release 正式版本【{}】，同一硬件型号只能保留一个 release 版本");
    ErrorCode VERSION_HARDWARE_MODEL_PRODUCT_EMPTY = new ErrorCode(1_002_010_013,
            "硬件型号【{}】在 h_device_model 中未配置产品名称，不能创建版本");

    // =====================================================================================
    // 011 权益券类型模块 1_002_011_xxx
    // =====================================================================================

    ErrorCode COUPON_TYPE_NOT_EXISTS = new ErrorCode(1_002_011_001, "当前门店级权益券类型不存在");

    ErrorCode COUPON_TYPE_CODE_DUPLICATE = new ErrorCode(1_002_011_002, "当前门店下已存在相同的权益券类型编码");

    ErrorCode COUPON_TYPE_HAS_RELATED_DATA = new ErrorCode(1_002_011_003, "当前门店级权益券类型已被其他业务引用，不能删除");

    ErrorCode COUPON_TYPE_NAME_DUPLICATE = new ErrorCode(1_002_011_004, "当前门店下已存在相同的权益券类型名称");

    // =====================================================================================
    // 012 核销券模块 1_002_012_xxx
    // =====================================================================================

    ErrorCode COUPON_NOT_EXISTS = new ErrorCode(1_002_012_001, "核销劵不存在");

    ErrorCode COUPON_ID_IS_NULL = new ErrorCode(1_002_012_002, "核销劵编号不能为空");

    ErrorCode COUPON_IDS_IS_EMPTY = new ErrorCode(1_002_012_003, "核销劵编号列表不能为空");

    ErrorCode COUPON_TYPE_IS_EMPTY = new ErrorCode(1_002_012_004, "核销劵类型不能为空");

    ErrorCode COUPON_BEGIN_TIME_IS_NULL = new ErrorCode(1_002_012_005, "核销劵开始时间不能为空");

    ErrorCode COUPON_END_TIME_IS_NULL = new ErrorCode(1_002_012_006, "核销劵截止时间不能为空");

    ErrorCode COUPON_TIME_ILLEGAL = new ErrorCode(1_002_012_007, "核销劵开始时间不能晚于截止时间");

    ErrorCode COUPON_STATUS_IS_NULL = new ErrorCode(1_002_012_008, "核销劵使用状态不能为空");

    ErrorCode COUPON_NUMBER_ILLEGAL = new ErrorCode(1_002_012_009, "核销劵数量必须大于 0");

    ErrorCode COUPON_COUNT_ILLEGAL = new ErrorCode(1_002_012_010, "核销数量不能小于 0");

    ErrorCode COUPON_CODE_REQUIRED = new ErrorCode(1_002_012_011, "核销码不能为空");

    ErrorCode COUPON_CODE_DUPLICATE = new ErrorCode(1_002_012_012, "当前门店下已存在相同核销码");

    ErrorCode COUPON_ALREADY_USED = new ErrorCode(1_002_012_013, "当前权益券已全部核销，不能重复核销");

    ErrorCode COUPON_EXPIRED = new ErrorCode(1_002_012_014, "当前权益券已过期，不能核销");

    ErrorCode COUPON_NOT_EFFECTIVE = new ErrorCode(1_002_012_015, "当前权益券尚未生效，不能核销");

    ErrorCode COUPON_VERIFY_COUNT_ILLEGAL = new ErrorCode(1_002_012_016, "本次核销数量必须大于 0");

    ErrorCode COUPON_VERIFY_COUNT_OVER_LIMIT = new ErrorCode(1_002_012_017, "本次核销数量不能大于剩余数量");

    ErrorCode COUPON_VERIFY_FAILED = new ErrorCode(1_002_012_018, "权益券核销失败，请刷新后重试");

    ErrorCode COUPON_VERIFY_PARAM_REQUIRED = new ErrorCode(1_002_012_019, "核销参数不能为空");

    ErrorCode COUPON_COUNT_OVER_NUMBER = new ErrorCode(1_002_012_020, "已核销数量不能大于发放数量");

    ErrorCode COUPON_TYPE_STORE_NOT_MATCH = new ErrorCode(1_002_012_021, "券类型不属于当前门店");

    ErrorCode COUPON_TYPE_DISABLED = new ErrorCode(1_002_012_022, "当前券类型已停用，不能发券");

    ErrorCode COUPON_PHONE_REQUIRED = new ErrorCode(1_002_012_023, "住客手机号不能为空");

    ErrorCode COUPON_VERIFY_TIME_NOT_MATCH = new ErrorCode(1_002_012_024, "当前不在核销时段内，不能核销");

    // =====================================================================================
    // 013 门锁测试记录模块 1_002_013_xxx
    // =====================================================================================

    ErrorCode TEST_RECORD_NOT_EXISTS = new ErrorCode(1_002_013_001, "门锁测试记录不存在");

    // =====================================================================================
    // 014 房间模块 1_002_014_xxx
    // =====================================================================================

    ErrorCode ROOM_NOT_EXISTS = new ErrorCode(1_002_014_001, "房间不存在");

    ErrorCode ROOM_IMPORT_DATA_EMPTY = new ErrorCode(1_002_014_002, "导入数据不能为空");

    ErrorCode ROOM_STORE_NOT_EXISTS = new ErrorCode(1_002_014_003, "所属门店不存在");

    ErrorCode ROOM_BUILD_NOT_EXISTS = new ErrorCode(1_002_014_004, "所属楼栋不存在");

    ErrorCode ROOM_FLOOR_NOT_EXISTS = new ErrorCode(1_002_014_005, "所属楼层不存在");

    ErrorCode ROOM_TYPE_NOT_EXISTS_FOR_ROOM = new ErrorCode(1_002_014_006, "所属房型不存在");

    ErrorCode ROOM_BUILD_STORE_NOT_MATCH = new ErrorCode(1_002_014_007, "所属楼栋与门店不匹配");

    ErrorCode ROOM_FLOOR_BUILD_NOT_MATCH = new ErrorCode(1_002_014_008, "所属楼层与楼栋不匹配");

    ErrorCode ROOM_TYPE_STORE_NOT_MATCH = new ErrorCode(1_002_014_009, "房间类型与门店不匹配");

    ErrorCode ROOM_NUM_EXISTS = new ErrorCode(1_002_014_010, "房间号【{}】已存在，位于楼栋【{}】、楼层【{}】、房间【{}】，请重新输入");

    ErrorCode ROOM_NICK_NUM_EXISTS = new ErrorCode(1_002_014_011, "房间别名【{}】已存在，位于楼栋【{}】、楼层【{}】、房间【{}】，请重新输入");

    ErrorCode ROOM_DEVICE_ID_EXISTS = new ErrorCode(1_002_014_012, "门锁ID已被绑定");

    ErrorCode ROOM_BATCH_NUM_INVALID = new ErrorCode(1_002_014_013, "批量添加房号区间不合法");

    ErrorCode ROOM_PARAM_REQUIRED = new ErrorCode(1_002_014_014, "房间必填参数不能为空");

    ErrorCode ROOM_IMPORT_STORE_NOT_MATCH = new ErrorCode(1_002_014_015, "导入模板中的门店名称与当前门店不一致");

    ErrorCode ROOM_ALREADY_OCCUPIED = new ErrorCode(1_002_014_016, "该房间已被占用，无法办理入住");

    ErrorCode ROOM_CHECK_IN_FAILED = new ErrorCode(1_002_014_017, "办理入住失败，请稍后重试");

    ErrorCode ROOM_CHECK_OUT_TIME_INVALID = new ErrorCode(1_002_014_018, "退房时间必须晚于入住时间");

    ErrorCode ROOM_STORE_NOT_MATCH = new ErrorCode(1_002_014_019, "房间与门店不匹配");

    ErrorCode ROOM_DISABLED = new ErrorCode(1_002_014_020, "该房间未启用，无法办理入住");

    ErrorCode ROOM_CHECK_IN_TIME_REQUIRED = new ErrorCode(1_002_014_021, "入住时间不能为空");

    ErrorCode ROOM_CHECK_OUT_TIME_REQUIRED = new ErrorCode(1_002_014_022, "退房时间不能为空");

    ErrorCode ROOM_CREATE_FAILED = new ErrorCode(1_002_014_023, "新增房间失败，请稍后重试");

    ErrorCode ROOM_UPDATE_FAILED = new ErrorCode(1_002_014_024, "修改房间失败，请稍后重试");

    ErrorCode ROOM_DELETE_FAILED = new ErrorCode(1_002_014_025, "删除房间失败，请稍后重试");

    ErrorCode ROOM_BATCH_DELETE_FAILED = new ErrorCode(1_002_014_026, "批量删除房间失败，请稍后重试");

    ErrorCode ROOM_CLEAN_STATE_UPDATE_FAILED = new ErrorCode(1_002_014_027, "房间卫生状态更新失败，请稍后重试");

    ErrorCode ROOM_LIVE_STATUS_UPDATE_FAILED = new ErrorCode(1_002_014_028, "房间入住状态更新失败，请稍后重试");

    // =====================================================================================
    // 015 酒店评价模块 1_002_015_xxx
    // =====================================================================================

    ErrorCode EVALUATE_NOT_EXISTS = new ErrorCode(1_002_015_001, "酒店评价不存在");

    ErrorCode EVALUATE_CREATE_FAILED = new ErrorCode(1_002_015_002, "新增酒店评价失败，请稍后重试");

    ErrorCode EVALUATE_UPDATE_FAILED = new ErrorCode(1_002_015_003, "修改酒店评价失败，请稍后重试");

    ErrorCode EVALUATE_DELETE_FAILED = new ErrorCode(1_002_015_004, "删除酒店评价失败，请稍后重试");

    ErrorCode EVALUATE_BATCH_DELETE_FAILED = new ErrorCode(1_002_015_005, "批量删除酒店评价失败，请稍后重试");

    // =====================================================================================
    // 016 床位类型模块 1_002_016_xxx
    // =====================================================================================

    ErrorCode BED_TYPE_NOT_EXISTS = new ErrorCode(1_002_016_001, "床位类型不存在");

    ErrorCode BED_TYPE_NAME_DUPLICATE = new ErrorCode(1_002_016_002, "床位类型名称已存在");

    ErrorCode BED_TYPE_NAME_EMPTY = new ErrorCode(1_002_016_003, "床位类型名称不能为空");

    ErrorCode BED_TYPE_WIDTH_INVALID = new ErrorCode(1_002_016_004, "床位宽度必须大于 0");

    ErrorCode BED_TYPE_ID_LIST_EMPTY = new ErrorCode(1_002_016_005, "请选择要删除的床位类型");

    ErrorCode BED_TYPE_IN_USE = new ErrorCode(1_002_016_006, "床位类型已被房间类型关联使用，不能删除");

    // =====================================================================================
    // 017 房间类型-床位类型关联模块 1_002_017_xxx
    // =====================================================================================

    ErrorCode ROOM_TYPE_BED_NOT_EXISTS = new ErrorCode(1_002_017_001, "房间类型-床位类型关联不存在");

    ErrorCode ROOM_TYPE_BED_ID_LIST_EMPTY = new ErrorCode(1_002_017_002, "请选择要删除的房间类型-床位类型关联");

    ErrorCode ROOM_TYPE_BED_ROOM_TYPE_ID_EMPTY = new ErrorCode(1_002_017_003, "房间类型不能为空");

    ErrorCode ROOM_TYPE_BED_BED_TYPE_ID_EMPTY = new ErrorCode(1_002_017_004, "床位类型不能为空");

    ErrorCode ROOM_TYPE_BED_QUANTITY_INVALID = new ErrorCode(1_002_017_005, "床位数必须大于 0");

    ErrorCode ROOM_TYPE_BED_DUPLICATE = new ErrorCode(1_002_017_006, "当前房间类型下，该床位类型已存在关联关系");

    // =====================================================================================
    // 018 入住单模块 1_002_018_xxx
    // =====================================================================================

    ErrorCode LIVE_ORDER_NOT_EXISTS = new ErrorCode(1_002_018_001, "入住单不存在");

    ErrorCode LIVE_ORDER_STATUS_INVALID = new ErrorCode(1_002_018_002, "当前入住单状态不允许换房");

    ErrorCode LIVE_ORDER_ALREADY_REPLACED = new ErrorCode(1_002_018_003, "当前入住单已换房，不能重复操作");

    ErrorCode LIVE_ORDER_CHANGE_ROOM_FAILED = new ErrorCode(1_002_018_004, "换房失败，请稍后重试");

    ErrorCode LIVE_ORDER_CHANGE_ROOM_SAME_ROOM = new ErrorCode(1_002_018_005, "新房间不能与原房间相同");

    ErrorCode LIVE_ORDER_CHANGE_ROOM_TARGET_LOCK_NOT_BOUND = new ErrorCode(1_002_018_006, "目标房间未绑定门锁，无法换房");

    ErrorCode LIVE_ORDER_STATUS_NOT_ALLOW_ADD_GUEST = new ErrorCode(1_002_018_007, "当前入住单状态不允许新增入住人");

    ErrorCode LIVE_ORDER_GUEST_PHONE_EXISTS = new ErrorCode(1_002_018_008, "该手机号已存在，不能重复添加同住人");

    ErrorCode LIVE_ORDER_GUEST_ID_NUMBER_EXISTS = new ErrorCode(1_002_018_009, "该证件号已存在，不能重复添加同住人");

    ErrorCode LIVE_ORDER_ALREADY_CHECKED_OUT = new ErrorCode(1_002_018_010, "该订单已退房，请勿重复操作");

    ErrorCode LIVE_ORDER_STATUS_INVALID_FOR_CHECKOUT = new ErrorCode(1_002_018_011, "当前订单状态不允许退房");

    ErrorCode LIVE_ORDER_ROOM_ID_EMPTY = new ErrorCode(1_002_018_012, "入住单未绑定房间，无法执行退房");

    ErrorCode LIVE_ORDER_CHECKOUT_FAILED = new ErrorCode(1_002_018_013, "退房失败，订单可能已被其他请求处理");

    ErrorCode LIVE_ORDER_ID_REQUIRED = new ErrorCode(1_002_018_014, "入住单ID不能为空");

    ErrorCode LIVE_ORDER_STATUS_INVALID_FOR_CONTINUE_STAY = new ErrorCode(1_002_018_015, "当前订单状态不允许续住");

    ErrorCode LIVE_ORDER_CONTINUE_STAY_FAILED = new ErrorCode(1_002_018_016, "续住失败，订单可能已被其他请求处理");

    ErrorCode LIVE_ORDER_ROOM_NOT_MATCH = new ErrorCode(1_002_018_017, "入住单与房间不匹配");

    ErrorCode LIVE_ORDER_STORE_NOT_MATCH = new ErrorCode(1_002_018_018, "入住单与门店不匹配");

    ErrorCode LIVE_ORDER_EXTEND_STAY_TIME_REQUIRED = new ErrorCode(1_002_018_019, "新退房时间不能为空");

    ErrorCode LIVE_ORDER_EXTEND_STAY_TIME_INVALID = new ErrorCode(1_002_018_020, "新退房时间必须晚于原退房时间");

    ErrorCode LIVE_ORDER_ROOM_ID_MISSING = new ErrorCode(1_002_018_021, "入住单未关联房间，无法退房");

    // ---------- 客人离店 ----------

    ErrorCode LIVE_ORDER_GUEST_ID_REQUIRED = new ErrorCode(1_002_018_022, "客人ID不能为空");

    ErrorCode LIVE_ORDER_GUEST_NOT_EXISTS = new ErrorCode(1_002_018_023, "客人不存在");

    ErrorCode LIVE_ORDER_GUEST_ORDER_ID_MISSING = new ErrorCode(1_002_018_024, "客人未关联入住单，无法离店");

    ErrorCode LIVE_ORDER_GUEST_ALREADY_CHECKED_OUT = new ErrorCode(1_002_018_025, "客人已离店，请勿重复操作");

    ErrorCode LIVE_ORDER_ORDER_ALREADY_CHECKED_OUT_FOR_GUEST = new ErrorCode(1_002_018_026, "当前入住单已退房，不能再执行客人离店");

    ErrorCode LIVE_ORDER_GUEST_CHECKOUT_FAILED = new ErrorCode(1_002_018_027, "客人离店失败，请刷新后重试");

    ErrorCode LIVE_ORDER_ROOM_DIRTY_UPDATE_FAILED = new ErrorCode(1_002_018_028, "房间脏房状态更新失败");

    // =====================================================================================
    // 019 续房 / 工单模块 1_002_019_xxx
    // =====================================================================================

    ErrorCode ROOM_EXTENSION_NOT_EXISTS = new ErrorCode(1_002_019_001, "续房记录不存在");

    ErrorCode ROOM_EXTENSION_ID_REQUIRED = new ErrorCode(1_002_019_002, "续房记录ID不能为空");

    ErrorCode ROOM_EXTENSION_IDS_REQUIRED = new ErrorCode(1_002_019_003, "续房记录ID列表不能为空");

    ErrorCode ROOM_EXTENSION_PARAM_REQUIRED = new ErrorCode(1_002_019_004, "续房参数不能为空");

    ErrorCode ROOM_EXTENSION_RELATION_INVALID = new ErrorCode(1_002_019_005, "续房工单与当前入住单或房间不匹配");

    ErrorCode ROOM_EXTENSION_UPDATE_FAILED = new ErrorCode(1_002_019_006, "续房工单更新失败");

    ErrorCode ROOM_EXTENSION_STATUS_INVALID = new ErrorCode(1_002_019_007, "当前续房工单状态不允许操作");

    ErrorCode ROOM_EXTENSION_ALREADY_HANDLED = new ErrorCode(1_002_019_008, "当前续房工单已处理，请勿重复操作");

    ErrorCode CHANGE_ROOM_WORK_ORDER_NOT_EXISTS = new ErrorCode(1_002_019_009, "换房工单不存在");

    ErrorCode CHANGE_ROOM_WORK_ORDER_RELATION_INVALID = new ErrorCode(1_002_019_010, "换房工单与当前入住单或房间不匹配");

    ErrorCode CHANGE_ROOM_WORK_ORDER_UPDATE_FAILED = new ErrorCode(1_002_019_011, "换房工单更新失败，请刷新后重试");

    ErrorCode CHANGE_ROOM_WORK_ORDER_STATUS_INVALID = new ErrorCode(1_002_019_012, "当前换房工单状态不允许操作");

    // =====================================================================================
    // 020 入住单-客人关联模块 1_002_020_xxx
    // =====================================================================================

    ErrorCode ORDER_GUEST_NOT_EXISTS = new ErrorCode(1_002_020_001, "入住单-客人关联记录不存在");

    ErrorCode ORDER_GUEST_ID_REQUIRED = new ErrorCode(1_002_020_002, "入住单-客人关联记录ID不能为空");

    ErrorCode ORDER_GUEST_IDS_REQUIRED = new ErrorCode(1_002_020_003, "入住单-客人关联记录ID列表不能为空");

    ErrorCode ORDER_GUEST_PARAM_REQUIRED = new ErrorCode(1_002_020_004, "入住单-客人关联参数不能为空");

    // =====================================================================================
    // 021 消息模块 1_002_021_xxx
    // =====================================================================================

    ErrorCode MESSAGE_NOT_EXISTS = new ErrorCode(1_002_021_001, "消息不存在");

    ErrorCode MESSAGE_ID_REQUIRED = new ErrorCode(1_002_021_002, "消息ID不能为空");

    ErrorCode MESSAGE_IDS_REQUIRED = new ErrorCode(1_002_021_003, "消息ID列表不能为空");

    ErrorCode MESSAGE_PARAM_REQUIRED = new ErrorCode(1_002_021_004, "消息参数不能为空");

    ErrorCode MESSAGE_PAGE_NO_INVALID = new ErrorCode(1_002_021_005, "分页页码必须大于0");

    ErrorCode MESSAGE_PAGE_SIZE_INVALID = new ErrorCode(1_002_021_006, "分页条数必须大于0");

    // =====================================================================================
    // 022 房间打扫记录模块 1_002_022_xxx
    // =====================================================================================

    ErrorCode ROOM_CLEAN_NOT_EXISTS = new ErrorCode(1_002_022_001, "房间打扫记录不存在");

    ErrorCode ROOM_CLEAN_ID_REQUIRED = new ErrorCode(1_002_022_002, "房间打扫记录ID不能为空");

    ErrorCode ROOM_CLEAN_IDS_REQUIRED = new ErrorCode(1_002_022_003, "房间打扫记录ID列表不能为空");

    ErrorCode ROOM_CLEAN_PARAM_REQUIRED = new ErrorCode(1_002_022_004, "房间打扫记录参数不能为空");

    ErrorCode ROOM_CLEAN_PAGE_NO_INVALID = new ErrorCode(1_002_022_005, "分页页码必须大于0");

    ErrorCode ROOM_CLEAN_PAGE_SIZE_INVALID = new ErrorCode(1_002_022_006, "分页条数必须大于0");

    // =====================================================================================
    // 023 入住人 / 客人模块 1_002_023_xxx
    // =====================================================================================

    ErrorCode GUESTS_NOT_EXISTS = new ErrorCode(1_002_023_001, "入住人（客人）不存在");

    ErrorCode GUESTS_ID_REQUIRED = new ErrorCode(1_002_023_002, "入住人（客人）ID不能为空");

    ErrorCode GUESTS_IDS_REQUIRED = new ErrorCode(1_002_023_003, "入住人（客人）ID列表不能为空");

    ErrorCode GUESTS_PARAM_REQUIRED = new ErrorCode(1_002_023_004, "入住人（客人）参数不能为空");

    ErrorCode GUESTS_PAGE_NO_INVALID = new ErrorCode(1_002_023_005, "分页页码必须大于0");

    ErrorCode GUESTS_PAGE_SIZE_INVALID = new ErrorCode(1_002_023_006, "分页条数必须大于0");

    // =====================================================================================
    // 024 送物聊天记录模块 1_002_024_xxx
    // =====================================================================================

    ErrorCode CHAT_RECORD_NOT_EXISTS = new ErrorCode(1_002_024_001, "送物聊天记录不存在");

    ErrorCode CHAT_RECORD_ID_REQUIRED = new ErrorCode(1_002_024_002, "送物聊天记录ID不能为空");

    ErrorCode CHAT_RECORD_IDS_REQUIRED = new ErrorCode(1_002_024_003, "送物聊天记录ID列表不能为空");

    ErrorCode CHAT_RECORD_PARAM_REQUIRED = new ErrorCode(1_002_024_004, "送物聊天记录参数不能为空");

    ErrorCode CHAT_RECORD_PAGE_NO_INVALID = new ErrorCode(1_002_024_005, "分页页码必须大于0");

    ErrorCode CHAT_RECORD_PAGE_SIZE_INVALID = new ErrorCode(1_002_024_006, "分页条数必须大于0");

    ErrorCode CHAT_RECORD_HOTEL_ID_REQUIRED = new ErrorCode(1_002_024_007, "酒店ID不能为空");

    ErrorCode CHAT_RECORD_PHONE_REQUIRED = new ErrorCode(1_002_024_008, "手机号不能为空");

    ErrorCode CHAT_RECORD_TEXT_REQUIRED = new ErrorCode(1_002_024_009, "消息内容不能为空");

    ErrorCode CHAT_RECORD_FILE_URL_REQUIRED = new ErrorCode(1_002_024_010, "文件地址不能为空");

    ErrorCode CHAT_RECORD_TYPE_REQUIRED = new ErrorCode(1_002_024_011, "消息发送方类型不能为空");

    ErrorCode CHAT_RECORD_MESSAGE_TYPE_REQUIRED = new ErrorCode(1_002_024_012, "消息类型不能为空");

    ErrorCode CHAT_RECORD_CREATE_FAILED = new ErrorCode(1_002_024_013, "聊天记录创建失败");

    ErrorCode CHAT_RECORD_STATUS_REQUIRED = new ErrorCode(1_002_024_014, "消息状态不能为空");

    ErrorCode CHAT_RECORD_HOTEL_ID_RESOLVE_FAILED = new ErrorCode(1_002_024_015, "无法解析酒店ID");

    ErrorCode CHAT_RECORD_PHONE_OR_ORDER_REQUIRED = new ErrorCode(1_002_024_016, "手机号或订单ID至少传一个");

    ErrorCode CHAT_RECORD_BATCH_PARAM_INVALID = new ErrorCode(1_002_024_017, "批量参数不合法");

    ErrorCode CHAT_RECORD_RELATION_INVALID = new ErrorCode(1_002_024_018, "聊天记录与当前订单或工单不匹配");

    ErrorCode CHAT_RECORD_UPDATE_FAILED = new ErrorCode(1_002_024_019, "聊天记录更新失败");

    ErrorCode CHAT_QUICK_IMAGE_NOT_EXISTS = new ErrorCode(1_002_024_020, "酒店快捷图片不存在");

    ErrorCode CHAT_QUICK_IMAGE_ID_REQUIRED = new ErrorCode(1_002_024_021, "快捷图片ID不能为空");

    ErrorCode CHAT_QUICK_IMAGE_NAME_REQUIRED = new ErrorCode(1_002_024_022, "快捷图片名称不能为空");

    ErrorCode CHAT_QUICK_IMAGE_TYPE_REQUIRED = new ErrorCode(1_002_024_023, "快捷图片类型不能为空");

    ErrorCode CHAT_QUICK_IMAGE_URL_REQUIRED = new ErrorCode(1_002_024_024, "快捷图片地址不能为空");

    ErrorCode CHAT_QUICK_IMAGE_NAME_EXISTS = new ErrorCode(1_002_024_025, "当前酒店下快捷图片名称已存在，请勿重复添加");

    ErrorCode CHAT_QUICK_IMAGE_DISABLED = new ErrorCode(1_002_024_026, "快捷图片已停用，不能发送");

    ErrorCode CARD_RECORD_ID_REQUIRED = new ErrorCode(1_002_025_002, "酒店制卡记录ID不能为空");

    ErrorCode CARD_RECORD_IDS_REQUIRED = new ErrorCode(1_002_025_003, "酒店制卡记录ID列表不能为空");

    ErrorCode CARD_RECORD_PARAM_REQUIRED = new ErrorCode(1_002_025_004, "制卡参数不能为空");

    ErrorCode CARD_RECORD_HOTEL_ID_REQUIRED = new ErrorCode(1_002_025_005, "酒店ID不能为空");

    ErrorCode CARD_RECORD_CARD_TYPE_REQUIRED = new ErrorCode(1_002_025_006, "卡类型不能为空");

    ErrorCode CARD_RECORD_CARD_NUMBER_REQUIRED = new ErrorCode(1_002_025_007, "卡号没有读取到，请把卡片放到发卡器上");

    ErrorCode CARD_RECORD_VALID_TIME_REQUIRED = new ErrorCode(1_002_025_008, "卡片有效时间不能为空");

    ErrorCode CARD_RECORD_PERMISSION_REQUIRED = new ErrorCode(1_002_025_009, "卡片权限不能为空");

    ErrorCode CARD_RECORD_STORE_NOT_EXISTS = new ErrorCode(1_002_025_010, "酒店配置有误");

    ErrorCode CARD_RECORD_STORE_CODE_EMPTY = new ErrorCode(1_002_025_011, "酒店编码不能为空，请先维护酒店编码");

    ErrorCode CARD_RECORD_VALID_TIME_FORMAT_ERROR = new ErrorCode(1_002_025_012,
            "卡片有效时间格式错误，正确格式为 yyyy-MM-dd HH:mm:ss");

    ErrorCode CARD_RECORD_VALID_TIME_EXPIRED = new ErrorCode(1_002_025_051, "卡片有效期必须晚于当前北京时间");
    ErrorCode CARD_RECORD_LOG_SECTOR_RESERVED = new ErrorCode(1_002_025_052, "第6扇区用于门锁日志，请核对门店制卡扇区配置");

    ErrorCode CARD_RECORD_UNSUPPORTED_CARD_TYPE = new ErrorCode(1_002_025_013, "暂不支持该卡类型");

    ErrorCode CARD_RECORD_FLOOR_REQUIRED = new ErrorCode(1_002_025_014, "制作楼层卡时，楼层不能为空");

    ErrorCode CARD_RECORD_BUILD_REQUIRED = new ErrorCode(1_002_025_015, "制作楼栋卡时，楼栋不能为空");

    ErrorCode CARD_RECORD_FLOOR_FORMAT_ERROR = new ErrorCode(1_002_025_016, "楼层参数格式错误，正确格式为 buildId-floorId，例如 1-29");

    ErrorCode CARD_RECORD_BUILD_NOT_EXISTS = new ErrorCode(1_002_025_017, "楼栋不存在");

    ErrorCode CARD_RECORD_FLOOR_NOT_EXISTS = new ErrorCode(1_002_025_018, "楼层不存在");

    ErrorCode CARD_RECORD_FLOOR_ONLY_ONE_BUILD = new ErrorCode(1_002_025_019, "只能制作单栋楼层卡");

    ErrorCode CARD_RECORD_PERMISSION_INVALID = new ErrorCode(1_002_025_020, "卡片权限不正确，只支持普通卡或应急卡");

    ErrorCode CARD_RECORD_COMMAND_LENGTH_ERROR = new ErrorCode(1_002_025_021, "参数错误，请检查指令长度");

    ErrorCode CARD_RECORD_BASE_ID_UPDATE_FAILED = new ErrorCode(1_002_025_022, "酒店制卡基准ID更新失败");

    ErrorCode CARD_RECORD_SAVE_FAILED = new ErrorCode(1_002_025_023, "制卡记录保存失败");

    ErrorCode CARD_RECORD_COMMAND_GENERATE_FAILED = new ErrorCode(1_002_025_025, "制卡指令生成失败");

    ErrorCode WRITE_CARD_REQ_REQUIRED = new ErrorCode(1_002_025_002, "写卡器信息不能为空");

    ErrorCode WRITE_CARD_ID_REQUIRED = new ErrorCode(1_002_026_001, "写卡器ID不能为空");

    ErrorCode PRODUCTION_CARD_HOTEL_ID_REQUIRED = new ErrorCode(1_002_028_001, "酒店ID不能为空");
    ErrorCode PRODUCTION_CARD_ROOM_ID_REQUIRED = new ErrorCode(1_002_028_002, "房间ID不能为空");
    ErrorCode PRODUCTION_CARD_ORDER_ID_REQUIRED = new ErrorCode(1_002_028_003, "入住单ID不能为空");
    ErrorCode PRODUCTION_CARD_CARD_TYPE_REQUIRED = new ErrorCode(1_002_028_004, "卡类型不能为空");
    ErrorCode PRODUCTION_CARD_BASE_ID_REQUIRED = new ErrorCode(1_002_028_005, "baseId参数不能为空");

    ErrorCode PRODUCTION_CARD_ORDER_NOT_EXISTS = new ErrorCode(1_002_028_006, "订单ID不存在，不能制卡");
    ErrorCode PRODUCTION_CARD_ROOM_NOT_EXISTS = new ErrorCode(1_002_028_007, "房间不存在，不能制卡");
    ErrorCode PRODUCTION_CARD_STORE_NOT_EXISTS = new ErrorCode(1_002_028_008, "酒店不存在，不能制卡");
    ErrorCode PRODUCTION_CARD_ROOM_DEVICE_EMPTY = new ErrorCode(1_002_028_009, "房间未绑定门锁设备，不能制卡");
    ErrorCode PRODUCTION_CARD_STORE_CODE_EMPTY = new ErrorCode(1_002_028_010, "酒店编码为空，不能制卡");
    ErrorCode PRODUCTION_CARD_LIVE_OUT_TIME_EMPTY = new ErrorCode(1_002_028_011, "订单离店时间为空，不能制卡");
    ErrorCode PRODUCTION_CARD_CMD_BUILD_ERROR = new ErrorCode(1_002_028_012, "发卡指令生成失败");
    ErrorCode PRODUCTION_CARD_STORE_ROOM_NOT_MATCH = new ErrorCode(1_002_028_013, "申请房间不匹配");
    ErrorCode PRODUCTION_CARD_STORE_NOT_MATCH = new ErrorCode(1_002_028_013, "申请门店不匹配");

    ErrorCode WRITE_CARD_VALID_TIME_REQUIRED = new ErrorCode(1_002_026_001, "制卡有效期不能为空");

    ErrorCode CARD_NUMBER_REQUIRED = new ErrorCode(1_002_014_001, "卡号不能为空");

    ErrorCode BUILD_NOT_BELONG_STORE = new ErrorCode(1_020_002_002, "楼栋不属于当前门店");

    ErrorCode FLOOR_NOT_BELONG_STORE = new ErrorCode(1_020_003_002, "楼层不属于当前门店");
    ErrorCode FLOOR_DUPLICATE = new ErrorCode(1_020_003_003, "当前楼栋下已存在相同楼层号");
    ErrorCode FLOOR_BATCH_RANGE_ERROR = new ErrorCode(1_020_003_004, "批量添加楼层范围不正确");
    ErrorCode FLOOR_BATCH_TOO_MANY = new ErrorCode(1_020_003_005, "一次最多批量添加 200 个楼层");

    ErrorCode FLOOR_BATCH_DUPLICATE = new ErrorCode(1_020_003_006, "批量添加失败，部分楼层已存在：{}");

    ErrorCode FLOOR_BATCH_NOTHING_TO_ADD = new ErrorCode(1_020_003_007, "批量添加失败，没有可添加的楼层，{}");

    ErrorCode FLOOR_BIT_NUMBER_RANGE_ERROR = new ErrorCode(1_020_003_008, "楼层映射编号必须是 1~16 的数字，例如 01、02、16");
    ErrorCode FLOOR_BIT_NUMBER_DUPLICATE = new ErrorCode(1_020_003_009, "当前楼栋下楼层映射编号已存在，请使用 01~16 中未占用的编号");
    ErrorCode FLOOR_BIT_NUMBER_NOT_AVAILABLE = new ErrorCode(1_020_003_010, "当前楼栋下 1~16 的楼层映射编号已用完，不能再新增楼层");

    ErrorCode FLOOR_BUILD_ID_REQUIRED = new ErrorCode(1_020_003_011, "请选择所属楼栋");

    ErrorCode FLOOR_HAS_RELATED_ROOM = new ErrorCode(1_003_003_003, "当前楼层下已存在房间，不能删除");

    ErrorCode ROOM_SAVE_REQ_REQUIRED = new ErrorCode(1_020_004_001, "房间参数不能为空");
    ErrorCode ROOM_UPDATE_REQ_REQUIRED = new ErrorCode(1_020_004_002, "房间更新参数不能为空");
    ErrorCode ROOM_BATCH_REQ_REQUIRED = new ErrorCode(1_020_004_003, "批量新增房间参数不能为空");
    ErrorCode ROOM_PAGE_REQ_REQUIRED = new ErrorCode(1_020_004_004, "分页查询参数不能为空");
    ErrorCode ROOM_EXPORT_REQ_REQUIRED = new ErrorCode(1_020_004_005, "导出查询参数不能为空");

    ErrorCode ROOM_STORE_ID_REQUIRED = new ErrorCode(1_020_004_006, "门店ID不能为空，请先在顶部选择门店");

    ErrorCode ROOM_BUILD_ID_REQUIRED = new ErrorCode(1_020_004_008, "请选择所属楼栋");
    ErrorCode ROOM_BUILD_NOT_BELONG_STORE = new ErrorCode(1_020_004_009, "所属楼栋不存在，或不属于当前门店");

    ErrorCode ROOM_FLOOR_ID_REQUIRED = new ErrorCode(1_020_004_010, "请选择所属楼层");
    ErrorCode ROOM_FLOOR_NOT_BELONG_STORE_BUILD = new ErrorCode(1_020_004_011, "所属楼层不存在，或不属于当前门店/楼栋");

    ErrorCode ROOM_TYPE_ID_REQUIRED = new ErrorCode(1_020_004_012, "请选择房间类型");
    ErrorCode ROOM_TYPE_NOT_BELONG_STORE = new ErrorCode(1_020_004_013, "房间类型不存在，或不属于当前门店");

    ErrorCode ROOM_ID_REQUIRED = new ErrorCode(1_020_004_014, "房间ID不能为空");
    ErrorCode ROOM_NOT_BELONG_STORE = new ErrorCode(1_020_004_015, "房间不存在，或不属于当前门店");

    ErrorCode ROOM_UPDATE_FAILED_NOT_BELONG_STORE = new ErrorCode(1_020_004_016, "修改失败，房间不存在或不属于当前门店");
    ErrorCode ROOM_DELETE_FAILED_NOT_BELONG_STORE = new ErrorCode(1_020_004_017, "删除失败，房间不存在或不属于当前门店");

    ErrorCode ROOM_NUM_REQUIRED = new ErrorCode(1_020_004_018, "房间号不能为空");
    ErrorCode ROOM_NUM_DIGITS_ONLY = new ErrorCode(1_020_004_073, "房间号只能输入数字0-9");
    ErrorCode ROOM_IMPORT_NUM_DIGITS_ONLY = new ErrorCode(1_020_004_074, "第{}行导入失败：房间号只能输入数字0-9");
    ErrorCode ROOM_BATCH_PREFIX_SUFFIX_DIGITS_ONLY = new ErrorCode(1_020_004_075, "房间号前缀和后缀只能输入数字0-9");
    ErrorCode ROOM_NICK_NUM_REQUIRED = new ErrorCode(1_020_004_019, "房间别名不能为空");
    ErrorCode ROOM_NUM_TOO_LONG = new ErrorCode(1_020_004_020, "房间号长度不能超过50个字符");
    ErrorCode ROOM_NICK_NUM_TOO_LONG = new ErrorCode(1_020_004_021, "房间别名长度不能超过50个字符");
    ErrorCode ROOM_DEVICE_ID_TOO_LONG = new ErrorCode(1_020_004_022, "门锁ID长度不能超过100个字符");
    ErrorCode ROOM_REMARK_TOO_LONG = new ErrorCode(1_020_004_023, "备注长度不能超过500个字符");

    ErrorCode ROOM_BATCH_START_NUM_REQUIRED = new ErrorCode(1_020_004_027, "请输入起始序号");
    ErrorCode ROOM_BATCH_END_NUM_REQUIRED = new ErrorCode(1_020_004_028, "请输入结束序号");
    ErrorCode ROOM_BATCH_NUM_MUST_GT_ZERO = new ErrorCode(1_020_004_029, "房间序号必须大于0");
    ErrorCode ROOM_BATCH_START_GT_END = new ErrorCode(1_020_004_030, "起始序号不能大于结束序号");
    ErrorCode ROOM_BATCH_OVER_LIMIT = new ErrorCode(1_020_004_031, "单次批量新增房间数量不能超过1000");
    ErrorCode ROOM_BATCH_PREFIX_TOO_LONG = new ErrorCode(1_020_004_032, "房间号前缀长度不能超过20个字符");
    ErrorCode ROOM_BATCH_SUFFIX_TOO_LONG = new ErrorCode(1_020_004_033, "房间号后缀长度不能超过20个字符");

    ErrorCode ROOM_BATCH_DUPLICATE_NUM = new ErrorCode(1_020_004_034, "批量添加数据中房间号重复：{}");
    ErrorCode ROOM_BATCH_DUPLICATE_NICK_NUM = new ErrorCode(1_020_004_035, "批量添加数据中房间别名重复：{}");
    ErrorCode ROOM_BATCH_NUM_EXISTS_WITH_DETAIL = new ErrorCode(1_020_004_036, "房间号已存在：{}，门店：{}，楼栋：{}，楼层：{}");
    ErrorCode ROOM_BATCH_NICK_NUM_EXISTS_WITH_DETAIL = new ErrorCode(1_020_004_037, "房间别名已存在：{}，门店：{}，楼栋：{}，楼层：{}");
    ErrorCode ROOM_BATCH_SAVE_FAILED = new ErrorCode(1_020_004_038, "批量新增房间失败");

    ErrorCode ROOM_BATCH_DELETE_INVALID_IDS = new ErrorCode(1_020_004_039, "批量删除失败：存在房间不存在、已删除，或不属于当前门店");
    ErrorCode ROOM_BATCH_DELETE_EMPTY_RESULT = new ErrorCode(1_020_004_040, "批量删除失败：没有任何房间被删除");
    ErrorCode ROOM_HAS_ACTIVE_ORDER = new ErrorCode(1_020_004_041, "当前房间存在有效入住单，不能删除");
    ErrorCode ROOM_BATCH_HAS_ACTIVE_ORDER = new ErrorCode(1_020_004_042, "批量删除失败：存在有效入住中的房间，不能删除");

    ErrorCode ROOM_CHECK_IN_REQ_REQUIRED = new ErrorCode(1_020_004_043, "入住参数不能为空");
    ErrorCode ROOM_LIVE_IN_TIME_REQUIRED = new ErrorCode(1_020_004_044, "入住时间不能为空");
    ErrorCode ROOM_GUEST_NAME_REQUIRED = new ErrorCode(1_020_004_045, "入住人姓名不能为空");
    ErrorCode ROOM_GUEST_PHONE_REQUIRED = new ErrorCode(1_020_004_046, "入住人手机号不能为空");
    ErrorCode ROOM_DISABLED_CANNOT_CHECK_IN = new ErrorCode(1_020_004_047, "当前房间未启用，不能办理入住");
    ErrorCode ROOM_ACTIVE_ORDER_EXISTS = new ErrorCode(1_020_004_048, "当前房间已存在有效入住单，不能重复入住");

    ErrorCode ROOM_IMPORT_EMPTY = new ErrorCode(1_020_004_049, "导入房间数据不能为空");
    ErrorCode ROOM_IMPORT_ROW_EMPTY = new ErrorCode(1_020_004_050, "第{}行导入失败：数据为空");
    ErrorCode ROOM_IMPORT_BUILD_NAME_REQUIRED = new ErrorCode(1_020_004_051, "第{}行导入失败：所属楼栋不能为空");
    ErrorCode ROOM_IMPORT_FLOOR_NAME_REQUIRED = new ErrorCode(1_020_004_052, "第{}行导入失败：所属楼层不能为空");
    ErrorCode ROOM_IMPORT_TYPE_NAME_REQUIRED = new ErrorCode(1_020_004_053, "第{}行导入失败：房间类型不能为空");
    ErrorCode ROOM_IMPORT_NUM_REQUIRED = new ErrorCode(1_020_004_054, "第{}行导入失败：房间号不能为空");
    ErrorCode ROOM_IMPORT_NICK_NUM_REQUIRED = new ErrorCode(1_020_004_055, "第{}行导入失败：房间别名不能为空");
    ErrorCode ROOM_IMPORT_NUM_TOO_LONG = new ErrorCode(1_020_004_056, "第{}行导入失败：房间号长度不能超过50个字符");
    ErrorCode ROOM_IMPORT_NICK_NUM_TOO_LONG = new ErrorCode(1_020_004_057, "第{}行导入失败：房间别名长度不能超过50个字符");
    ErrorCode ROOM_IMPORT_DEVICE_ID_TOO_LONG = new ErrorCode(1_020_004_058, "第{}行导入失败：门锁ID长度不能超过100个字符");

    ErrorCode ROOM_IMPORT_STORE_NAME_NOT_MATCH = new ErrorCode(1_020_004_059, "第{}行导入失败：Excel门店名称【{}】与当前选择门店【{}】不一致");
    ErrorCode ROOM_IMPORT_STORE_NAME_REQUIRED = new ErrorCode(1_020_004_060, "第{}行导入失败：门店名称不能为空");
    ErrorCode ROOM_IMPORT_STORE_NOT_EXISTS = new ErrorCode(1_020_004_061, "第{}行导入失败：门店【{}】不存在");

    ErrorCode ROOM_IMPORT_BUILD_ID_REQUIRED = new ErrorCode(1_020_004_062, "第{}行导入失败：楼栋ID不能为空");
    ErrorCode ROOM_IMPORT_BUILD_NOT_EXISTS = new ErrorCode(1_020_004_063, "第{}行导入失败：楼栋【{}】不存在，或不属于当前门店");
    ErrorCode ROOM_IMPORT_FLOOR_NOT_EXISTS = new ErrorCode(1_020_004_064, "第{}行导入失败：楼层【{}】不存在，或不属于当前门店/楼栋");
    ErrorCode ROOM_IMPORT_TYPE_NOT_EXISTS = new ErrorCode(1_020_004_065, "第{}行导入失败：房型【{}】不存在，或不属于当前门店");

    ErrorCode ROOM_IMPORT_EXCEL_NUM_DUPLICATE = new ErrorCode(1_020_004_066, "第{}行导入失败：Excel 中房间号重复【{}】");
    ErrorCode ROOM_IMPORT_EXCEL_NICK_NUM_DUPLICATE = new ErrorCode(1_020_004_067, "第{}行导入失败：Excel 中房间别名重复【{}】");
    ErrorCode ROOM_IMPORT_EXCEL_DEVICE_ID_DUPLICATE = new ErrorCode(1_020_004_068, "第{}行导入失败：Excel 中绑定设备ID重复【{}】");
    ErrorCode ROOM_IMPORT_NUM_EXISTS = new ErrorCode(1_020_004_069, "第{}行导入失败：房间号【{}】已存在");

    ErrorCode ROOM_DELETE_ID_OR_STORE_ID_REQUIRED = new ErrorCode(1_020_004_070, "房间ID或门店ID不能为空");
    ErrorCode ROOM_HAS_BOUND_DEVICE = new ErrorCode(1_020_004_071, "当前房间已绑定设备或存在网关子设备拓扑，请先解绑全部设备后再删除");
    ErrorCode ROOM_BATCH_HAS_BOUND_DEVICE = new ErrorCode(1_020_004_072, "批量删除失败：房间【{}】仍绑定设备或存在网关子设备拓扑，请先解绑全部设备");

    ErrorCode WRITE_CARD_STORE_ID_REQUIRED = new ErrorCode(1_020_009_001, "请选择门店");

    ErrorCode WRITE_CARD_DEVICE_MAC_BOUND_OTHER_STORE = new ErrorCode(1_020_009_010,
            "该写卡器已绑定其它门店，不能重复添加，deviceMac：{}，已绑定门店ID：{}");

    ErrorCode WRITE_CARD_DEVICE_MAC_DUPLICATE_GLOBAL = new ErrorCode(1_020_009_011,
            "写卡器 MAC 存在全局重复脏数据，请先清理后再操作，deviceMac：{}");

    ErrorCode WRITE_CARD_DEVICE_MAC_ALREADY_BIND_OTHER_STORE = new ErrorCode(1_020_006_004, "当前写卡器已绑定其它门店，不能重复添加");

    ErrorCode WRITE_CARD_DEVICE_MAC_DUPLICATE_DIRTY = new ErrorCode(1_020_006_005, "当前写卡器设备MAC存在多条重复数据，请先清理脏数据");

    ErrorCode WRITE_CARD_STORE_ID_DIRTY = new ErrorCode(1_020_006_006, "当前写卡器门店数据异常，请先修复写卡器所属门店");

    ErrorCode WRITE_CARD_NOT_BELONG_STORE = new ErrorCode(1_020_006_008, "当前写卡器不属于当前门店，禁止操作");

    ErrorCode WRITE_CARD_DEVICE_MAC_ALREADY_EXISTS = new ErrorCode(1_020_006_009, "发卡器 MAC 已存在，请勿重复添加");

    ErrorCode OPERATION_LOG_PAGE_REQ_REQUIRED = new ErrorCode(1_020_010_001, "操作日志分页请求参数不能为空");

    ErrorCode OPERATION_LOG_STORE_ID_REQUIRED = new ErrorCode(1_020_010_002, "请选择门店后再查询操作日志");

    ErrorCode ROOM_TYPE_REQ_REQUIRED = new ErrorCode(1_020_020_002, "房型请求参数不能为空");

    ErrorCode ROOM_TYPE_NAME_REQUIRED = new ErrorCode(1_020_020_004, "房型名称不能为空");

    ErrorCode ROOM_TYPE_CODE_REQUIRED = new ErrorCode(1_020_020_005, "房型编码不能为空");

    ErrorCode ROOM_TYPE_NAME_DUPLICATE = new ErrorCode(1_020_020_006, "当前门店下已存在相同房型名称");

    ErrorCode ROOM_TYPE_CODE_DUPLICATE = new ErrorCode(1_020_020_007, "当前门店下已存在相同房型编码");

    ErrorCode ROOM_TYPE_HAS_RELATED_ROOM = new ErrorCode(1_020_020_011, "当前房型下已存在关联房间，不允许删除");

    ErrorCode ROOM_CREATE_REQ_REQUIRED = new ErrorCode(1_003_006_001, "创建房间参数不能为空");

    ErrorCode ROOM_CHECK_OUT_TIME_MUST_AFTER_CHECK_IN_TIME = new ErrorCode(1_004_006_006, "退房时间必须大于入住时间");

    ErrorCode ROOM_CHECK_IN_NAME_REQUIRED = new ErrorCode(1_004_006_007, "入住人姓名不能为空");

    ErrorCode ROOM_CHECK_IN_PHONE_REQUIRED = new ErrorCode(1_004_006_008, "入住人手机号不能为空");

    ErrorCode ROOM_CHECK_IN_ID_NUMBER_REQUIRED = new ErrorCode(1_004_006_009, "入住人身份证号不能为空");

    ErrorCode OPERATION_LOG_REQ_REQUIRED = new ErrorCode(1_004_007_001, "操作日志请求参数不能为空");

    ErrorCode OPERATION_LOG_ORDER_ID_REQUIRED = new ErrorCode(1_004_007_003, "操作日志关联订单不能为空");

    ErrorCode ROOM_BATCH_CREATE_REQ_REQUIRED = new ErrorCode(1_020_300_001, "批量创建房间请求参数不能为空");
    ErrorCode ROOM_BATCH_CREATE_FAILED = new ErrorCode(1_020_300_002, "批量创建房间失败");

    ErrorCode BUILD_ID_REQUIRED = new ErrorCode(1_020_300_003, "请选择所属楼栋");
    ErrorCode FLOOR_ID_REQUIRED = new ErrorCode(1_020_300_004, "请选择所属楼层");

    ErrorCode ROOM_BATCH_START_NUM_INVALID = new ErrorCode(1_020_300_008, "开始房号必须大于 0");
    ErrorCode ROOM_BATCH_END_NUM_INVALID = new ErrorCode(1_020_300_009, "结束房号必须大于 0");
    ErrorCode ROOM_BATCH_NUM_RANGE_INVALID = new ErrorCode(1_020_300_010, "结束房号不能小于开始房号");
    ErrorCode ROOM_BATCH_NUM_TOO_MANY = new ErrorCode(1_020_300_011, "单次批量创建房间数量不能超过 500 个");

    ErrorCode FLOOR_NOT_BELONG_BUILD = new ErrorCode(1_020_300_012, "当前楼层不属于所选楼栋");

    ErrorCode ROOM_FLOOR_STORE_NOT_MATCH = new ErrorCode(1_020_400_005, "楼层不属于当前门店");

    ErrorCode ROOM_STATUS_INVALID = new ErrorCode(1_003_006_022, "房间状态只能为0或1");

    // ========== 房间相关 1-003-006-000 ==========

    ErrorCode ROOM_IS_LIVING = new ErrorCode(1_003_006_003, "房间正在入住中，不能删除");

    ErrorCode ROOM_NUM_DUPLICATE = new ErrorCode(1_003_006_010, "房间号已存在");
    ErrorCode ROOM_NICK_NUM_DUPLICATE = new ErrorCode(1_003_006_011, "房间别名已存在");
    ErrorCode ROOM_DEVICE_ID_DUPLICATE = new ErrorCode(1_003_001_014, "当前设备ID已被其它房间使用，请更换设备ID");

    ErrorCode ROOM_BATCH_NOTHING_TO_ADD = new ErrorCode(1_038_001_005, "批量添加失败，没有可添加的房间");

    ErrorCode ROOM_BATCH_NUM_DUPLICATE = new ErrorCode(1_038_001_006, "批量添加数据中房间号重复：{}");
    ErrorCode ROOM_BATCH_NICK_NUM_DUPLICATE = new ErrorCode(1_038_001_007, "批量添加数据中房间别名重复：{}");

    ErrorCode ROOM_BATCH_EXCLUDE_NUM_INVALID = new ErrorCode(1_038_001_008, "排除的房间号不合法，必须在开始房号和结束房号范围内");

    ErrorCode ROOM_DEVICE_ID_REQUIRED = new ErrorCode(1_023_006_100, "设备ID不能为空");
    ErrorCode ROOM_DEVICE_ID_ALREADY_BIND = new ErrorCode(1_023_006_101, "该设备已经绑定到【{}】，不能重复绑定");
    ErrorCode ROOM_DEVICE_ALREADY_BIND_NO_PERMISSION = new ErrorCode(1_023_006_102, "该门锁已经绑定");
    ErrorCode ROOM_STORE_PERMISSION_DENIED = new ErrorCode(1_023_006_103, "当前账号没有该门店权限");

    // ========== 网关门店绑定相关 1_020_030_xxx ==========

    ErrorCode GATEWAY_BIND_PARAM_ERROR = new ErrorCode(1_020_030_001, "网关绑定参数不能为空");

    ErrorCode GATEWAY_SUBTYPE_NOT_SUPPORTED = new ErrorCode(1_020_030_002, "不支持的网关子类型：{}");

    ErrorCode GATEWAY_ALREADY_BOUND = new ErrorCode(1_020_030_003, "该网关设备已绑定到其他位置，请勿重复绑定");

    ErrorCode GATEWAY_UNBIND_PARAM_ERROR = new ErrorCode(1_020_030_004, "网关解绑参数不能为空");

    ErrorCode GATEWAY_BIND_NOT_FOUND = new ErrorCode(1_020_030_005, "网关绑定记录不存在");

    ErrorCode GATEWAY_UNBIND_ROOM_ERROR = new ErrorCode(1_020_030_006, "该网关绑定在房间上，请使用房间解绑接口");

    ErrorCode GATEWAY_POSITION_INDEX_NEEDS_UPGRADE = new ErrorCode(1_020_030_007,
            "位置网关数据库唯一索引尚未升级，请联系管理员执行位置网关索引迁移脚本");

    ErrorCode LIVE_ORDER_REQ_REQUIRED = new ErrorCode(1020000001, "入住单请求参数不能为空");

    ErrorCode LIVE_ORDER_STORE_ID_REQUIRED = new ErrorCode(1020000003, "请选择门店后再操作入住单");

    ErrorCode LIVE_ORDER_STATUS_NOT_LIVING = new ErrorCode(1020000006, "当前入住单不是入住中状态，不能执行该操作");

    ErrorCode LIVE_ORDER_ALREADY_CHECKOUT = new ErrorCode(1020000007, "入住单已退房，不能执行该操作");
    ErrorCode LIVE_ORDER_CREATE_FAILED = new ErrorCode(1020000008, "入住单创建失败");
    ErrorCode LIVE_ORDER_UPDATE_FAILED = new ErrorCode(1020000009, "入住单更新失败");

    ErrorCode LIVE_ORDER_DELETE_FAILED = new ErrorCode(1020000010, "入住单删除失败");

    ErrorCode LIVE_ORDER_GUEST_REQ_REQUIRED = new ErrorCode(1020001001, "入住人请求参数不能为空");
    ErrorCode LIVE_ORDER_GUEST_NAME_REQUIRED = new ErrorCode(1020001004, "入住人姓名不能为空");

    ErrorCode LIVE_ORDER_GUEST_PHONE_REQUIRED = new ErrorCode(1020001005, "入住人手机号不能为空");

    ErrorCode LIVE_ORDER_GUEST_PHONE_DUPLICATE = new ErrorCode(1020001006, "当前入住单下该手机号已存在，请勿重复添加");

    ErrorCode LIVE_ORDER_GUEST_ID_NUMBER_DUPLICATE = new ErrorCode(1020001007, "当前入住单下该身份证号已存在，请勿重复添加");

    ErrorCode LIVE_ORDER_GUEST_STORE_ID_REQUIRED = new ErrorCode(1020001008, "请选择门店后再操作入住人");

    ErrorCode LIVE_ORDER_GUEST_STORE_NOT_MATCH = new ErrorCode(1020001009, "入住人不属于当前门店");

    ErrorCode LIVE_ORDER_MAIN_GUEST_DUPLICATE = new ErrorCode(1020001010, "当前入住单已存在主入住人，不能重复设置");

    ErrorCode LIVE_ORDER_MAIN_GUEST_CANNOT_DELETE = new ErrorCode(1020001011, "主入住人不能直接删除");

    ErrorCode LIVE_ORDER_GUEST_CREATE_FAILED = new ErrorCode(1020001012, "入住人新增失败");

    ErrorCode LIVE_ORDER_GUEST_UPDATE_FAILED = new ErrorCode(1020001013, "入住人更新失败");

    ErrorCode LIVE_ORDER_GUEST_DELETE_FAILED = new ErrorCode(1020001014, "入住人删除失败");

    ErrorCode LIVE_ORDER_SCAN_ADD_GUEST_FAILED = new ErrorCode(1020001015, "扫码添加同住人失败：{}");

    ErrorCode OPERATION_LOG_TYPE_REQUIRED = new ErrorCode(1020010004, "操作日志类型不能为空");

    ErrorCode OPERATION_LOG_TYPE_INVALID = new ErrorCode(1020010006, "不支持的操作日志类型：{}");

    ErrorCode OPERATION_LOG_DESC_REQUIRED = new ErrorCode(1020010005, "操作日志描述不能为空");
    ErrorCode OPERATION_LOG_STORE_NOT_MATCH = new ErrorCode(1020010007, "操作日志不属于当前门店");

    ErrorCode OPERATION_LOG_CREATE_FAILED = new ErrorCode(1020010008, "操作日志创建失败");

    ErrorCode OPERATION_LOG_QUERY_FAILED = new ErrorCode(1020010009, "操作日志查询失败");

    ErrorCode LIVE_ORDER_NOT_EXISTS_OR_STORE_NOT_MATCH = new ErrorCode(1_016_001_004, "入住单不存在或不属于当前门店");

    ErrorCode LIVE_ORDER_ROOM_NOT_BELONG_STORE = new ErrorCode(1_020_001_005, "房间不存在或不属于当前门店");

    ErrorCode LIVE_ORDER_LIVE_IN_TIME_REQUIRED = new ErrorCode(1_020_001_006, "入住时间不能为空");

    ErrorCode LIVE_ORDER_LIVE_OUT_TIME_REQUIRED = new ErrorCode(1_020_001_007, "退房时间不能为空");

    ErrorCode LIVE_ORDER_LIVE_OUT_TIME_INVALID = new ErrorCode(1_020_001_008, "退房时间不能早于入住时间");

    ErrorCode LIVE_ORDER_ROOM_ID_REQUIRED = new ErrorCode(1_020_000_004, "房间ID不能为空");
    ErrorCode LIVE_ORDER_CONTINUE_STAY_TIME_REQUIRED = new ErrorCode(1_020_000_006, "续住时间不能为空");
    ErrorCode LIVE_ORDER_CONTINUE_STAY_TIME_INVALID = new ErrorCode(1_020_000_007, "续住时间必须大于原退房时间");
    ErrorCode LIVE_ORDER_LIVE_OUT_TIME_EMPTY = new ErrorCode(1_020_000_008, "入住单原退房时间不能为空");
    ErrorCode LIVE_ORDER_STATUS_NOT_ALLOW_CONTINUE_STAY = new ErrorCode(1_020_000_009, "当前入住单状态不允许续住");

    ErrorCode LIVE_ORDER_CHANGE_ROOM_REQ_REQUIRED = new ErrorCode(1_030_300_501, "换房请求参数不能为空");

    ErrorCode GUEST_CREATE_FAILED = new ErrorCode(1_030_301_001, "入住人创建失败");

    ErrorCode GUEST_UPDATE_FAILED = new ErrorCode(1_030_301_002, "入住人更新失败");

    ErrorCode LIVE_ORDER_STATUS_NOT_ALLOW_CHANGE_ROOM = new ErrorCode(1_030_300_505, "当前入住单状态不允许换房");

    ErrorCode ROOM_STATUS_NOT_ALLOW_CHECK_IN = new ErrorCode(1_030_200_501, "当前房间状态不允许入住");

    ErrorCode ROOM_REQ_REQUIRED = new ErrorCode(1_030_200_001, "房间请求参数不能为空");

    ErrorCode ROOM_CLEAN_STATE_REQUIRED = new ErrorCode(1_030_200_005, "清洁状态不能为空");
    ErrorCode ROOM_CLEAN_STATE_INVALID = new ErrorCode(1_030_200_006, "清洁状态不正确");

    ErrorCode ROOM_NOT_CLEAN = new ErrorCode(1_030_200_019, "房间不是干净房，无法办理入住");

    ErrorCode ROOM_NOT_CLEAN_TARGET = new ErrorCode(1_030_200_019, "目标房间尚未清洁，暂不能换入，请选择其他干净房间");

    ErrorCode ROOM_CHANGE_TARGET_PUBLIC_AREA = new ErrorCode(1_030_200_021, "公共区域房间不能换房，请选择正常客房");
    ErrorCode ROOM_CHANGE_TARGET_NOT_EMPTY = new ErrorCode(1_030_200_022, "目标房间不是空房，不能换房");

    ErrorCode CARD_ANALYSIS_REQ_REQUIRED = new ErrorCode(1_030_300_001, "卡片分析请求不能为空");

    ErrorCode CARD_RECORD_STORE_NOT_MATCH = new ErrorCode(1_030_300_005, "该卡片不属于当前门店，无法进行卡片分析");

    ErrorCode WRITE_CARD_CARD_NUMBER_REQUIRED = new ErrorCode(1_030_300_002, "卡号不能为空");

    ErrorCode CARD_RECORD_STORE_ID_REQUIRED = new ErrorCode(1_030_300_001, "请选择门店");

    ErrorCode CARD_RECORD_REQ_REQUIRED = new ErrorCode(1_030_300_002, "制卡参数不能为空");

    ErrorCode CARD_RECORD_FLOOR_NOT_BELONG_BUILD = new ErrorCode(1_030_300_006, "选择的楼层不属于当前楼栋，请重新选择");

    ErrorCode CARD_RECORD_BUILD_CODE_EMPTY = new ErrorCode(1_030_300_007, "楼栋编码为空，请先完善楼栋编码");

    ErrorCode CARD_RECORD_BUILD_CODE_FORMAT_ERROR = new ErrorCode(1_030_300_008, "楼栋编码格式错误，请使用数字编码");

    ErrorCode CARD_RECORD_FLOOR_NUMBER_EMPTY = new ErrorCode(1_030_300_009, "楼层编号为空，请先完善楼层编号");

    ErrorCode CARD_RECORD_FLOOR_NUMBER_FORMAT_ERROR = new ErrorCode(1_030_300_010, "楼层编号格式错误，请使用数字编号");

    ErrorCode PRODUCTION_CARD_CARD_NUMBER_EMPTY = new ErrorCode(1_020_006_001, "卡号不能为空");

    ErrorCode PRODUCTION_CARD_CARD_NUMBER_EMPTY_ERROR = new ErrorCode(1_020_006_002, "卡号为空或者格式错误");

    ErrorCode PRODUCTION_CARD_REQ_EMPTY = new ErrorCode(1_021_010_001, "制房卡请求参数不能为空");

    ErrorCode PRODUCTION_CARD_UPDATE_ROOM_DEVICE_NUMBER_FAILED = new ErrorCode(1_035_020_041, "制房卡失败，更新房间门锁消息号失败");

    ErrorCode PRODUCTION_CARD_ORDER_ROOM_NOT_MATCH = new ErrorCode(1_031_006_025, "制卡失败，订单绑定房间与当前制卡房间不一致");

    ErrorCode PRODUCTION_CARD_LIVE_OUT_TIME_EXPIRED = new ErrorCode(1_031_006_026, "制卡失败，订单离店时间已过期，不能再制房卡");

    ErrorCode PRODUCTION_CARD_DEVICE_NUMBER_INVALID = new ErrorCode(1_031_006_027, "制卡失败，房间门锁消息号格式不合法");

    ErrorCode ROOM_EXTENSION_APPROVE_REQ_REQUIRED = new ErrorCode(1_031_007_001, "完结续房申请失败，请求参数不能为空");

    ErrorCode ROOM_EXTENSION_APPROVE_REQUEST_ID_REQUIRED = new ErrorCode(1_031_007_002, "完结续房申请失败，申请ID不能为空");

    ErrorCode ROOM_EXTENSION_APPROVE_CHAT_ID_REQUIRED = new ErrorCode(1_031_007_003, "完结续房申请失败，消息ID不能为空");

    ErrorCode ROOM_EXTENSION_APPROVE_STORE_ID_REQUIRED = new ErrorCode(1_031_007_004, "完结续房申请失败，门店ID不能为空");

    ErrorCode ROOM_EXTENSION_APPROVE_REQUEST_NOT_EXISTS_OR_STORE_NOT_MATCH = new ErrorCode(1_031_007_005,
            "完结续房申请失败，续房申请不存在或不属于当前门店");

    ErrorCode ROOM_EXTENSION_APPROVE_CHAT_NOT_EXISTS_OR_STORE_NOT_MATCH = new ErrorCode(1_031_007_006,
            "完结续房申请失败，消息不存在或不属于当前门店");

    ErrorCode ROOM_EXTENSION_APPROVE_REQUEST_UPDATE_FAILED = new ErrorCode(1_031_007_007, "完结续房申请失败，更新续房申请状态失败");

    ErrorCode ROOM_EXTENSION_APPROVE_CHAT_UPDATE_FAILED = new ErrorCode(1_031_007_008, "完结续房申请失败，更新消息状态失败");

    ErrorCode ROOM_EXTENSION_REJECT_REQUEST_ID_REQUIRED = new ErrorCode(1_031_007_021, "拒绝续房申请失败，申请ID不能为空");

    ErrorCode ROOM_EXTENSION_REJECT_CHAT_ID_REQUIRED = new ErrorCode(1_031_007_022, "拒绝续房申请失败，消息ID不能为空");

    ErrorCode ROOM_EXTENSION_REJECT_STORE_ID_REQUIRED = new ErrorCode(1_031_007_023, "拒绝续房申请失败，门店ID不能为空");

    ErrorCode ROOM_EXTENSION_REJECT_REASON_REQUIRED = new ErrorCode(1_031_007_024, "拒绝续房申请失败，拒绝原因不能为空");

    ErrorCode ROOM_EXTENSION_REJECT_REQUEST_NOT_EXISTS_OR_STORE_NOT_MATCH = new ErrorCode(1_031_007_025,
            "拒绝续房申请失败，续房申请不存在或不属于当前门店");

    ErrorCode ROOM_EXTENSION_REJECT_REQUEST_UPDATE_FAILED = new ErrorCode(1_031_007_026, "拒绝续房申请失败，申请已处理或不存在");

    ErrorCode ROOM_EXTENSION_REJECT_CHAT_NOT_EXISTS_OR_STORE_NOT_MATCH = new ErrorCode(1_031_007_027,
            "拒绝续房申请失败，消息不存在或不属于当前门店");

    ErrorCode ROOM_EXTENSION_REJECT_PARAMS_BUILD_FAILED = new ErrorCode(1_031_007_028, "拒绝续房申请失败，拒绝记录参数生成失败");

    ErrorCode ROOM_EXTENSION_REJECT_CHAT_INSERT_FAILED = new ErrorCode(1_031_007_029, "拒绝续房申请失败，拒绝消息保存失败");

    ErrorCode USER_STORE_ASSIGN_TARGET_USER_ID_EMPTY = new ErrorCode(1_022_001_001, "被授权用户ID不能为空");

    ErrorCode USER_STORE_ASSIGN_FORBIDDEN = new ErrorCode(1_022_001_002, "当前账号没有门店授权权限");

    ErrorCode USER_ADMINISTRATION_SCOPE_FORBIDDEN = new ErrorCode(1_022_001_003, "无权查看或管理该用户及其门店授权");

    ErrorCode USER_ADMINISTRATION_ASSIGNMENT_INVALID = new ErrorCode(1_022_001_004, "请选择有效角色、授权门店及授权范围内的所属酒店");

    ErrorCode BILL_NOT_EXISTS = new ErrorCode(1_030_040_001, "发票记录不存在");
    ErrorCode BILL_STATUS_INVALID = new ErrorCode(1_030_040_002, "发票处理状态不正确");
    ErrorCode BILL_FILE_REQUIRED = new ErrorCode(1_030_040_003, "请先上传发票文件，再完成开票");
    ErrorCode BILL_REJECT_REASON_REQUIRED = new ErrorCode(1_030_040_004, "拒绝开票时必须填写拒绝原因");
    ErrorCode BILL_ALREADY_PROCESSED = new ErrorCode(1_030_040_005, "当前发票申请已经处理，不能重复操作");
    ErrorCode BILL_WORK_ORDER_NOT_EXISTS = new ErrorCode(1_030_040_006, "发票关联工单不存在");
    ErrorCode BILL_PROCESS_FAILED = new ErrorCode(1_030_040_007, "发票处理失败，请刷新后重试");
    ErrorCode BILL_MAIL_REQUIRED = new ErrorCode(1_030_040_008, "发票接收邮箱不能为空");
    ErrorCode BILL_MAIL_NOT_CONFIGURED = new ErrorCode(1_030_040_009, "系统尚未配置发件邮箱，请联系管理员");
    ErrorCode BILL_MAIL_SEND_FAILED = new ErrorCode(1_030_040_010, "发票邮件发送失败，请检查邮箱配置后重试");
    ErrorCode BILL_COMPANY_NOT_EXISTS = new ErrorCode(1_030_040_011, "发票抬头不存在");
    ErrorCode BILL_FILE_FORMAT_INVALID = new ErrorCode(1_030_040_012, "发票文件格式必须与申请格式一致，仅支持 、OFD、XML");

    ErrorCode CHAT_SEND_PARAM_EMPTY = new ErrorCode(1_008_010_000, "发送消息参数不能为空");

    ErrorCode CHAT_SEND_STORE_ID_EMPTY = new ErrorCode(1_008_010_001, "门店ID不能为空");

    ErrorCode CHAT_SEND_STORE_ID_INVALID = new ErrorCode(1_008_010_002, "门店ID不合法");

    ErrorCode CHAT_SEND_PHONE_EMPTY = new ErrorCode(1_008_010_003, "客户手机号不能为空");

    ErrorCode CHAT_SEND_TEXT_EMPTY = new ErrorCode(1_008_010_004, "消息内容不能为空");

    ErrorCode CHAT_SEND_FILE_ARGUMENTS_EMPTY = new ErrorCode(1_008_010_005, "文件或图片参数不能为空");

    ErrorCode CHAT_ORDER_NOT_EXISTS = new ErrorCode(1_008_010_006, "入住订单不存在或不属于当前门店");

    ErrorCode CHAT_ORDER_PHONE_NOT_MATCH = new ErrorCode(1_008_010_007, "当前手机号不属于该入住订单");

    ErrorCode CHAT_GUEST_NOT_FOUND = new ErrorCode(1_008_010_008, "未找到当前手机号对应的住客信息");

    ErrorCode CHAT_GUEST_ORDER_EMPTY = new ErrorCode(1_008_010_009, "当前手机号没有关联入住订单");

    ErrorCode CHAT_LIVE_ORDER_NOT_FOUND = new ErrorCode(1_008_010_010, "未找到当前手机号在当前门店的入住中订单");

    ErrorCode CHAT_LIVE_ORDER_NOT_UNIQUE = new ErrorCode(1_008_010_011, "当前手机号存在多个入住中订单，请前端传入具体 orderId");

    ErrorCode CHAT_ROOM_NOT_MATCH = new ErrorCode(1_008_010_012, "当前房间ID与入住订单不匹配");

    ErrorCode DEVICE_MODEL_NOT_EXISTS = new ErrorCode(1_006_001_001, "设备型号不存在");
    ErrorCode DEVICE_MODEL_PRODUCT_USED = new ErrorCode(1_006_001_002, "该设备型号已关联IoT产品，请先删除产品");

    ErrorCode ROOM_DEVICE_BIND_NOT_EXISTS = new ErrorCode(1_006_002_001, "房间设备绑定记录不存在");

    ErrorCode DEVICE_BIND_RECORD_NOT_EXISTS = new ErrorCode(1_006_003_001, "设备绑定记录不存在");

    ErrorCode DEVICE_NOT_EXISTS = new ErrorCode(1_023_006_201, "设备不存在");
    ErrorCode DEVICE_NOT_DOOR_LOCK = new ErrorCode(1_023_006_202, "当前设备不是门锁设备");
    ErrorCode ROOM_MASTER_LOCK_NOT_BOUND = new ErrorCode(1_023_006_203, "当前房间未绑定门锁，不能办理入住");
    ErrorCode ROOM_DEVICE_BIND_ROLE_REQUIRED = new ErrorCode(1_023_006_204, "设备绑定角色不能为空");
    ErrorCode ROOM_ROLE_POSITION_ALREADY_BIND = new ErrorCode(1_023_006_205, "当前房间该设备角色位置已绑定其它设备");

    ErrorCode OPER_REPLAY_REQUIRED = new ErrorCode(1_023_006_206, "请勿重复操作，正在处理");
    ErrorCode ROOM_CONTINUE_NOT_EXISTS = new ErrorCode(1_023_006_207, "没有续房申请时，需要传订单ID、房间ID、门店ID，并且订单或入参要有有效期");
    ErrorCode ROOM_CODE_NOT_EXISTS_OR_ERROR = new ErrorCode(1_023_006_208, "门店编码为空或格式错误，不能开卡");
    ErrorCode ROOM_MAC_ERROR = new ErrorCode(1_023_006_208, "门锁MAC格式错误，不能开卡");
    ErrorCode ROOM_LOCK_MESSAGE_ID_ERROR = new ErrorCode(1_023_006_209, "门锁消息ID生成失败，不能开卡");
    ErrorCode ROOM_CONTINUE_DATE_TIME_ERROR = new ErrorCode(1_023_006_210, "续房时间格式错误，不能续卡");

    ErrorCode CARD_API_ERROR = new ErrorCode(1_023_006_211, "开卡接口异常");

    ErrorCode LIVE_ORDER_DEVICE_MAC_REQUIRED = new ErrorCode(1_023_006_212, "设备MAC不能为空");

    // ========== 自有设备管理 / 房间设备绑定 1-002-091-xxx ==========
    ErrorCode SELF_IOT_BIND_REQ_EMPTY = new ErrorCode(1_002_091_001, "绑定参数不能为空");
    ErrorCode SELF_IOT_DEVICE_MAC_EMPTY = new ErrorCode(1_002_091_002, "设备MAC不能为空");
    ErrorCode SELF_IOT_ROOM_NOT_EXISTS_OR_STORE_NOT_MATCH = new ErrorCode(1_002_091_003, "房间不存在，或房间不属于当前门店");
    ErrorCode SELF_IOT_EXTERNAL_ROOM_LOCKED = new ErrorCode(1_002_091_004, "当前房间存在外部同步设备，本页仅展示设备信息和在线状态");
    ErrorCode SELF_IOT_MODEL_NOT_MAINTAINED = new ErrorCode(1_002_091_005, "设备型号未维护或已停用");
    ErrorCode SELF_IOT_MODEL_ID_NOT_MATCH = new ErrorCode(1_002_091_006, "前端传入的型号ID与协议/硬件型号不一致，请刷新型号后重试");
    ErrorCode SELF_IOT_BIND_ROLE_NOT_MATCH = new ErrorCode(1_002_091_007, "设备类型与绑定角色不匹配");
    ErrorCode SELF_IOT_OTHER_STORE_BIND_FORBIDDEN = new ErrorCode(1_002_091_008, "该设备已被其它门店绑定，当前账号无权限查看或换绑");
    ErrorCode SELF_IOT_EXTERNAL_DEVICE_OPERATION_DENIED = new ErrorCode(1_002_091_009, "外部同步设备仅展示设备信息和在线状态，不能在本页执行该操作");
    ErrorCode SELF_IOT_GATEWAY_HAS_CHILDREN = new ErrorCode(1_002_091_010, "该网关下面仍有子设备，请先解绑子设备");
    ErrorCode SELF_IOT_DEVICE_ALREADY_BIND = new ErrorCode(1_002_091_011, "该设备已绑定到其它房间，请确认是否换绑");
    ErrorCode SELF_IOT_ROOM_TYPE_ALREADY_BIND = new ErrorCode(1_002_091_012, "当前房间已存在同类型设备，请先处理原绑定");
    ErrorCode SELF_IOT_GATEWAY_EXTERNAL_LOCKED = new ErrorCode(1_002_091_013, "当前房间网关为外部同步设备，本页不能继续绑定子设备");
    ErrorCode SELF_IOT_UNBIND_STORE_NOT_MATCH = new ErrorCode(1_002_091_014, "解绑门店与设备绑定门店不一致，请刷新页面后重试");
    ErrorCode SELF_IOT_BIND_NOT_BELONG_ROOM = new ErrorCode(1_002_091_015, "设备绑定不属于当前门店或当前房间");
    ErrorCode SELF_IOT_FIRMWARE_NOT_EXISTS = new ErrorCode(1_002_091_016, "固件不存在或已停用");
    ErrorCode SELF_IOT_FIRMWARE_TYPE_NOT_MATCH = new ErrorCode(1_002_091_017, "固件设备类型与当前设备不匹配");
    ErrorCode SELF_IOT_FIRMWARE_HARDWARE_NOT_MATCH = new ErrorCode(1_002_091_018, "固件硬件版本与当前设备不匹配");
    ErrorCode SELF_IOT_GATEWAY_REQUIRED = new ErrorCode(1_002_091_019, "请先给当前房间绑定网关，再绑定子设备");
    ErrorCode SELF_IOT_GATEWAY_MAC_NOT_MATCH = new ErrorCode(1_002_091_020, "选择的网关MAC与网关绑定记录不一致");
    ErrorCode SELF_IOT_DEVICE_MASTER_NOT_EXISTS = new ErrorCode(1_002_091_021, "设备主数据不存在，请先录入该设备MAC，再进行房间绑定");
    ErrorCode SELF_IOT_DEVICE_ID_MAC_NOT_MATCH = new ErrorCode(1_002_091_022, "设备ID与设备MAC不一致，请刷新设备数据后重试");
    ErrorCode SELF_IOT_DEVICE_DISABLED = new ErrorCode(1_002_091_023, "设备状态不是正常状态，不能绑定");
    ErrorCode SELF_IOT_DEVICE_TYPE_NOT_MATCH = new ErrorCode(1_002_091_024, "设备主数据类型与本次绑定型号不一致");
    ErrorCode SELF_IOT_DEVICE_MODEL_NOT_MATCH = new ErrorCode(1_002_091_025, "设备主数据型号与本次选择不匹配");
    ErrorCode SELF_IOT_COMMAND_GATEWAY_REQUIRED = new ErrorCode(1_002_091_026, "当前设备没有关联房间网关，无法远程控制");
    ErrorCode SELF_IOT_COMMAND_GATEWAY_NOT_EXISTS = new ErrorCode(1_002_091_027, "关联网关已解绑或不存在，无法远程控制");
    ErrorCode SELF_IOT_COMMAND_GATEWAY_OFFLINE = new ErrorCode(1_002_091_028, "网关离线，无法下发指令");
    ErrorCode SELF_IOT_BIND_NOT_EXISTS = new ErrorCode(1_002_091_029, "设备绑定不存在或已解绑");
    ErrorCode SELF_IOT_MODEL_EMPTY = new ErrorCode(1_002_091_030, "设备型号不能为空");
    ErrorCode SELF_IOT_MODEL_NOT_ROOM_BINDABLE = new ErrorCode(1_002_091_031, "该设备型号不允许绑定到房间");
    ErrorCode SELF_IOT_MASTER_MODEL_INVALID = new ErrorCode(1_002_091_032, "主设备当前只允许网关类型，请检查设备型号配置");
    ErrorCode SELF_IOT_GATEWAY_MODEL_LEVEL_INVALID = new ErrorCode(1_002_091_033, "网关型号必须配置为主设备，请检查设备型号配置");
    ErrorCode SELF_IOT_ACTION_NOT_SUPPORTED = new ErrorCode(1_002_091_034, "当前设备类型不支持该动作");
    ErrorCode SELF_IOT_STORE_FORBIDDEN = new ErrorCode(1_002_091_035, "无当前门店权限");

    ErrorCode SELF_IOT_CONTROL_ONLY_GATEWAY = new ErrorCode(1_002_091_036, "只有房间网关允许执行远程控制；门锁、取电开关等子设备只展示状态");

    ErrorCode LOCK_CMD_EMPTY = new ErrorCode(1_002_091_037, "指令不能为空");
    ErrorCode LOCK_MAC_EMPTY = new ErrorCode(1_002_091_038, "门锁MAC不能为空");
    ErrorCode LOCK_STORE_ID_EMPTY = new ErrorCode(1_002_091_039, "门店ID不能为空");
    ErrorCode LOCK_STORE_CODE_EMPTY = new ErrorCode(1_002_091_040, "门店编码不能为空");
    ErrorCode LOCK_PARAM_ERROR = new ErrorCode(1_002_091_041, "指令参数错误 {}");
    ErrorCode LOCK_MAKE_CMD_ERROR = new ErrorCode(1_002_091_042, "生成指令异常 {}");
    ErrorCode LOCK_REPLY_EMPTY = new ErrorCode(1_002_091_043, "回包内容不能为空");
    ErrorCode LOCK_ROOM_ID_EMPTY = new ErrorCode(1_002_091_044, "房间ID不能为空");

    ErrorCode STORE_CODE_REQUIRED = new ErrorCode(1_002_091_045, "门店编码不能为空");
    ErrorCode CARD_TYPE_REQUIRED = new ErrorCode(1_002_091_046, "卡类型不能为空");
    ErrorCode CARD_TYPE_NOT_SUPPORTED = new ErrorCode(1_002_091_047, "不支持的卡类型");
    ErrorCode ROOM_NOT_BIND_LOCK = new ErrorCode(1_002_091_048, "房间未绑定主门锁");
    ErrorCode LOCK_MAC_FORMAT_ERROR = new ErrorCode(1_002_091_049, "门锁MAC格式错误");
    ErrorCode CARD_REPEAT_REQUEST = new ErrorCode(1_002_091_050, "请勿重复提交制卡请求");


    ErrorCode GATEWAY_DEVICE_ID_REQUIRED = new ErrorCode(1_020_030_008,
            "当前网关缺少设备ID，禁止直接解绑房间，请先修复网关绑定数据");

    ErrorCode GATEWAY_DEVICE_NOT_EXISTS = new ErrorCode(1_020_030_009,
            "网关设备不存在，禁止直接解绑房间");

    ErrorCode GATEWAY_UNBIND_HAS_CHILDREN = new ErrorCode(1_020_030_010,
            "无法解除房间网关：当前仍有{}条有效子设备拓扑和{}条从属房间设备绑定。请进入『绑定/解绑门锁』，逐一等待设备物理解绑成功回执，然后刷新重试");




    // =====================================================================================
    // 096 微信服务号绑定 1_002_096_xxx（保留原有错误码，统一复用常量）
    // =====================================================================================
    ErrorCode WX_BIND_STORE_REQUIRED = new ErrorCode(1_002_096_001, "门店ID不能为空");
    ErrorCode WX_BIND_USER_NOT_FOUND = new ErrorCode(1_002_096_002, "当前门店没有匹配到可绑定后台用户，请检查用户手机号和 system_user_store 显式授权关系");
    ErrorCode WX_BIND_USER_NOT_IN_STORE = new ErrorCode(1_002_096_003, "当前用户ID不属于该门店，或该用户没有手机号，不能生成服务号绑定二维码");
    ErrorCode WX_BIND_PHONE_NOT_IN_STORE = new ErrorCode(1_002_096_004, "手机号 {} 没有匹配到当前门店后台用户，不能绑定服务号");
    ErrorCode WX_BIND_USER_PHONE_MISMATCH = new ErrorCode(1_002_096_005, "后台用户ID与手机号不属于同一个用户，请重新选择接收人");
    ErrorCode WX_BIND_USER_REQUIRED = new ErrorCode(1_002_096_006, "请先选择后台用户或填写当前门店后台用户的手机号");
    ErrorCode WX_BIND_USER_INVALID = new ErrorCode(1_002_096_007, "绑定目标账号无效或未配置手机号");
    ErrorCode WX_BIND_OPENID_CONFLICT = new ErrorCode(1_002_096_009, "该微信 OpenID 已关联其他后台账号，请核对人员身份或解除旧绑定");
    ErrorCode WX_BIND_ACCESS_FORBIDDEN = new ErrorCode(1_002_096_010, "当前账号无权访问或操作服务号门店绑定");
    ErrorCode WX_BIND_QR_CREATE_FAILED = new ErrorCode(1_002_096_011, "生成微信服务号绑定二维码失败，请稍后重试");
    ErrorCode WX_BIND_QR_CALLBACK_NOT_ACTIVE = new ErrorCode(1_002_096_012, "当前环境未启用微信服务号绑定二维码，请检查该环境的开关配置");
    ErrorCode WX_BIND_QR_RELAY_NOT_CONFIGURED = new ErrorCode(1_002_096_013, "当前环境的微信扫码回调配置不完整，请检查回调地址和公众号配置");

    // =====================================================================================
    // 120 飞房预警规则与告警接收人 1_002_120_xxx
    // =====================================================================================
    ErrorCode FLY_RULE_EVENT_TYPE_INVALID = new ErrorCode(1_002_120_001, "事件类型不存在，需先在告警事件枚举中定义和实现检测逻辑");
    ErrorCode FLY_RULE_GLOBAL_ONLY = new ErrorCode(1_002_120_003, "仅允许维护全局预警规则，酒店规则请使用勾选配置");
    ErrorCode FLY_RULE_GLOBAL_NOT_FOUND = new ErrorCode(1_002_120_004, "全局预警规则不存在，或所选记录是历史酒店覆盖规则");
    ErrorCode FLY_RULE_EVENT_TYPE_DUPLICATE = new ErrorCode(1_002_120_007, "全局规则中已有该事件类型，请修改已有规则，不能重复新增");
    ErrorCode FLY_RULE_SILENCE_MINUTES_INVALID = new ErrorCode(1_002_120_008, "重复提醒间隔必须为1至1440分钟");
    ErrorCode FLY_RULE_STATUS_INVALID = new ErrorCode(1_002_120_009, "规则状态只能为启用或停用");
    ErrorCode FLY_RULE_EVENT_NOT_IMPLEMENTED = new ErrorCode(1_002_120_011, "该事件类型尚未实现告警识别，不能启用；请先补齐检测与推送逻辑");
    ErrorCode FLY_RULE_EVENT_TYPE_IMMUTABLE = new ErrorCode(1_002_120_012, "全局规则的事件类型不能更改，请新增对应事件类型的全局规则");
    ErrorCode FLY_RULE_DELETE_FORBIDDEN = new ErrorCode(1_002_120_013, "全局规则禁止删除；酒店取消勾选即可停用");
    ErrorCode FLY_RULE_IDS_REQUIRED = new ErrorCode(1_002_120_014, "规则列表不能为空，请传空数组表示全部取消");
    ErrorCode FLY_RULE_ID_NULL = new ErrorCode(1_002_120_015, "勾选项不能包含空规则ID");
    ErrorCode FLY_RULE_STORE_EVENT_NOT_IMPLEMENTED = new ErrorCode(1_002_120_016, "此全局规则尚未实现检测逻辑，不能供酒店启用：{}");
    ErrorCode FLY_RECEIVER_RULE_NOT_ENABLED = new ErrorCode(1_002_120_017, "接收人只能选择该酒店已经启用的规则，请重新选择");
    ErrorCode FLY_RULE_STORE_EVENT_DUPLICATE = new ErrorCode(1_002_120_018, "同一家酒店不能勾选两条相同事件类型的全局规则");
    ErrorCode FLY_ROOM_ACCESS_FORBIDDEN = new ErrorCode(1_002_120_019, "无权访问当前飞房门店或人员");

    // 本地发卡器只上报原因码，业务提示和数值异常码由后台统一维护。
    ErrorCode CARD_DIAGNOSTIC_INVALID = new ErrorCode(1_002_098_700, "发卡器诊断参数无效，请刷新页面后重试");
    ErrorCode CARD_PASSWORD_LATEST_REQUIRED = new ErrorCode(1_002_098_615, "卡片改密只允许使用本卡最新配置，请刷新页面后自动核验和更新");
    ErrorCode CARD_ANALYSIS_CARD_CHANGED = new ErrorCode(1_002_098_701, "分析过程中卡片已取走或更换，请将同一张卡放稳后重新分析");
    ErrorCode CARD_ANALYSIS_SECTOR_PASSWORD_MISMATCH = new ErrorCode(1_002_098_702, "第{}扇区的实体卡密码与当前门店扇区密码不一致，请核对卡片和门店配置");
    ErrorCode CARD_ANALYSIS_NO_ISSUANCE_RECORD = new ErrorCode(1_002_098_703, "当前门店没有这张卡的制卡记录，仅展示已识别卡号，无法确认所属房间和权限");
    ErrorCode CARD_ANALYSIS_EMPTY_DATA = new ErrorCode(1_002_098_704, "卡片门锁数据区为空，已展示当前门店的记录信息；该记录不代表实体卡当前内容");
    ErrorCode CARD_ANALYSIS_UNSUPPORTED_DATA = new ErrorCode(1_002_098_705, "卡片门锁数据不是可识别的制卡内容，已展示当前门店的记录信息；该记录不代表实体卡当前内容");
    ErrorCode CARD_ANALYSIS_LOG_UNAVAILABLE = new ErrorCode(1_002_098_706, "本次未能读取门锁刷卡日志，卡片基本信息仍可查看，请重新放稳卡片后重试");
    ErrorCode CARD_ANALYSIS_DATA_WARNING = new ErrorCode(1_002_098_707, "卡片信息与门店记录或刷卡日志存在差异，请查看分析提示");
    ErrorCode FACTORY_TEST_RECORD_NOT_EXISTS = new ErrorCode(2_002_120_019,"工厂测试记录不存在");
    // BEGIN CARD CLIENT DIAGNOSTICS
    ErrorCode CLIENT_CARD_KEY_001 = new ErrorCode(1002098800, "当前账号无权修改卡片扇区密码。");
    ErrorCode CLIENT_CARD_KEY_002 = new ErrorCode(1002098801, "请先选择门店。");
    ErrorCode CLIENT_CARD_KEY_003 = new ErrorCode(1002098802, "门店已切换，请重新打开弹窗。");
    ErrorCode CLIENT_CARD_KEY_004 = new ErrorCode(1002098803, "请更新管理后台以获取本卡最新改密配置。");
    ErrorCode CLIENT_CARD_KEY_005 = new ErrorCode(1002098804, "后台返回的门店、卡号或扇区与本次操作不符。");
    ErrorCode CLIENT_CARD_KEY_006 = new ErrorCode(1002098805, "本卡尚未配置目标密码，请先保存本卡配置。");
    ErrorCode CLIENT_CARD_KEY_007 = new ErrorCode(1002098806, "后台未返回有效的本卡最新配置。");
    ErrorCode CLIENT_CARD_KEY_008 = new ErrorCode(1002098807, "本卡最新配置已变更，请重新打开。");
    ErrorCode CLIENT_CARD_KEY_009 = new ErrorCode(1002098808, "发卡器响应超时，请重新读卡。");
    ErrorCode CLIENT_CARD_KEY_010 = new ErrorCode(1002098809, "本地发卡器服务不可用，请检查驱动后重读。");
    ErrorCode CLIENT_CARD_KEY_011 = new ErrorCode(1002098810, "连接不上发卡器，请启动本地发卡器程序后重读。");
    ErrorCode CLIENT_CARD_KEY_012 = new ErrorCode(1002098811, "当前发卡器服务未通过改密能力检查，请核对已部署驱动的能力及连接状态。");
    ErrorCode CLIENT_CARD_KEY_013 = new ErrorCode(1002098812, "发卡器信息读取失败，请重启本地驱动后重读。");
    ErrorCode CLIENT_CARD_KEY_014 = new ErrorCode(1002098813, "本地驱动未连接发卡器，请在驱动中重新连接后重读。");
    ErrorCode CLIENT_CARD_KEY_015 = new ErrorCode(1002098814, "发卡器信息读取超时，请关闭其他读卡程序后重读。");
    ErrorCode CLIENT_CARD_KEY_016 = new ErrorCode(1002098815, "发卡器信息校验未通过，请检查已部署驱动及设备连接后重读。");
    ErrorCode CLIENT_CARD_KEY_017 = new ErrorCode(1002098816, "发卡器返回的设备编号无效，请检查设备连接后重读。");
    ErrorCode CLIENT_CARD_KEY_018 = new ErrorCode(1002098817, "当前发卡器未提供自动核验能力，请核对已部署驱动的能力及连接状态。");
    ErrorCode CLIENT_CARD_KEY_019 = new ErrorCode(1002098818, "该发卡器固件不支持当前改密验证模式。");
    ErrorCode CLIENT_CARD_KEY_020 = new ErrorCode(1002098819, "发卡器身份回包校验未通过（-11）");
    ErrorCode CLIENT_CARD_KEY_021 = new ErrorCode(1002098820, "卡片回包 CRC 校验未通过（-13）");
    ErrorCode CLIENT_CARD_KEY_022 = new ErrorCode(1002098821, "未收到匹配的卡片回包（-14）");
    ErrorCode CLIENT_CARD_KEY_023 = new ErrorCode(1002098822, "当前固件不适用驱动的兼容改密模式（-22）");
    ErrorCode CLIENT_CARD_KEY_024 = new ErrorCode(1002098823, "当前管理页来源未获准使用固件的改密验证模式（-26）");
    ErrorCode CLIENT_CARD_KEY_025 = new ErrorCode(1002098824, "发卡器已更换，请重新读卡。");
    ErrorCode CLIENT_CARD_KEY_026 = new ErrorCode(1002098825, "发卡器身份读取失败。");
    ErrorCode CLIENT_CARD_KEY_027 = new ErrorCode(1002098826, "驱动未确认卡号回包的 CRC 和指令身份");
    ErrorCode CLIENT_CARD_KEY_028 = new ErrorCode(1002098827, "后台未确认核验回执。");
    ErrorCode CLIENT_CARD_KEY_029 = new ErrorCode(1002098828, "后台未确认改密回执。");
    ErrorCode CLIENT_CARD_KEY_030 = new ErrorCode(1002098829, "实卡已校验，后台尚未确认改密结果。");
    ErrorCode CLIENT_CARD_KEY_031 = new ErrorCode(1002098830, "后台未返回本次最新配置的核验指令。");
    ErrorCode CLIENT_CARD_KEY_032 = new ErrorCode(1002098831, "发卡器未返回匹配本次卡号、扇区及指令的核验凭据。");
    ErrorCode CLIENT_CARD_KEY_033 = new ErrorCode(1002098832, "第 {sector} 扇区未通过最新密码认证，没有已知的当前密码可用于改密。");
    ErrorCode CLIENT_CARD_KEY_034 = new ErrorCode(1002098833, "未获取到第 {sector} 扇区的改密参数，请重新读卡。");
    ErrorCode CLIENT_CARD_KEY_035 = new ErrorCode(1002098834, "后台未返回有效的当前扇区改密凭据。");
    ErrorCode CLIENT_CARD_KEY_036 = new ErrorCode(1002098835, "改密参数验证模式不匹配，请重新读卡。");
    ErrorCode CLIENT_CARD_KEY_037 = new ErrorCode(1002098836, "未获取到有效的改密读回指令参数，请重新读卡。");
    ErrorCode CLIENT_CARD_KEY_038 = new ErrorCode(1002098837, "第 {sector} 扇区的改密参数不匹配，请重新读卡。");
    ErrorCode CLIENT_CARD_KEY_039 = new ErrorCode(1002098838, "本卡最新配置已变更。");
    ErrorCode CLIENT_CARD_KEY_040 = new ErrorCode(1002098839, "第 {sector} 扇区当前密码认证失败。");
    ErrorCode CLIENT_CARD_KEY_041 = new ErrorCode(1002098840, "第 {sector} 扇区更新被拒绝。");
    ErrorCode CLIENT_CARD_KEY_042 = new ErrorCode(1002098841, "发卡器没有确认本次写入。");
    ErrorCode CLIENT_CARD_KEY_043 = new ErrorCode(1002098842, "第 {sector} 扇区改密前后读回的数据不一致，请核对卡片内容。");
    ErrorCode CLIENT_CARD_KEY_044 = new ErrorCode(1002098843, "第 {sector} 扇区写入后未通过最新密码读回核验，已停止后续改密。");
    ErrorCode CLIENT_CARD_KEY_045 = new ErrorCode(1002098844, "后台未确认第 {sector} 扇区的改密结果，已停止后续改密。");
    ErrorCode CLIENT_CARD_KEY_046 = new ErrorCode(1002098845, "驱动未声明第 {sector} 扇区改密能力。");
    ErrorCode CLIENT_CARD_KEY_047 = new ErrorCode(1002098846, "本次操作已结束。");
    ErrorCode CLIENT_CARD_CONFIG_048 = new ErrorCode(1002098847, "返回的单卡配置不匹配，请检查后台版本后重试");
    ErrorCode CLIENT_CARD_CONFIG_049 = new ErrorCode(1002098848, "卡片已更换，请重新读取当前卡");
    ErrorCode CLIENT_CARD_ANALYSIS_050 = new ErrorCode(1002098849, "门店或页面已变更，请重新分析卡片");
    ErrorCode CLIENT_CARD_ANALYSIS_051 = new ErrorCode(1002098850, "发卡器未返回对应的扇区编号，请重新读卡");
    ErrorCode CLIENT_CARD_ANALYSIS_052 = new ErrorCode(1002098851, "分析过程中卡片已更换，请将同一张卡放稳后重新分析");
    ErrorCode CLIENT_CARD_ANALYSIS_053 = new ErrorCode(1002098852, "卡片已取走或更换，请将同一张卡放稳后重新分析");
    ErrorCode CLIENT_CARD_ANALYSIS_054 = new ErrorCode(1002098853, "后台返回的卡片分析结果与本次读卡不符，请重新分析");
    ErrorCode CLIENT_CARD_OPERATION_FAILED = new ErrorCode(1002098854, "本次卡片操作未完成，请核对卡片、配置及服务连接。");
    ErrorCode CLIENT_CARD_CHANGED = new ErrorCode(1002098855, "卡片已移开或更换，请放稳原卡后重新打开。");
    ErrorCode CLIENT_CARD_READ_INVALID = new ErrorCode(1002098856, "发卡器返回的数据无效或不完整，请放稳卡片后重试。");
    ErrorCode CLIENT_CARD_READER_TIMEOUT = new ErrorCode(1002098857, "发卡器响应超时，请关闭其他读卡程序后重试。");
    ErrorCode CLIENT_CARD_READER_UNAVAILABLE = new ErrorCode(1002098858, "连接不上发卡器，请启动本地发卡器程序后重试。");
    ErrorCode CLIENT_CARD_NO_CARD = new ErrorCode(1002098859, "未检测到卡片，请将卡片放在发卡器上。");
    ErrorCode CLIENT_CARD_READ_KEY_REJECTED = new ErrorCode(1002098860, "第 {sector} 扇区当前密码认证失败，请核对本卡最近一次实体改密记录。");
    ErrorCode CLIENT_CARD_READER_CHANGED = new ErrorCode(1002098861, "发卡器已更换，请重新读取卡片。");
    ErrorCode CLIENT_CARD_KEY_AUDIT_FAILED = new ErrorCode(1002098862, "回执尚未保存，恢复连接后可重试保存。");
    ErrorCode CLIENT_CARD_KEY_STALE = new ErrorCode(1002098863, "实卡已写入，但本卡目标配置已变更。");
    ErrorCode CLIENT_CARD_ANALYSIS_LOG_UNAVAILABLE = new ErrorCode(1002098864, "本次未能读取门锁刷卡日志，卡片基本信息仍可查看，请重新放稳卡片后重试。");
    ErrorCode CLIENT_CARD_ANALYSIS_INVALID = new ErrorCode(1002098865, "分析服务没有返回有效卡片资料，请核对后重试。");
    ErrorCode CLIENT_CARD_CONFIG_INVALID_PASSWORD = new ErrorCode(1002098866, "请输入12位十六进制密码。");
    ErrorCode CLIENT_CARD_CONFIG_INVALID_UID = new ErrorCode(1002098867, "请输入完整的12位卡号。");
    ErrorCode CLIENT_CARD_WRITE_CONTEXT_CHANGED = new ErrorCode(1002098868, "门店、订单或制卡页面已变更，实体卡未写入。");
    ErrorCode CLIENT_CARD_UID_INVALID = new ErrorCode(1002098869, "未取得完整的卡UID，请重新读卡。");
    ErrorCode CLIENT_CARD_WRITE_LOG_SECTOR = new ErrorCode(1002098870, "第6扇区用于开锁日志，请核对门店写卡扇区配置。");
    ErrorCode CLIENT_CARD_WRITE_INVALID_COMMAND = new ErrorCode(1002098871, "后台未返回完整的制卡扇区和密码，实体卡未写入。");
    ErrorCode CLIENT_CARD_WRITE_NO_RECORD = new ErrorCode(1002098872, "后台未返回本次制卡流水ID，已停止写卡。");
    ErrorCode CLIENT_CARD_WRITE_UNKNOWN = new ErrorCode(1002098873, "写卡结果尚未确认，请保持卡片放稳并核查发卡记录，勿立即重复制卡。");
    ErrorCode CLIENT_CARD_WRITE_FAILED = new ErrorCode(1002098874, "本地发卡器写卡失败，请核对卡片及发卡器连接。");
    ErrorCode CLIENT_CARD_WRITE_SYNC_FAILED = new ErrorCode(1002098875, "物理卡已写入，但后台状态同步失败；请勿立即重复制卡，先核查发卡记录。");
    ErrorCode CLIENT_CARD_WRITE_FAILURE_SYNC_FAILED = new ErrorCode(1002098876, "物理写卡失败，且后台状态同步失败，请核对待确认记录。");
    ErrorCode CLIENT_CARD_WRITE_EXPIRY_REQUIRED = new ErrorCode(1002098877, "请先选择到期日期，再点击确定制卡。");
    ErrorCode CLIENT_CARD_WRITE_EXPIRY_INVALID = new ErrorCode(1002098878, "到期时间必须晚于当前时间。");
    ErrorCode CLIENT_CARD_WRITE_FLOOR_REQUIRED = new ErrorCode(1002098879, "请选择楼层，再点击确定制卡。");
    ErrorCode CLIENT_CARD_WRITE_BUILD_REQUIRED = new ErrorCode(1002098880, "请选择楼栋。");
    ErrorCode CLIENT_CARD_WRITE_FORM_INVALID = new ErrorCode(1002098881, "请先完成表单必填项，再进行制卡。");
    ErrorCode CLIENT_CARD_WRITE_FLOOR_LIMIT = new ErrorCode(1002098882, "不能超过16个楼层。");
    ErrorCode CLIENT_CARD_CONFIG_MISSING = new ErrorCode(1002098883, "未获取到门店写卡配置，请重试。");
    ErrorCode CLIENT_CARD_CONFIG_STORE_MISMATCH = new ErrorCode(1002098884, "门店写卡配置不匹配，请重新操作。");
    ErrorCode CLIENT_CARD_CONFIG_SECTOR_INVALID = new ErrorCode(1002098885, "门店写卡扇区配置无效，请先修正门店配置。");
    ErrorCode CLIENT_CARD_CONFIG_PASSWORD_INVALID = new ErrorCode(1002098886, "门店扇区密码必须为12位十六进制，请先修正门店配置。");
    // END CARD CLIENT DIAGNOSTICS
}
