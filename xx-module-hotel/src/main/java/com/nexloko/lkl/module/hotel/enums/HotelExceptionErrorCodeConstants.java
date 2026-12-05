package com.nexloko.lkl.module.hotel.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;

/**
 * 酒店模块异常码专项清理（1_002_097_xxx～1_002_099_xxx）。
 * 每个错误码唯一；仅修改酒店模块。
 * {} 是 ServiceExceptionUtil 的动态参数占位符。
 * 不使用旧的 400/403 直接构造业务异常。
 */
public interface HotelExceptionErrorCodeConstants {

    // HOTEL_LOCK_UTIL4
    ErrorCode HOTEL_LOCK_UTIL4_001 = new ErrorCode(1_002_097_001, "hex不能为空");
    ErrorCode HOTEL_LOCK_UTIL4_002 = new ErrorCode(1_002_097_002, "必须是8位二进制字符串");
    ErrorCode HOTEL_LOCK_UTIL4_003 = new ErrorCode(1_002_097_003, "二进制字符串只能包含0或1");
    // HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER
    ErrorCode HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_004 = new ErrorCode(1_002_097_004, "{}bitNumber集合不能为空");
    ErrorCode HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_005 = new ErrorCode(1_002_097_005, "{}bitNumber不能为空");
    ErrorCode HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_006 = new ErrorCode(1_002_097_006, "{}bitNumber必须是十进制数字，value={}");
    ErrorCode HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_007 = new ErrorCode(1_002_097_007, "{}bitNumber格式错误，value={}");
    ErrorCode HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_008 = new ErrorCode(1_002_097_008, "{}bitNumber超出协议范围，value={}，允许范围=1~{}");
    // HOTEL_SELF_IOT_A4_COMMAND
    ErrorCode HOTEL_SELF_IOT_A4_COMMAND_009 = new ErrorCode(1_002_097_009, "HEX长度必须是偶数，header={}, body={}");
    ErrorCode HOTEL_SELF_IOT_A4_COMMAND_010 = new ErrorCode(1_002_097_010, "小指令校验位计算失败");
    ErrorCode HOTEL_SELF_IOT_A4_COMMAND_011 = new ErrorCode(1_002_097_011, "HEX内容不能为空，value={}");
    ErrorCode HOTEL_SELF_IOT_A4_COMMAND_012 = new ErrorCode(1_002_097_012, "{}长度超过{}字节，value={}");
    // HOTEL_PROTOCOL_BIT_NUMBER_UTILS
    ErrorCode HOTEL_PROTOCOL_BIT_NUMBER_UTILS_013 = new ErrorCode(1_002_097_013, "协议角标不能为空");
    ErrorCode HOTEL_PROTOCOL_BIT_NUMBER_UTILS_014 = new ErrorCode(1_002_097_014, "协议角标必须是十进制数字");
    ErrorCode HOTEL_PROTOCOL_BIT_NUMBER_UTILS_015 = new ErrorCode(1_002_097_015, "协议角标格式错误");
    ErrorCode HOTEL_PROTOCOL_BIT_NUMBER_UTILS_016 = new ErrorCode(1_002_097_016, "协议角标超出范围 1~{}");
    ErrorCode HOTEL_PROTOCOL_BIT_NUMBER_UTILS_017 = new ErrorCode(1_002_097_017, "协议角标集合不能为空");
    // HOTEL_CARD_WRITE_CONFIG
    ErrorCode HOTEL_CARD_WRITE_CONFIG_018 = new ErrorCode(1_002_097_018, "写卡扇区必须在 1 到 15 之间");
    ErrorCode HOTEL_CARD_WRITE_CONFIG_019 = new ErrorCode(1_002_097_019, "写卡扇区密码必须是 12 位 HEX（6字节KeyA）");
    ErrorCode HOTEL_CARD_WRITE_CONFIG_020 = new ErrorCode(1_002_097_020, "baseId 必须是 8 位 HEX");
    ErrorCode HOTEL_CARD_WRITE_CONFIG_021 = new ErrorCode(1_002_097_021, "生成卡片基准ID失败，请稍后重试");
    // HOTEL_LOCK_UTIL5
    ErrorCode HOTEL_LOCK_UTIL5_022 = new ErrorCode(1_002_097_022, "十六进制字符串长度必须是偶数");
    ErrorCode HOTEL_LOCK_UTIL5_023 = new ErrorCode(1_002_097_023, "包含非法十六进制字符");
    // HOTEL_LOCK_UTIL2
    ErrorCode HOTEL_LOCK_UTIL2_024 = new ErrorCode(1_002_097_024, "{}长度超过{}字节，value={}");
    ErrorCode HOTEL_LOCK_UTIL2_025 = new ErrorCode(1_002_097_025, "店标识必须是 6 字节/12位HEX，storeId={}");
    ErrorCode HOTEL_LOCK_UTIL2_026 = new ErrorCode(1_002_097_026, "设备MAC必须是 6 字节/12位HEX，deviceMac={}");
    ErrorCode HOTEL_LOCK_UTIL2_027 = new ErrorCode(1_002_097_027, "A3升级卡指令需要有效的卡UUID（至少8位十六进制）");
    ErrorCode HOTEL_LOCK_UTIL2_028 = new ErrorCode(1_002_097_028, "hmac数组长度必须大于5");
    ErrorCode HOTEL_LOCK_UTIL2_029 = new ErrorCode(1_002_097_029, "门锁数据处理异常，请稍后重试");
    // HOTEL_ROOM_EXTENSION
    ErrorCode HOTEL_ROOM_EXTENSION_030 = new ErrorCode(1_002_097_030, "完结续房申请参数不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_031 = new ErrorCode(1_002_097_031, "拒绝续房申请参数不能为空");
    // HOTEL_OPERATION_LOG
    ErrorCode HOTEL_OPERATION_LOG_032 = new ErrorCode(1_002_097_032, "导出记录超过 {} 条，请先通过订单ID或操作类型缩小范围");
    ErrorCode HOTEL_OPERATION_LOG_033 = new ErrorCode(1_002_097_033, "导出记录超过 {} 条，请缩小筛选范围");
    // HOTEL_BEANCOMM_CALLBACK
    ErrorCode HOTEL_BEANCOMM_CALLBACK_034 = new ErrorCode(1_002_097_034, "翼数通知数据格式错误");
    // HOTEL_LKL_GATEWAY_MQTT_DEBUG
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_035 = new ErrorCode(1_002_097_035, "清空F0/04测试关系必须显式传 confirm=RESET_F004");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_036 = new ErrorCode(1_002_097_036, "GatewayCommandService.submitDynamic 返回空结果");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_037 = new ErrorCode(1_002_097_037, "GatewayCommandService 返回的 MQTT Frame 为空");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_038 = new ErrorCode(1_002_097_038, "MQTT调试命令记录为空");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_039 = new ErrorCode(1_002_097_039, "gatewayMac必须为12位HEX");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_040 = new ErrorCode(1_002_097_040, "WiFi组合下发必须与真实业务使用同一个productKey: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_041 = new ErrorCode(1_002_097_041, "WiFi组合下发QoS必须与真实业务一致: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_042 = new ErrorCode(1_002_097_042, "WiFi组合下发必须使用retained=false");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_043 = new ErrorCode(1_002_097_043, "{}不能为空");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_044 = new ErrorCode(1_002_097_044, "{}长度不能小于{}个字符");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_045 = new ErrorCode(1_002_097_045, "{}UTF-8长度不能超过{}B，当前={}B");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_046 = new ErrorCode(1_002_097_046, "commandIds包含非法uint32值: {}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_047 = new ErrorCode(1_002_097_047, "BUSINESS_FLOW模式禁止Retained且要求QoS 1或2，避免重复模拟消息污染真实业务");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_048 = new ErrorCode(1_002_097_048, "请求gatewayMac与payload内gatewayMac不一致: request={}, payload={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_049 = new ErrorCode(1_002_097_049, "F0/04 contentHex必须是7字节：1B槽位/解绑标记 + 6B门锁MAC，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_050 = new ErrorCode(1_002_097_050, "F0/04绑定槽位必须为01~{}，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_051 = new ErrorCode(1_002_097_051, "F1/09 请手工输入 1B HEX，例如 23");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_052 = new ErrorCode(1_002_097_052, "F1/09 contentHex 必须为 1B HEX（2个十六进制字符），例如 23；当前={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_053 = new ErrorCode(1_002_097_053, "新版下行协议不再接受checkPasswordHex/checksumHex，请删除旧版尾部校验字段");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_054 = new ErrorCode(1_002_097_054, "Debug下发必须与真实业务使用同一个productKey: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_055 = new ErrorCode(1_002_097_055, "Debug下发QoS必须与真实业务一致: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_056 = new ErrorCode(1_002_097_056, "Debug下发必须与真实业务一致：retained=false");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_057 = new ErrorCode(1_002_097_057, "MQTT QoS配置非法: {}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_DEBUG_058 = new ErrorCode(1_002_097_058, "payloadHex为空时，logTypeHex和logSubTypeHex不能为空");
    // HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL
    ErrorCode HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_059 = new ErrorCode(1_002_097_059, "INVALID_GATEWAY_MAC");
    ErrorCode HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_060 = new ErrorCode(1_002_097_060, "INVALID_REQUEST_ID");
    ErrorCode HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_061 = new ErrorCode(1_002_097_061, "FACTORY_COMMAND_PERSIST_FAILED");
    ErrorCode HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_062 = new ErrorCode(1_002_097_062, "INVALID_FACTORY_REQUEST_OR_COMMAND_NO");
    ErrorCode HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_063 = new ErrorCode(1_002_097_063, "FACTORY_COMMAND_NOT_FOUND_OR_MISMATCH");
    // HOTEL_LKL_GATEWAY_MQTT
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_064 = new ErrorCode(1_002_097_064, "清空F0/04测试关系必须显式传 confirm=RESET_F004");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_065 = new ErrorCode(1_002_097_065, "GatewayCommandService.submitDynamic 返回空结果");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_066 = new ErrorCode(1_002_097_066, "GatewayCommandService 返回的 MQTT Frame 为空");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_067 = new ErrorCode(1_002_097_067, "MQTT调试命令记录为空");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_068 = new ErrorCode(1_002_097_068, "gatewayMac必须为12位HEX");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_069 = new ErrorCode(1_002_097_069, "WiFi组合下发必须与真实业务使用同一个productKey: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_070 = new ErrorCode(1_002_097_070, "WiFi组合下发QoS必须与真实业务一致: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_071 = new ErrorCode(1_002_097_071, "WiFi组合下发必须使用retained=false");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_072 = new ErrorCode(1_002_097_072, "{}不能为空");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_073 = new ErrorCode(1_002_097_073, "{}长度不能小于{}个字符");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_074 = new ErrorCode(1_002_097_074, "{}UTF-8长度不能超过{}B，当前={}B");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_075 = new ErrorCode(1_002_097_075, "commandIds包含非法uint32值: {}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_076 = new ErrorCode(1_002_097_076, "当前账号没有进入真实业务链路的模拟调试权限");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_077 = new ErrorCode(1_002_097_077, "BUSINESS_FLOW模式禁止Retained且要求QoS 1或2，避免重复模拟消息污染真实业务");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_078 = new ErrorCode(1_002_097_078, "请求gatewayMac与payload内gatewayMac不一致: request={}, payload={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_079 = new ErrorCode(1_002_097_079, "F0/04 contentHex必须是7字节：1B槽位/解绑标记 + 6B门锁MAC，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_080 = new ErrorCode(1_002_097_080, "F0/04绑定槽位必须为01~{}，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_081 = new ErrorCode(1_002_097_081, "F1/09 请手工输入 1B HEX，例如 23");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_082 = new ErrorCode(1_002_097_082, "F1/09 contentHex 必须为 1B HEX（2个十六进制字符），例如 23；当前={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_083 = new ErrorCode(1_002_097_083, "新版下行协议不再接受checkPasswordHex/checksumHex，请删除旧版尾部校验字段");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_084 = new ErrorCode(1_002_097_084, "Debug下发必须与真实业务使用同一个productKey: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_085 = new ErrorCode(1_002_097_085, "Debug下发QoS必须与真实业务一致: configured={}, request={}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_086 = new ErrorCode(1_002_097_086, "Debug下发必须与真实业务一致：retained=false");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_087 = new ErrorCode(1_002_097_087, "MQTT QoS配置非法: {}");
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_088 = new ErrorCode(1_002_097_088, "payloadHex为空时，logTypeHex和logSubTypeHex不能为空");
    // HOTEL_SELF_IOT_GATEWAY_TOPOLOGY
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_089 = new ErrorCode(1_002_097_089, "门锁存在多条有效网关拓扑，请先核对历史数据，禁止直接绑定/解绑：childDeviceId={}");
    // HOTEL_GATEWAY_LOG
    ErrorCode HOTEL_GATEWAY_LOG_090 = new ErrorCode(1_002_097_090, "MongoDB模拟消息关联失败，已阻止该上行进入真实业务处理");
    // HOTEL_IOT_SECRET_UTILS
    ErrorCode HOTEL_IOT_SECRET_UTILS_091 = new ErrorCode(1_002_097_091, "SHA256计算失败");
    ErrorCode HOTEL_IOT_SECRET_UTILS_092 = new ErrorCode(1_002_097_092, "device_secret加密失败");
    // HOTEL_VERSION
    ErrorCode HOTEL_VERSION_093 = new ErrorCode(1_002_097_093, "产品分类、产品、硬件型号必须同时传入，或全部不传");
    ErrorCode HOTEL_VERSION_094 = new ErrorCode(1_002_097_094, "请先在当前版本表单上传网关 .bin 固件；网关固件只能使用固定下载地址");
    ErrorCode HOTEL_VERSION_095 = new ErrorCode(1_002_097_095, "当前不是 prod 生产环境，禁止创建或修改为 release 正式版本；请使用 test 版本");
    // HOTEL_ROOM_EXTENSION
    ErrorCode HOTEL_ROOM_EXTENSION_096 = new ErrorCode(1_002_097_096, "无权访问该门店工单");
    ErrorCode HOTEL_ROOM_EXTENSION_097 = new ErrorCode(1_002_097_097, "申请ID不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_098 = new ErrorCode(1_002_097_098, "消息ID不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_099 = new ErrorCode(1_002_097_099, "门店ID不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_100 = new ErrorCode(1_002_097_100, "申请不存在或无权限处理");
    ErrorCode HOTEL_ROOM_EXTENSION_101 = new ErrorCode(1_002_097_101, "申请已拒绝或取消，不能再次完结");
    ErrorCode HOTEL_ROOM_EXTENSION_102 = new ErrorCode(1_002_097_102, "换房工单不能直接完结，请进入入住详情选择目标房间并执行换房");
    ErrorCode HOTEL_ROOM_EXTENSION_103 = new ErrorCode(1_002_097_103, "申请状态已变化，请刷新后重试");
    ErrorCode HOTEL_ROOM_EXTENSION_104 = new ErrorCode(1_002_097_104, "续住申请订单ID不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_105 = new ErrorCode(1_002_097_105, "续住申请房间ID不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_106 = new ErrorCode(1_002_097_106, "续住时间不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_107 = new ErrorCode(1_002_097_107, "入住订单不存在、门店不匹配或房间不匹配");
    ErrorCode HOTEL_ROOM_EXTENSION_108 = new ErrorCode(1_002_097_108, "当前订单不是入住中状态，不能续住");
    ErrorCode HOTEL_ROOM_EXTENSION_109 = new ErrorCode(1_002_097_109, "当前订单离店时间为空，不能续住");
    ErrorCode HOTEL_ROOM_EXTENSION_110 = new ErrorCode(1_002_097_110, "续住工单状态已变化，请刷新后重试");
    ErrorCode HOTEL_ROOM_EXTENSION_111 = new ErrorCode(1_002_097_111, "换房成功，但通知消息发送失败");
    ErrorCode HOTEL_ROOM_EXTENSION_112 = new ErrorCode(1_002_097_112, "发票申请信息或发票ID不能为空");
    ErrorCode HOTEL_ROOM_EXTENSION_113 = new ErrorCode(1_002_097_113, "发票状态已更新，但通知消息发送失败");
    ErrorCode HOTEL_ROOM_EXTENSION_114 = new ErrorCode(1_002_097_114, "工单已处理，不能再次拒绝");
    ErrorCode HOTEL_ROOM_EXTENSION_115 = new ErrorCode(1_002_097_115, "工单已拒绝，请勿重复操作");
    ErrorCode HOTEL_ROOM_EXTENSION_116 = new ErrorCode(1_002_097_116, "工单已取消，不能拒绝");
    ErrorCode HOTEL_ROOM_EXTENSION_117 = new ErrorCode(1_002_097_117, "{}申请已同意，但小程序通知消息发送失败");
    // HOTEL_DASHBOARD
    ErrorCode HOTEL_DASHBOARD_118 = new ErrorCode(1_002_097_118, "无权访问该门店数据");
    ErrorCode HOTEL_DASHBOARD_119 = new ErrorCode(1_002_097_119, "关键词不能超过64字符");
    ErrorCode HOTEL_DASHBOARD_120 = new ErrorCode(1_002_097_120, "不支持的首页详情类型");
    ErrorCode HOTEL_DASHBOARD_121 = new ErrorCode(1_002_097_121, "无效的消息状态");
    ErrorCode HOTEL_DASHBOARD_122 = new ErrorCode(1_002_097_122, "无效的消息来源");
    ErrorCode HOTEL_DASHBOARD_123 = new ErrorCode(1_002_097_123, "无效的消息方向");
    ErrorCode HOTEL_DASHBOARD_124 = new ErrorCode(1_002_097_124, "记录ID必须大于0");
    ErrorCode HOTEL_DASHBOARD_125 = new ErrorCode(1_002_097_125, "开始时间不能晚于结束时间");
    ErrorCode HOTEL_DASHBOARD_126 = new ErrorCode(1_002_097_126, "{}长度不能超过{}字符");
    // HOTEL_ROOM
    ErrorCode HOTEL_ROOM_127 = new ErrorCode(1_002_097_127, "第{}行导入失败：房间号已在本次导入中被占用【{}】");
    ErrorCode HOTEL_ROOM_128 = new ErrorCode(1_002_097_128, "第{}行导入失败：房间别名已在本次导入中被占用【{}】");
    ErrorCode HOTEL_ROOM_129 = new ErrorCode(1_002_097_129, "第{}行导入失败：Excel 中绑定设备ID重复【{}】");
    ErrorCode HOTEL_ROOM_130 = new ErrorCode(1_002_097_130, "第{}行导入失败：房间号已存在【{}】");
    ErrorCode HOTEL_ROOM_131 = new ErrorCode(1_002_097_131, "第{}行导入失败：门店不存在【{}】");
    ErrorCode HOTEL_ROOM_132 = new ErrorCode(1_002_097_132, "第{}行导入失败：系统存在多个同名门店【{}】");
    ErrorCode HOTEL_ROOM_133 = new ErrorCode(1_002_097_133, "第{}行导入失败：所属楼栋不存在【{}】");
    ErrorCode HOTEL_ROOM_134 = new ErrorCode(1_002_097_134, "第{}行导入失败：系统存在多个同名楼栋【{}】");
    ErrorCode HOTEL_ROOM_135 = new ErrorCode(1_002_097_135, "第{}行导入失败：所属楼层不存在【{}】");
    ErrorCode HOTEL_ROOM_136 = new ErrorCode(1_002_097_136, "第{}行导入失败：系统存在多个同名楼层【{}】");
    ErrorCode HOTEL_ROOM_137 = new ErrorCode(1_002_097_137, "第{}行导入失败：房间类型不存在【{}】");
    ErrorCode HOTEL_ROOM_138 = new ErrorCode(1_002_097_138, "第{}行导入失败：系统存在多个同名房型【{}】");
    ErrorCode HOTEL_ROOM_139 = new ErrorCode(1_002_097_139, "{}");
    // HOTEL_OPERATION_LOG
    ErrorCode HOTEL_OPERATION_LOG_140 = new ErrorCode(1_002_097_140, "无权限查看当前门店的订单操作日志");
    // HOTEL_GATEWAY_EMERGENCY_UNBIND
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_141 = new ErrorCode(1_002_097_141, "请求ID已用于其他操作，不允许复用");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_142 = new ErrorCode(1_002_097_142, "操作请求ID不合法");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_143 = new ErrorCode(1_002_097_143, "绑定关系已变化，请重新打开确认窗口并检查影响范围");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_144 = new ErrorCode(1_002_097_144, "目标子设备已经删除，拒绝部分执行：{}");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_145 = new ErrorCode(1_002_097_145, "网关不存在，禁止强制解绑");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_146 = new ErrorCode(1_002_097_146, "绑定关系正在变化，未进行任何修改；请刷新后重试");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_147 = new ErrorCode(1_002_097_147, "子设备拓扑关系变更，事务已回滚：{}");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_148 = new ErrorCode(1_002_097_148, "子设备房间路由变更，事务已回滚：{}");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_149 = new ErrorCode(1_002_097_149, "强制解绑审计记录写入失败，事务已回滚");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_150 = new ErrorCode(1_002_097_150, "请提供门店、网关和有效操作模式");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_151 = new ErrorCode(1_002_097_151, "没有当前门店的访问权限");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_152 = new ErrorCode(1_002_097_152, "目标设备不是有效网关");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_153 = new ErrorCode(1_002_097_153, "网关不存在唯一有效的房间绑定，无法执行强制解绑");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_154 = new ErrorCode(1_002_097_154, "当前网关未绑定到所选门店的房间，不允许从该入口操作");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_155 = new ErrorCode(1_002_097_155, "当前房间绑定并非网关，拒绝执行");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_156 = new ErrorCode(1_002_097_156, "固定位置网关绑定已变化，请刷新列表后再操作");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_157 = new ErrorCode(1_002_097_157, "房间网关关系已变化，请刷新统计后再操作");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_158 = new ErrorCode(1_002_097_158, "请指定需要解除的门锁设备ID");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_159 = new ErrorCode(1_002_097_159, "检测到跨门店或缺少子设备ID的有效拓扑，请先处理异常数据");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_160 = new ErrorCode(1_002_097_160, "检测到跨门店或缺少子设备ID的关联路由，禁止批量解除");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_161 = new ErrorCode(1_002_097_161, "同一子设备存在重复有效拓扑，拒绝强制操作");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_162 = new ErrorCode(1_002_097_162, "同一子设备存在多条有效网关房间路由，拒绝强制操作");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_163 = new ErrorCode(1_002_097_163, "当前网关已不存在此门锁的有效平台关系，请刷新页面");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_164 = new ErrorCode(1_002_097_164, "子设备数据不存在，事务回滚");
    ErrorCode HOTEL_GATEWAY_EMERGENCY_UNBIND_165 = new ErrorCode(1_002_097_165, "无法计算关系快照");
    // HOTEL_ROOM_DEVICE_BIND
    ErrorCode HOTEL_ROOM_DEVICE_BIND_166 = new ErrorCode(1_002_097_166, "不允许通过通用编辑接口变更网关归属、身份或设备类型，请使用房间管理的正式绑定/解绑入口");
    ErrorCode HOTEL_ROOM_DEVICE_BIND_167 = new ErrorCode(1_002_097_167, "当前网关仍存在有效子设备关系，请先完成物理解绑并确认回执；如设备损坏请使用平台授权的强制解绑流程");
    // HOTEL_NFC_SCHEME
    ErrorCode HOTEL_NFC_SCHEME_168 = new ErrorCode(1_002_097_168, "一机一码模式必须填写标签SN；当前业务如需所有同型号设备共用一个标签内容，请切换为“一型一码”。");
    ErrorCode HOTEL_NFC_SCHEME_169 = new ErrorCode(1_002_097_169, "获取微信access_token失败，请检查 wx.nfc-miniapp.appid / wx.nfc-miniapp.secret 配置是否正确，以及服务器是否能访问 api.weixin.qq.com");
    ErrorCode HOTEL_NFC_SCHEME_170 = new ErrorCode(1_002_097_170, "{}");
    ErrorCode HOTEL_NFC_SCHEME_171 = new ErrorCode(1_002_097_171, "生成NFC Scheme失败，请稍后重试");
    ErrorCode HOTEL_NFC_SCHEME_172 = new ErrorCode(1_002_097_172, "未配置 wx.nfc-miniapp.appid，不能生成NFC Scheme");
    ErrorCode HOTEL_NFC_SCHEME_173 = new ErrorCode(1_002_097_173, "未配置 wx.nfc-miniapp.secret，不能生成NFC Scheme");
    ErrorCode HOTEL_NFC_SCHEME_174 = new ErrorCode(1_002_097_174, "小程序页面path不能为空");
    ErrorCode HOTEL_NFC_SCHEME_175 = new ErrorCode(1_002_097_175, "小程序页面path不能携带query参数，请把参数放到query字段");
    ErrorCode HOTEL_NFC_SCHEME_176 = new ErrorCode(1_002_097_176, "小程序页面path不要以 / 开头，例如 pages/main/main");
    ErrorCode HOTEL_NFC_SCHEME_177 = new ErrorCode(1_002_097_177, "query超过微信限制1024字符，请缩短参数");
    ErrorCode HOTEL_NFC_SCHEME_178 = new ErrorCode(1_002_097_178, "query不要以 ? 开头，请使用 k1=v1&k2=v2 格式");
    ErrorCode HOTEL_NFC_SCHEME_179 = new ErrorCode(1_002_097_179, "codeMode只能是 MODEL（一型一码）或 DEVICE（一机一码）");
    ErrorCode HOTEL_NFC_SCHEME_180 = new ErrorCode(1_002_097_180, "envVersion只能是 release、trial 或 develop");
    // HOTEL_STORE_GATEWAY_POSITION_MANAGE
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_181 = new ErrorCode(1_002_097_181, "当前账号无该门店操作权限");
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_182 = new ErrorCode(1_002_097_182, "搜索关键词过长");
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_183 = new ErrorCode(1_002_097_183, "在线状态不合法");
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_184 = new ErrorCode(1_002_097_184, "网关类型不合法");
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_185 = new ErrorCode(1_002_097_185, "仅支持全部类型、WiFi 网关或蓝牙网关");
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_186 = new ErrorCode(1_002_097_186, "请输入 4 至 100 位 MAC、SN、设备名称或产品名称");
    ErrorCode HOTEL_STORE_GATEWAY_POSITION_MANAGE_187 = new ErrorCode(1_002_097_187, "网关绑定已改变，请刷新后操作");
    // HOTEL_BEANCOMM_OPEN
    ErrorCode HOTEL_BEANCOMM_OPEN_188 = new ErrorCode(1_002_097_188, "10字节A4干接点开门指令长度错误，实际={}字节，data={}");
    ErrorCode HOTEL_BEANCOMM_OPEN_189 = new ErrorCode(1_002_097_189, "9字节A0对时指令长度错误，实际={}字节，data={}");
    // HOTEL_BEANCOMM_NOTIFY
    ErrorCode HOTEL_BEANCOMM_NOTIFY_190 = new ErrorCode(1_002_097_190, "RCU网关通知 rawBody 为空，无法验签");
    ErrorCode HOTEL_BEANCOMM_NOTIFY_191 = new ErrorCode(1_002_097_191, "RCU网关通知签名头缺失");
    ErrorCode HOTEL_BEANCOMM_NOTIFY_192 = new ErrorCode(1_002_097_192, "RCU网关通知 AppId 不匹配");
    ErrorCode HOTEL_BEANCOMM_NOTIFY_193 = new ErrorCode(1_002_097_193, "RCU网关通知 timestamp 格式错误");
    ErrorCode HOTEL_BEANCOMM_NOTIFY_194 = new ErrorCode(1_002_097_194, "RCU网关通知 timestamp 超过允许范围");
    ErrorCode HOTEL_BEANCOMM_NOTIFY_195 = new ErrorCode(1_002_097_195, "RCU网关通知签名错误");
    // HOTEL_CHAT_RECORD
    ErrorCode HOTEL_CHAT_RECORD_196 = new ErrorCode(1_002_097_196, "消息ID不能为空");
    ErrorCode HOTEL_CHAT_RECORD_197 = new ErrorCode(1_002_097_197, "门店ID不能为空");
    ErrorCode HOTEL_CHAT_RECORD_198 = new ErrorCode(1_002_097_198, "消息不存在或不属于当前门店");
    ErrorCode HOTEL_CHAT_RECORD_199 = new ErrorCode(1_002_097_199, "消息不存在、状态异常，或不属于当前门店");
    // HOTEL_WORK_ORDER_ROOM_LOCATION
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_200 = new ErrorCode(1_002_097_200, "房间不存在或不属于当前门店");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_201 = new ErrorCode(1_002_097_201, "已在处理中，不能重复申请");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_202 = new ErrorCode(1_002_097_202, "保存客需工单失败");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_203 = new ErrorCode(1_002_097_203, "保存聊天记录失败");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_204 = new ErrorCode(1_002_097_204, "门店ID不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_205 = new ErrorCode(1_002_097_205, "手机号不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_206 = new ErrorCode(1_002_097_206, "聊天记录ID不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_207 = new ErrorCode(1_002_097_207, "请求参数不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_208 = new ErrorCode(1_002_097_208, "订单ID不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_209 = new ErrorCode(1_002_097_209, "房间ID不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_210 = new ErrorCode(1_002_097_210, "客需类型不能为空");
    ErrorCode HOTEL_WORK_ORDER_ROOM_LOCATION_211 = new ErrorCode(1_002_097_211, "提交人手机号不能为空");
    // HOTEL_REMOTE_UNLOCK_ACK_REGISTRY
    ErrorCode HOTEL_REMOTE_UNLOCK_ACK_REGISTRY_212 = new ErrorCode(1_002_097_212, "duplicate pending BLE command sequence");
    // HOTEL_GATEWAY_SIMULATED_UPLINK_PUBLISH
    ErrorCode HOTEL_GATEWAY_SIMULATED_UPLINK_PUBLISH_213 = new ErrorCode(1_002_097_213, "生产模拟上报需要 MQTT 5 User Properties 关联模拟消息，当前客户端协议不支持");
    // HOTEL_GATEWAY_LOG_CAPTURE
    ErrorCode HOTEL_GATEWAY_LOG_CAPTURE_214 = new ErrorCode(1_002_097_214, "Gateway audit environment must be explicitly dev/test/prod");
    ErrorCode HOTEL_GATEWAY_LOG_CAPTURE_215 = new ErrorCode(1_002_097_215, "MongoDB网关审计日志写入失败，已阻止本次网关操作");
    ErrorCode HOTEL_GATEWAY_LOG_CAPTURE_216 = new ErrorCode(1_002_097_216, "收到模拟标记但找不到对应 MongoDB 模拟发布记录，已阻止真实业务处理");
    ErrorCode HOTEL_GATEWAY_LOG_CAPTURE_217 = new ErrorCode(1_002_097_217, "SHA-256 is not available");
    // HOTEL_GATEWAY_LOG_QUERY
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_219 = new ErrorCode(1_002_097_219, "无权查看未归属网关审计日志");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_220 = new ErrorCode(1_002_097_220, "无权操作当前门店");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_221 = new ErrorCode(1_002_097_221, "资源不存在或无权限");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_222 = new ErrorCode(1_002_097_222, "记录不存在或无权限");
    // HOTEL_IOT_OTA_FIRMWARE_COMPAT
    ErrorCode HOTEL_IOT_OTA_FIRMWARE_COMPAT_223 = new ErrorCode(1_002_097_223, "产品不能为空");
    ErrorCode HOTEL_IOT_OTA_FIRMWARE_COMPAT_224 = new ErrorCode(1_002_097_224, "版本号不能为空");
    ErrorCode HOTEL_IOT_OTA_FIRMWARE_COMPAT_225 = new ErrorCode(1_002_097_225, "固件文件不能为空");
    ErrorCode HOTEL_IOT_OTA_FIRMWARE_COMPAT_226 = new ErrorCode(1_002_097_226, "产品没有绑定有效的产品分类/硬件型号，不能创建OTA固件");
    // HOTEL_SELF_GATEWAY_LOCK_LOG_PROJECTION
    ErrorCode HOTEL_SELF_GATEWAY_LOCK_LOG_PROJECTION_227 = new ErrorCode(1_002_097_227, "Mongo日志不存在，禁止生成飞房告警");
    // HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER
    ErrorCode HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_228 = new ErrorCode(1_002_097_228, "C4/01数据非有效HEX");
    ErrorCode HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_229 = new ErrorCode(1_002_097_229, "C4/01缺失门锁MAC或BLE报文");
    ErrorCode HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_230 = new ErrorCode(1_002_097_230, "B0长度必须是19B，实际{}");
    ErrorCode HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_231 = new ErrorCode(1_002_097_231, "B0报文内MAC与C4/01门锁MAC不一致");
    ErrorCode HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_232 = new ErrorCode(1_002_097_232, "B1长度必须是20B，实际{}");
    // HOTEL_DOWNLINK_COMMAND_CONTEXT
    ErrorCode HOTEL_DOWNLINK_COMMAND_CONTEXT_233 = new ErrorCode(1_002_097_233, "只允许构建0x50下行帧日志上下文");
    // HOTEL_LKL_GATEWAY_MQTT_UPSTREAM_MESSAGE_HANDLER
    ErrorCode HOTEL_LKL_GATEWAY_MQTT_UPSTREAM_MESSAGE_HANDLER_234 = new ErrorCode(1_002_097_234, "MQTT上行业务重试被中断");
    // HOTEL_UPLINK_EVENT_LOG
    ErrorCode HOTEL_UPLINK_EVENT_LOG_235 = new ErrorCode(1_002_097_235, "同一会话logId已被不同原始报文使用；需要核对硬件流水号，若确属合法新事件则应用V2帧指纹唯一键");
    ErrorCode HOTEL_UPLINK_EVENT_LOG_236 = new ErrorCode(1_002_097_236, "上行事件撞到非幂等数据库唯一约束，请检查实际索引及冲突记录");
    // HOTEL_GATEWAY_ONLINE_GUARD
    ErrorCode HOTEL_GATEWAY_ONLINE_GUARD_237 = new ErrorCode(1_002_097_237, "{}");
    // HOTEL_GATEWAY_HEARTBEAT
    ErrorCode HOTEL_GATEWAY_HEARTBEAT_238 = new ErrorCode(1_002_097_238, "心跳会话刷新失败: sessionId={}");
    ErrorCode HOTEL_GATEWAY_HEARTBEAT_239 = new ErrorCode(1_002_097_239, "心跳ACK缺少 productKey/gatewayMac");
    ErrorCode HOTEL_GATEWAY_HEARTBEAT_240 = new ErrorCode(1_002_097_240, "心跳ACK发布失败: gatewayMac={}, topic={}");
    // HOTEL_MQTT_SHARED_SUBSCRIPTION_ENVIRONMENT_GUARD
    ErrorCode HOTEL_MQTT_SHARED_SUBSCRIPTION_ENVIRONMENT_GUARD_241 = new ErrorCode(1_002_097_241, "{}");
    // HOTEL_SELF_IOT_COMMAND_RECORD
    ErrorCode HOTEL_SELF_IOT_COMMAND_RECORD_242 = new ErrorCode(1_002_097_242, "command不能为空");
    ErrorCode HOTEL_SELF_IOT_COMMAND_RECORD_243 = new ErrorCode(1_002_097_243, "protocolCommandId不能为空");
    ErrorCode HOTEL_SELF_IOT_COMMAND_RECORD_244 = new ErrorCode(1_002_097_244, "gatewayMac不能为空");
    ErrorCode HOTEL_SELF_IOT_COMMAND_RECORD_245 = new ErrorCode(1_002_097_245, "commandType不能为空");
    ErrorCode HOTEL_SELF_IOT_COMMAND_RECORD_246 = new ErrorCode(1_002_097_246, "deviceId不能为空，正式业务命令必须关联设备主数据");
    ErrorCode HOTEL_SELF_IOT_COMMAND_RECORD_247 = new ErrorCode(1_002_097_247, "deviceMac不能为空");
    // HOTEL_GATEWAY_COMMAND_ID_GENERATOR
    ErrorCode HOTEL_GATEWAY_COMMAND_ID_GENERATOR_248 = new ErrorCode(1_002_097_248, "无法生成不冲突的4字节MQTT commandId: gatewayMac={}");
    ErrorCode HOTEL_GATEWAY_COMMAND_ID_GENERATOR_249 = new ErrorCode(1_002_097_249, "commandId必须是0~4294967295的4字节无符号整数: {}");
    ErrorCode HOTEL_GATEWAY_COMMAND_ID_GENERATOR_250 = new ErrorCode(1_002_097_250, "当前网关commandId已存在，拒绝产生ACK歧义: gatewayMac={}, commandId={}");
    ErrorCode HOTEL_GATEWAY_COMMAND_ID_GENERATOR_251 = new ErrorCode(1_002_097_251, "gatewayMac不能为空");
    ErrorCode HOTEL_GATEWAY_COMMAND_ID_GENERATOR_252 = new ErrorCode(1_002_097_252, "gatewayMac必须为12位HEX: {}");
    // HOTEL_GATEWAY_CHINA_TIME_SYNC
    ErrorCode HOTEL_GATEWAY_CHINA_TIME_SYNC_253 = new ErrorCode(1_002_097_253, "F1/0A 中国时间编码超出 4B 无符号范围");
    ErrorCode HOTEL_GATEWAY_CHINA_TIME_SYNC_254 = new ErrorCode(1_002_097_254, "中国区MQTT时间编码不合法");
    // HOTEL_GATEWAY_COMMAND
    ErrorCode HOTEL_GATEWAY_COMMAND_255 = new ErrorCode(1_002_097_255, "请求gatewayMac与payloadHex内gatewayMac不一致: request={}, payload={}");
    ErrorCode HOTEL_GATEWAY_COMMAND_256 = new ErrorCode(1_002_097_256, "请求commandId与payloadHex内commandId不一致: request={}, frame={}");
    ErrorCode HOTEL_GATEWAY_COMMAND_257 = new ErrorCode(1_002_097_257, "payloadHex为空时cmdTypeHex/cmdSubTypeHex不能为空");
    ErrorCode HOTEL_GATEWAY_COMMAND_258 = new ErrorCode(1_002_097_258, "contentHex与contentText只能填写一个");
    ErrorCode HOTEL_GATEWAY_COMMAND_259 = new ErrorCode(1_002_097_259, "F1/0A payloadHex 的北京时间编码 content 必须为4字节");
    ErrorCode HOTEL_GATEWAY_COMMAND_260 = new ErrorCode(1_002_097_260, "F1/0A payloadHex 中的北京时间编码已偏离当前时间 {} 秒；应使用 UTC + 28800 的 4B 编码，建议使用结构化 cmdTypeHex/cmdSubTypeHex 自动生成");
    ErrorCode HOTEL_GATEWAY_COMMAND_261 = new ErrorCode(1_002_097_261, "请求commandId与frameHex内commandId不一致: request={}, frame={}");
    ErrorCode HOTEL_GATEWAY_COMMAND_262 = new ErrorCode(1_002_097_262, "command request不能为空");
    ErrorCode HOTEL_GATEWAY_COMMAND_263 = new ErrorCode(1_002_097_263, "gatewayMac不能为空");
    ErrorCode HOTEL_GATEWAY_COMMAND_264 = new ErrorCode(1_002_097_264, "commandType不能为空");
    ErrorCode HOTEL_GATEWAY_COMMAND_265 = new ErrorCode(1_002_097_265, "action不能为空");
    ErrorCode HOTEL_GATEWAY_COMMAND_266 = new ErrorCode(1_002_097_266, "MAC必须为12位HEX: {}");
    // HOTEL_COMMAND_ACK_MATCHER
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_267 = new ErrorCode(1_002_097_267, "F0/04命令上下文JSON不可解析：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_268 = new ErrorCode(1_002_097_268, "绑定成功回执与当前拓扑冲突，拒绝把命令提交成成功：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_269 = new ErrorCode(1_002_097_269, "门锁已被其它网关占用，拒绝提交绑定ACK：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_270 = new ErrorCode(1_002_097_270, "正式F004绑定确认时门锁业务归属已经失效：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_271 = new ErrorCode(1_002_097_271, "非正式F004命令不得创建正式拓扑：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_272 = new ErrorCode(1_002_097_272, "绑定成功ACK缺少合法的预留槽位：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_273 = new ErrorCode(1_002_097_273, "网关槽位已被其它门锁占用，拒绝提交绑定ACK：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_274 = new ErrorCode(1_002_097_274, "绑定成功ACK的门锁不存在：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_275 = new ErrorCode(1_002_097_275, "待确认拓扑已变化，拒绝提交绑定ACK：{}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_276 = new ErrorCode(1_002_097_276, "解绑ACK命中的拓扑已切换到其它网关，拒绝误删：commandNo={}, currentGateway={}, ackGateway={}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_277 = new ErrorCode(1_002_097_277, "解绑ACK到达时子设备已绑定其它网关，拒绝清除新关系：commandNo={}, currentGateway={}, ackGateway={}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_278 = new ErrorCode(1_002_097_278, "解绑ACK清除房间网关关系失败，关系可能并发变化：commandNo={}, childBindId={}");
    ErrorCode HOTEL_COMMAND_ACK_MATCHER_279 = new ErrorCode(1_002_097_279, "解绑ACK删除拓扑失败：commandNo={}, childId={}");
    // HOTEL_MQTT_DEBUG_F004_RELATION
    ErrorCode HOTEL_MQTT_DEBUG_F004_RELATION_280 = new ErrorCode(1_002_097_280, "{}");
    ErrorCode HOTEL_MQTT_DEBUG_F004_RELATION_281 = new ErrorCode(1_002_097_281, "F0/04绑定commandId不能为空");
    ErrorCode HOTEL_MQTT_DEBUG_F004_RELATION_282 = new ErrorCode(1_002_097_282, "F0/04解绑commandId不能为空");
    ErrorCode HOTEL_MQTT_DEBUG_F004_RELATION_283 = new ErrorCode(1_002_097_283, "F0/04调试关系读取失败");
    ErrorCode HOTEL_MQTT_DEBUG_F004_RELATION_284 = new ErrorCode(1_002_097_284, "{} 必须为12位HEX MAC");
    // HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_285 = new ErrorCode(1_002_097_285, "F1/09 请先选择版本管理中的目标固件");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_286 = new ErrorCode(1_002_097_286, "F1/09 目标固件不存在、已禁用或不是产品固件: versionId={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_287 = new ErrorCode(1_002_097_287, "F1/09 仅允许选择网关固件，当前 version.deviceType={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_288 = new ErrorCode(1_002_097_288, "F1/09 固件硬件型号与当前网关不匹配: gateway.deviceModel={}, version.deviceModel={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_289 = new ErrorCode(1_002_097_289, "目标固件缺少固件版本号: versionId={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_290 = new ErrorCode(1_002_097_290, "目标固件缺少下载URL: versionId={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_291 = new ErrorCode(1_002_097_291, "F1/09 固件下载地址不可用，已阻止下发，HTTP状态：{}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_292 = new ErrorCode(1_002_097_292, "F1/09 请先输入目标协议版本并选择匹配固件");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_293 = new ErrorCode(1_002_097_293, "F1/09 手工输入协议版本与版本记录不一致: input={}, version.protocol={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_294 = new ErrorCode(1_002_097_294, "F1/09 请先输入目标deviceModel并选择匹配固件");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_295 = new ErrorCode(1_002_097_295, "F1/09 手工输入deviceModel与版本记录不一致: input={}, version.deviceModel={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_296 = new ErrorCode(1_002_097_296, "firmwareId不能为空");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_297 = new ErrorCode(1_002_097_297, "目标固件不存在、已禁用或不是产品固件: versionId={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_298 = new ErrorCode(1_002_097_298, "仅允许检测网关固件，当前 version.deviceType={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_299 = new ErrorCode(1_002_097_299, "固件记录已失效: versionId={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_300 = new ErrorCode(1_002_097_300, "固件下载地址不可用，HTTP状态：{}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_301 = new ErrorCode(1_002_097_301, "versionHex不能为空");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_302 = new ErrorCode(1_002_097_302, "versionHex必须为1字节HEX，例如35");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_303 = new ErrorCode(1_002_097_303, "只支持HTTP/HTTPS固件下载地址");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_304 = new ErrorCode(1_002_097_304, "version.deviceModel与当前网关硬件型号不一致");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_305 = new ErrorCode(1_002_097_305, "缺少固件版本号");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_306 = new ErrorCode(1_002_097_306, "缺少固件下载URL");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_307 = new ErrorCode(1_002_097_307, "version.protocol与输入目标协议版本不一致");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_308 = new ErrorCode(1_002_097_308, "version.deviceModel与输入硬件型号不一致");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_309 = new ErrorCode(1_002_097_309, "当前MAC在h_device中不是网关设备: deviceType={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_310 = new ErrorCode(1_002_097_310, "固件产品类型与当前网关不匹配: firmware={}, gateway={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_311 = new ErrorCode(1_002_097_311, "当前网关产品无法识别为WiFi/蓝牙网关，且固件产品名称不一致");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_312 = new ErrorCode(1_002_097_312, "当前网关未入库，无法自动确定硬件型号: gatewayMac={}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_313 = new ErrorCode(1_002_097_313, "当前网关未维护硬件型号 hardwareVersion/deviceModel，无法匹配F1/09固件");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_314 = new ErrorCode(1_002_097_314, "gatewayMac不能为空");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_315 = new ErrorCode(1_002_097_315, "gatewayMac必须为12位HEX: {}");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_316 = new ErrorCode(1_002_097_316, "deviceModel不能为空");
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_317 = new ErrorCode(1_002_097_317, "F1/09 deviceModel必须为1字节HEX，例如67");
    // HOTEL_GATEWAY_PHYSICAL_BINDING
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_318 = new ErrorCode(1_002_097_318, "请选择网关和1~20把门锁");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_319 = new ErrorCode(1_002_097_319, "门锁设备ID不能重复");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_320 = new ErrorCode(1_002_097_320, "网关缺少有效MQTT认证身份，不能建立物理关系");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_321 = new ErrorCode(1_002_097_321, "门锁不存在或已删除：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_322 = new ErrorCode(1_002_097_322, "网关不能绑定自己");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_323 = new ErrorCode(1_002_097_323, "网关和门锁必须归属同一门店");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_324 = new ErrorCode(1_002_097_324, "门锁已经属于其它网关：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_325 = new ErrorCode(1_002_097_325, "门锁已与当前网关完成绑定，请勿重复绑定：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_326 = new ErrorCode(1_002_097_326, "门锁存在非BLE直连的历史待确认关系，请核实后再绑定：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_327 = new ErrorCode(1_002_097_327, "门锁房间路由已关联其它网关：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_328 = new ErrorCode(1_002_097_328, "未找到当前网关的已确认BLE门锁关系，不允许解绑：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_329 = new ErrorCode(1_002_097_329, "门锁在网关{}存在未完成的F0/04命令：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_330 = new ErrorCode(1_002_097_330, "门锁已有未结束的F0/04操作：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_331 = new ErrorCode(1_002_097_331, "网关已删除，无法下发F0/04");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_332 = new ErrorCode(1_002_097_332, "存在无效的待确认F0/04槽位预留，拒绝继续绑定：{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_333 = new ErrorCode(1_002_097_333, "未生成可追踪的正式MQTT命令，禁止报告成功");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_334 = new ErrorCode(1_002_097_334, "网关已绑定拓扑的BLE槽位无效，请先清理历史脏数据");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_335 = new ErrorCode(1_002_097_335, "网关F0/04直连槽位已满（最多{}把门锁）");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_336 = new ErrorCode(1_002_097_336, "解绑缺少合法的已确认拓扑槽位，请先核查设备关系");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_337 = new ErrorCode(1_002_097_337, "旧待确认拓扑槽位不合法，必须人工核对后恢复");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_338 = new ErrorCode(1_002_097_338, "网关存在不可解析的待执行F0/04命令，停止槽位分配，避免串锁");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_339 = new ErrorCode(1_002_097_339, "正式门锁绑定命令不存在");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_340 = new ErrorCode(1_002_097_340, "无权查看当前绑定命令");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_341 = new ErrorCode(1_002_097_341, "{}");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_342 = new ErrorCode(1_002_097_342, "设备MAC必须是12位HEX");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_343 = new ErrorCode(1_002_097_343, "设备型号不存在或被禁用");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_344 = new ErrorCode(1_002_097_344, "{}尚未建立有效的业务归属绑定");
    ErrorCode HOTEL_GATEWAY_PHYSICAL_BINDING_345 = new ErrorCode(1_002_097_345, "{}不在当前用户门店权限内");
    // HOTEL_APP_GATEWAY_MQTT_COMMAND
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_346 = new ErrorCode(1_002_097_346, "不支持的网关协议指令");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_347 = new ErrorCode(1_002_097_347, "F0/04必须使用/f0/04/bind或/f0/04/unbind，禁止绕过物理绑定业务服务");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_348 = new ErrorCode(1_002_097_348, "F1/09必须使用/f1/09，提供versionId由OTA业务服务验证固件");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_349 = new ErrorCode(1_002_097_349, "此指令可能导致断电、重启或恢复出厂，必须confirmHighRisk=true");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_350 = new ErrorCode(1_002_097_350, "命令不存在或无权限查看");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_351 = new ErrorCode(1_002_097_351, "storeId/gatewayDeviceId不能为空");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_352 = new ErrorCode(1_002_097_352, "当前账号无该门店操作权限");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_353 = new ErrorCode(1_002_097_353, "网关不存在、未绑定或不属于当前门店");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_354 = new ErrorCode(1_002_097_354, "网关设备主数据无效或MAC不一致");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_355 = new ErrorCode(1_002_097_355, "F3/01必须传入targetDeviceId");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_356 = new ErrorCode(1_002_097_356, "目标门锁未与本门店网关建立有效业务绑定");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_357 = new ErrorCode(1_002_097_357, "F0/05的slotNo+targetMac不能与contentHex/text混用");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_358 = new ErrorCode(1_002_097_358, "contentHex与contentText只能选择一个");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_359 = new ErrorCode(1_002_097_359, "只有F0/01、02、03支持contentText");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_360 = new ErrorCode(1_002_097_360, "协议content不得超过255B");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_361 = new ErrorCode(1_002_097_361, "F0/05槽位只允许01~2A");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_362 = new ErrorCode(1_002_097_362, "F0/08读卡扇区仅00~0F");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_363 = new ErrorCode(1_002_097_363, "不支持F0/{}");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_364 = new ErrorCode(1_002_097_364, "F1/01 content必须为1B或5B");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_365 = new ErrorCode(1_002_097_365, "F1/01取电标记必须00或01");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_366 = new ErrorCode(1_002_097_366, "F1/08语音序号仅01~FF");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_367 = new ErrorCode(1_002_097_367, "F1/09必须通过OTA业务接口发送");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_368 = new ErrorCode(1_002_097_368, "F2/02仅支持已定义F0配置项01~1A，如F001");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_369 = new ErrorCode(1_002_097_369, "不支持F2子类型");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_370 = new ErrorCode(1_002_097_370, "{}");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_371 = new ErrorCode(1_002_097_371, "content值不在协议允许范围内：{}");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_372 = new ErrorCode(1_002_097_372, "{}不能为空，UTF-8编码最长{}字节");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_373 = new ErrorCode(1_002_097_373, "contentHex必须是偶数位的合法HEX字符");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_374 = new ErrorCode(1_002_097_374, "设备MAC不能为空");
    ErrorCode HOTEL_APP_GATEWAY_MQTT_COMMAND_375 = new ErrorCode(1_002_097_375, "MAC必须是12位HEX");
    // HOTEL_IOT_THING_MODEL_MANAGEMENT
    ErrorCode HOTEL_IOT_THING_MODEL_MANAGEMENT_376 = new ErrorCode(1_002_097_376, "物模型不存在");
    // HOTEL_IOT_DEVICE_GROUP_MANAGEMENT
    ErrorCode HOTEL_IOT_DEVICE_GROUP_MANAGEMENT_377 = new ErrorCode(1_002_097_377, "设备分组不存在");
    // HOTEL_IOT_DEVICE_MANAGEMENT
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_378 = new ErrorCode(1_002_097_378, "必须指定有效的门店ID及房间ID");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_379 = new ErrorCode(1_002_097_379, "房间当前未绑定网关，请先在设备统计绑定网关");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_380 = new ErrorCode(1_002_097_380, "房间关联的设备不是有效网关，请检查设备类型和型号");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_381 = new ErrorCode(1_002_097_381, "网关房间归属已发生变化，请刷新设备统计后重试");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_382 = new ErrorCode(1_002_097_382, "设备创建后禁止直接切换产品/硬件型号，请新建设备或走设备迁移流程");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_383 = new ErrorCode(1_002_097_383, "导入行不能为空");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_384 = new ErrorCode(1_002_097_384, "ProductKey 不能为空");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_385 = new ErrorCode(1_002_097_385, "ProductKey 不存在：{}");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_386 = new ErrorCode(1_002_097_386, "设备MAC不能为空");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_387 = new ErrorCode(1_002_097_387, "同批次不能混合BLE门锁与逻辑子设备，请分两次执行以免MQTT与平台事务状态不一致");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_388 = new ErrorCode(1_002_097_388, "BLE直连门锁必须使用正式MQTT物理绑定，禁止仅平台绑定");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_389 = new ErrorCode(1_002_097_389, "网关不存在，无法锁定F0/04业务操作");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_390 = new ErrorCode(1_002_097_390, "正式F004绑定要求门锁先建立业务归属，不允许库存门锁直接绑定");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_391 = new ErrorCode(1_002_097_391, "当前门锁已经物理绑定成功，不能重复添加，请先解绑");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_392 = new ErrorCode(1_002_097_392, "BLE直连门锁尚未建立子设备业务绑定，无法下发F004；请先完成门锁自身归属，或使用设备级调试指令");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_393 = new ErrorCode(1_002_097_393, "BLE直连绑定必须下发设备侧配置，sendConfigCommand 不能为 false");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_394 = new ErrorCode(1_002_097_394, "批量解绑不能混合BLE直连门锁与逻辑子设备，请分两次执行");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_395 = new ErrorCode(1_002_097_395, "BLE直连门锁解绑必须等待正式MQTT的C5/02回执");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_396 = new ErrorCode(1_002_097_396, "当前网关不存在目标门锁的有效关系，禁止静默解绑：{}");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_397 = new ErrorCode(1_002_097_397, "常规设备管理禁止绕过MQTT仅删除正式物理拓扑");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_398 = new ErrorCode(1_002_097_398, "当前门锁还未确认物理绑定成功，不允许普通解绑");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_399 = new ErrorCode(1_002_097_399, "BLE直连解绑缺少子设备业务绑定，无法创建可追踪的unbind_child事务");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_400 = new ErrorCode(1_002_097_400, "BLE直连解绑必须先下发设备侧解绑指令，sendConfigCommand 不能为 false");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_401 = new ErrorCode(1_002_097_401, "解除网关关系失败：房间设备绑定已发生变化，childBindId={}");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_402 = new ErrorCode(1_002_097_402, "gatewayId不能为空");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_403 = new ErrorCode(1_002_097_403, "网关尚未归属门店/楼栋/楼层/房间，不能绑定或解绑门锁");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_404 = new ErrorCode(1_002_097_404, "网关没有可用的MQTT productKey");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_405 = new ErrorCode(1_002_097_405, "门锁已有未完成的F0/04指令：{}");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_406 = new ErrorCode(1_002_097_406, "正式私有协议下行要求设备已绑定房间");
    ErrorCode HOTEL_IOT_DEVICE_MANAGEMENT_407 = new ErrorCode(1_002_097_407, "当前设备使用私有二进制协议：真实下行必须携带 cmdType、cmdSubType，以及 contentHex/contentText；普通物模型属性设置只作为管理模型，不能伪造物理指令");
    // HOTEL_MQTT_DEBUG_DEVICE_IDENTITY
    ErrorCode HOTEL_MQTT_DEBUG_DEVICE_IDENTITY_408 = new ErrorCode(1_002_097_408, "{}");
    // HOTEL_APP_LOCK
    ErrorCode HOTEL_APP_LOCK_409 = new ErrorCode(1_002_097_409, "不支持的指令码: {}");
    ErrorCode HOTEL_APP_LOCK_410 = new ErrorCode(1_002_097_410, "门店不存在: {}");
    ErrorCode HOTEL_APP_LOCK_411 = new ErrorCode(1_002_097_411, "卡扇区未设置或配置错误，请在门店配置中设置（0-15）");
    ErrorCode HOTEL_APP_LOCK_412 = new ErrorCode(1_002_097_412, "卡扇区密码未设置，请在门店配置中设置");
    ErrorCode HOTEL_APP_LOCK_413 = new ErrorCode(1_002_097_413, "客户基准ID未设置，请先在门店配置中设置");
    ErrorCode HOTEL_APP_LOCK_414 = new ErrorCode(1_002_097_414, "通卡基准ID未设置，请先在门店配置中设置");
    ErrorCode HOTEL_APP_LOCK_415 = new ErrorCode(1_002_097_415, "楼层卡基准ID未设置，请先在门店配置中设置");
    ErrorCode HOTEL_APP_LOCK_416 = new ErrorCode(1_002_097_416, "楼栋楼层标识需要 buildId-floorId 格式的参数");
    ErrorCode HOTEL_APP_LOCK_417 = new ErrorCode(1_002_097_417, "楼栋不存在: buildId={}");
    ErrorCode HOTEL_APP_LOCK_418 = new ErrorCode(1_002_097_418, "楼层不存在: floorId={}");
    ErrorCode HOTEL_APP_LOCK_419 = new ErrorCode(1_002_097_419, "shopId必须是12位HEX: {}");
    ErrorCode HOTEL_APP_LOCK_420 = new ErrorCode(1_002_097_420, "房间ID和门店ID不能为空");
    ErrorCode HOTEL_APP_LOCK_421 = new ErrorCode(1_002_097_421, "房间不存在");
    ErrorCode HOTEL_APP_LOCK_422 = new ErrorCode(1_002_097_422, "门店不存在");
    // HOTEL_CARD
    ErrorCode HOTEL_CARD_423 = new ErrorCode(1_002_097_423, "门店ID不能为空");
    ErrorCode HOTEL_CARD_424 = new ErrorCode(1_002_097_424, "通卡类型不能为空");
    ErrorCode HOTEL_CARD_425 = new ErrorCode(1_002_097_425, "门店不存在");
    ErrorCode HOTEL_CARD_426 = new ErrorCode(1_002_097_426, "不支持的通卡类型: {}");
    // HOTEL_APP_CHAT_RECORD
    ErrorCode HOTEL_APP_CHAT_RECORD_427 = new ErrorCode(1_002_097_427, "消息ID不能为空");
    ErrorCode HOTEL_APP_CHAT_RECORD_428 = new ErrorCode(1_002_097_428, "门店ID不能为空");
    ErrorCode HOTEL_APP_CHAT_RECORD_429 = new ErrorCode(1_002_097_429, "消息不存在或不属于当前门店");
    ErrorCode HOTEL_APP_CHAT_RECORD_430 = new ErrorCode(1_002_097_430, "消息不存在、状态异常，或不属于当前门店");
    // HOTEL_APP_WORK_ORDER_ROOM_LOCATION
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_431 = new ErrorCode(1_002_097_431, "房间不存在或不属于当前门店");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_432 = new ErrorCode(1_002_097_432, "已在处理中，不能重复申请");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_433 = new ErrorCode(1_002_097_433, "保存客需工单失败");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_434 = new ErrorCode(1_002_097_434, "保存聊天记录失败");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_435 = new ErrorCode(1_002_097_435, "门店ID不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_436 = new ErrorCode(1_002_097_436, "手机号不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_437 = new ErrorCode(1_002_097_437, "聊天记录ID不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_438 = new ErrorCode(1_002_097_438, "请求参数不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_439 = new ErrorCode(1_002_097_439, "订单ID不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_440 = new ErrorCode(1_002_097_440, "房间ID不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_441 = new ErrorCode(1_002_097_441, "客需类型不能为空");
    ErrorCode HOTEL_APP_WORK_ORDER_ROOM_LOCATION_442 = new ErrorCode(1_002_097_442, "提交人手机号不能为空");
    // HOTEL_LKL_GATEWAY_BLE
    ErrorCode HOTEL_LKL_GATEWAY_BLE_443 = new ErrorCode(1_002_097_443, "apply_config 未指定 F004 子设备配置，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_444 = new ErrorCode(1_002_097_444, "{} 必须提供真实门锁BLE协议payload：lockCommandHex/bleCommandHex；不能只发送门锁MAC");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_445 = new ErrorCode(1_002_097_445, "{} 的门锁BLE协议payload不能为空");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_446 = new ErrorCode(1_002_097_446, "协议文档未确认F1/01对子设备的MAC寻址格式，已禁止自动拼接MAC+state");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_447 = new ErrorCode(1_002_097_447, "当前协议PDF只定义网关/WIFI主控F1/09 OTA，未定义子设备OTA寻址/透传格式；已禁止误发升级指令");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_448 = new ErrorCode(1_002_097_448, "当前action没有默认MQTT协议映射，请在payload中传frameHex，或传cmdTypeHex/cmdSubTypeHex/contentHex: action={}");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_449 = new ErrorCode(1_002_097_449, "F3/01门锁透传命令不能为空");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_450 = new ErrorCode(1_002_097_450, "F3/01门锁透传命令超过249字节，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_451 = new ErrorCode(1_002_097_451, "F3/01必须包含目标门锁MAC(6B)和完整门锁内部指令，不能只发送MAC");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_452 = new ErrorCode(1_002_097_452, "F3/01 content不能超过255字节");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_453 = new ErrorCode(1_002_097_453, "F0/05 content必须是7字节：1B搜索槽位 + 6B从机MAC，实际={}B");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_454 = new ErrorCode(1_002_097_454, "F0/05搜索槽位必须为01~2A，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_455 = new ErrorCode(1_002_097_455, "F004直连门锁位置必须为1~{}，实际={}");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_456 = new ErrorCode(1_002_097_456, "OTA缺少固件版本：F1/09 的 1B content 必须由 version.version 转换，例如 v2.3 -> 0x23");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_457 = new ErrorCode(1_002_097_457, "MAC必须是6字节/12位HEX: {}");
    ErrorCode HOTEL_LKL_GATEWAY_BLE_458 = new ErrorCode(1_002_097_458, "{}");
    // HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER
    ErrorCode HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_459 = new ErrorCode(1_002_097_459, "命令gatewayMac与frameHex内gatewayMac不一致: command={}, frame={}");
    ErrorCode HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_460 = new ErrorCode(1_002_097_460, "命令protocolCommandId与frameHex内commandId不一致: command={}, frame={}");
    ErrorCode HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_461 = new ErrorCode(1_002_097_461, "contentHex与contentText只能填写一个");
    ErrorCode HOTEL_MQTT_SELF_IOT_COMMAND_DISPATCHER_462 = new ErrorCode(1_002_097_462, "新版MQTT下行协议已确认不需要checkPassword/checksum，请删除这两个字段后再下发");
    // HOTEL_SELF_IOT_GATEWAY_TOPOLOGY
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_463 = new ErrorCode(1_002_097_463, "网关与门锁必须先入库后才能执行F0/04");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_464 = new ErrorCode(1_002_097_464, "gatewayMac对应设备不是网关(device_type=7): {}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_465 = new ErrorCode(1_002_097_465, "targetMac对应设备不是门锁(device_type=1): {}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_466 = new ErrorCode(1_002_097_466, "F0/04 BLE直连门锁槽位必须为1~{}，实际={}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_467 = new ErrorCode(1_002_097_467, "该门锁已绑定其它网关，禁止重复绑定：childMac={}, currentGatewayMac={}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_468 = new ErrorCode(1_002_097_468, "该网关槽位已被其它门锁占用：slot={}, occupiedChildMac={}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_TOPOLOGY_469 = new ErrorCode(1_002_097_469, "当前网关F004直连门锁槽位已满，系统当前最多支持1~{}号直连槽位");
    // HOTEL_SELF_IOT_GATEWAY
    ErrorCode HOTEL_SELF_IOT_GATEWAY_470 = new ErrorCode(1_002_097_470, "正式F0/04只能由MQTT设备0x51业务回执确认，不能通过通用HTTP ACK完成：{}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_471 = new ErrorCode(1_002_097_471, "OTA回执目标设备不存在: {}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_472 = new ErrorCode(1_002_097_472, "子设备OTA回执必须携带 gatewayMac");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_473 = new ErrorCode(1_002_097_473, "子设备OTA回执网关不匹配: expected={}, actual={}");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_474 = new ErrorCode(1_002_097_474, "OTA成功回执必须携带升级后的实际 firmwareVersion");
    ErrorCode HOTEL_SELF_IOT_GATEWAY_475 = new ErrorCode(1_002_097_475, "设备MAC不能为空");
    // HOTEL_SELF_IOT_OTA_MANAGER
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_476 = new ErrorCode(1_002_097_476, "OTA绑定和固件不能为空");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_477 = new ErrorCode(1_002_097_477, "version表中的固件URL不能为空；OTA固件必须有稳定下载地址");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_478 = new ErrorCode(1_002_097_478, "目标固件版本不能为空");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_479 = new ErrorCode(1_002_097_479, "当前自有IoT OTA仅支持MQTT远程升级(gateway/mqtt)，不支持: {}");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_480 = new ErrorCode(1_002_097_480, "未找到OTA承载网关，请先建立网关拓扑关系");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_481 = new ErrorCode(1_002_097_481, "网关未配置MQTT ProductKey，无法执行OTA");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_482 = new ErrorCode(1_002_097_482, "父网关当前离线，无法执行OTA升级，请设备上线后重新操作：{}");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_483 = new ErrorCode(1_002_097_483, "当前协议仅确认网关F1/09 OTA；子设备OTA协议/寻址未确认，已禁止下发，避免把F1/08语音等指令误当OTA");
    ErrorCode HOTEL_SELF_IOT_OTA_MANAGER_484 = new ErrorCode(1_002_097_484, "设备存在进行中的OTA任务，请等待结束后再升级：taskNo={}");
    // HOTEL_SELF_IOT_DEVICE
    ErrorCode HOTEL_SELF_IOT_DEVICE_485 = new ErrorCode(1_002_097_485, "gatewayMac不能为空");
    ErrorCode HOTEL_SELF_IOT_DEVICE_486 = new ErrorCode(1_002_097_486, "{}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_487 = new ErrorCode(1_002_097_487, "已归属门店的网关与子设备必须属于同一门店");
    ErrorCode HOTEL_SELF_IOT_DEVICE_488 = new ErrorCode(1_002_097_488, "该门锁已有解绑请求正在等待网关C5/02回执，请勿重复下发：commandNo={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_489 = new ErrorCode(1_002_097_489, "contentHex与contentText只能填写一个");
    ErrorCode HOTEL_SELF_IOT_DEVICE_490 = new ErrorCode(1_002_097_490, "新版MQTT下行协议已确认不需要checkPassword/checksum，请删除这两个字段后再下发");
    ErrorCode HOTEL_SELF_IOT_DEVICE_491 = new ErrorCode(1_002_097_491, "当前仅支持网关和门锁子设备OTA，deviceType={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_492 = new ErrorCode(1_002_097_492, "门锁未绑定网关，不能升级；请先完成网关与门锁绑定");
    ErrorCode HOTEL_SELF_IOT_DEVICE_493 = new ErrorCode(1_002_097_493, "门锁与网关关系尚未被硬件确认(configuredFlag!=1)，不能执行 OTA");
    ErrorCode HOTEL_SELF_IOT_DEVICE_494 = new ErrorCode(1_002_097_494, "绑定网关设备不存在或类型错误: gatewayDeviceId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_495 = new ErrorCode(1_002_097_495, "设备缺少 modelId，且 OTA 兼容匹配字段不完整，无法安全匹配固件");
    ErrorCode HOTEL_SELF_IOT_DEVICE_496 = new ErrorCode(1_002_097_496, "prod 环境未找到与当前设备兼容的启用 release 固件");
    ErrorCode HOTEL_SELF_IOT_DEVICE_497 = new ErrorCode(1_002_097_497, "prod 环境只能升级最终 release 固件，当前 release versionId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_498 = new ErrorCode(1_002_097_498, "当前为非 prod 环境，请从可选 test 固件中选择一个版本后再升级");
    ErrorCode HOTEL_SELF_IOT_DEVICE_499 = new ErrorCode(1_002_097_499, "目标固件不存在、已禁用或不是产品固件: versionId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_500 = new ErrorCode(1_002_097_500, "当前为非 prod 环境，只允许升级 test 固件，禁止选择 release: versionId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_501 = new ErrorCode(1_002_097_501, "固件与当前设备不兼容: versionId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_502 = new ErrorCode(1_002_097_502, "固件未配置下载地址: versionId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_503 = new ErrorCode(1_002_097_503, "固件未配置固件版本: versionId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_504 = new ErrorCode(1_002_097_504, "网关固件版本无法转换为F1/09的1Byte HEX: versionId={}, version={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_505 = new ErrorCode(1_002_097_505, "OTA请求不能为空");
    ErrorCode HOTEL_SELF_IOT_DEVICE_506 = new ErrorCode(1_002_097_506, "设备不存在: deviceId={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_507 = new ErrorCode(1_002_097_507, "OTA升级必须传 deviceId；旧版调用可继续传 bindId");
    ErrorCode HOTEL_SELF_IOT_DEVICE_508 = new ErrorCode(1_002_097_508, "deviceId不能为空");
    ErrorCode HOTEL_SELF_IOT_DEVICE_509 = new ErrorCode(1_002_097_509, "OTA任务不存在: {}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_510 = new ErrorCode(1_002_097_510, "子设备尚未建立网关拓扑关系，禁止下发BLE透传/子设备控制：gatewayMac={}, childMac={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_511 = new ErrorCode(1_002_097_511, "F3/01 BLE透传content必须以门锁MAC 6B开头");
    ErrorCode HOTEL_SELF_IOT_DEVICE_512 = new ErrorCode(1_002_097_512, "BLE透传目标门锁不属于当前网关，禁止下发：gatewayMac={}, lockMac={}");
    ErrorCode HOTEL_SELF_IOT_DEVICE_513 = new ErrorCode(1_002_097_513, "F004只用于已确认的BLE直连门锁配置，其它子设备请使用对应协议");
    ErrorCode HOTEL_SELF_IOT_DEVICE_514 = new ErrorCode(1_002_097_514, "门锁尚未分配网关F004直连槽位，不能下发BLE直连配置");
    // HOTEL_SELF_IOT_FIRMWARE_VERSION_REPORT
    ErrorCode HOTEL_SELF_IOT_FIRMWARE_VERSION_REPORT_515 = new ErrorCode(1_002_097_515, "设备MAC不能为空");
    // HOTEL_COMMAND_ENCODER_REGISTRY
    ErrorCode HOTEL_COMMAND_ENCODER_REGISTRY_516 = new ErrorCode(1_002_097_516, "{}");
    // HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG
    ErrorCode HOTEL_GATEWAY_OTA_FIRMWARE_DEBUG_517 = new ErrorCode(1_002_097_517, "未找到与F1/09版本字节匹配的可用固件: gatewayMac={}, versionHex={}");
    // HOTEL_APP_USER
    ErrorCode HOTEL_APP_USER_518 = new ErrorCode(1_002_097_518, "旧版员工二维码已停用，请让管理员重新生成二维码后扫码");
    ErrorCode HOTEL_APP_USER_519 = new ErrorCode(1_002_097_519, "只有平台人员或门店管理员可以添加员工");
    ErrorCode HOTEL_APP_USER_520 = new ErrorCode(1_002_097_520, "邀请人账号不可用");
    ErrorCode HOTEL_APP_USER_521 = new ErrorCode(1_002_097_521, "员工二维码已失效，请让管理员重新生成");
    ErrorCode HOTEL_APP_USER_522 = new ErrorCode(1_002_097_522, "授权code不能为空");
    ErrorCode HOTEL_APP_USER_523 = new ErrorCode(1_002_097_523, "二维码已过期或已使用，请重新生成");
    ErrorCode HOTEL_APP_USER_524 = new ErrorCode(1_002_097_524, "旧版员工二维码已停用，请重新生成");
    ErrorCode HOTEL_APP_USER_525 = new ErrorCode(1_002_097_525, "邀请人账号已失效，请联系门店管理员");
    ErrorCode HOTEL_APP_USER_526 = new ErrorCode(1_002_097_526, "获取手机号失败");
    ErrorCode HOTEL_APP_USER_527 = new ErrorCode(1_002_097_527, "员工二维码只能分配门店管理员或门店员工角色");
    ErrorCode HOTEL_APP_USER_528 = new ErrorCode(1_002_097_528, "请选择有效的授权门店");
    ErrorCode HOTEL_APP_USER_529 = new ErrorCode(1_002_097_529, "所选员工角色不存在或已停用");
    // HOTEL_GATEWAY_LOG_QUERY
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_530 = new ErrorCode(1_002_097_530, "未归属查询不能同时指定门店");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_531 = new ErrorCode(1_002_097_531, "scopeType仅支持UNASSIGNED");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_532 = new ErrorCode(1_002_097_532, "storeId格式不正确");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_533 = new ErrorCode(1_002_097_533, "时间必须为ISO-8601 UTC格式");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_534 = new ErrorCode(1_002_097_534, "结束时间不能早于开始时间");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_535 = new ErrorCode(1_002_097_535, "查询时间范围不能超过30天，请调整开始时间或结束时间后重试");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_536 = new ErrorCode(1_002_097_536, "MAC筛选只支持2～12位HEX前缀");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_537 = new ErrorCode(1_002_097_537, "{}仅支持true/false");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_538 = new ErrorCode(1_002_097_538, "{}格式错误");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_539 = new ErrorCode(1_002_097_539, "筛选字段过长");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_540 = new ErrorCode(1_002_097_540, "分页游标无效");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_541 = new ErrorCode(1_002_097_541, "storeId无效");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_542 = new ErrorCode(1_002_097_542, "pageSize无效");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_543 = new ErrorCode(1_002_097_543, "pageSize取值1～100");
    ErrorCode HOTEL_GATEWAY_LOG_QUERY_544 = new ErrorCode(1_002_097_544, "ingestId无效");
    // ROOM_GATEWAY_BIND - 固定房间网关独立入口的业务约束
    ErrorCode HOTEL_ROOM_GATEWAY_545 = new ErrorCode(1_002_097_545, "房间不存在，或房间不属于当前授权门店");
    ErrorCode HOTEL_ROOM_GATEWAY_546 = new ErrorCode(1_002_097_546, "只能绑定真实且未删除的 WiFi/蓝牙网关（设备类型7、支持的硬件版本、12位MAC）");
    ErrorCode HOTEL_ROOM_GATEWAY_547 = new ErrorCode(1_002_097_547, "固定房间网关不可直接强制换绑，请先在原位置执行正常解绑");
    ErrorCode HOTEL_ROOM_GATEWAY_548 = new ErrorCode(1_002_097_548, "房间网关已变化，请刷新页面后重试");
    ErrorCode HOTEL_ROOM_GATEWAY_549 = new ErrorCode(1_002_097_549, "网关仍有正在进行的门锁绑定/解绑指令，请等待回执或指令超时后再解绑");
    ErrorCode HOTEL_ROOM_GATEWAY_550 = new ErrorCode(1_002_097_550, "网关绑定角色与设备类型不匹配，请重新选择网关");
    ErrorCode HOTEL_ROOM_GATEWAY_551 = new ErrorCode(1_002_097_551, "一个固定房间只能绑定一台网关，且网关绑定位置序号必须为1");
    ErrorCode HOTEL_ROOM_GATEWAY_552 = new ErrorCode(1_002_097_552, "请输入 2 至 100 个字符的 MAC、SN、设备名称或产品名称");
}

