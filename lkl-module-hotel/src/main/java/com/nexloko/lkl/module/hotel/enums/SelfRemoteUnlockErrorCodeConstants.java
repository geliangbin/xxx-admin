package com.nexloko.lkl.module.hotel.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;

/**
 * 正式自有门锁远程开锁（F3/01 -> BLE A4 -> C4/01 B0）专用业务错误码。
 * 号段：1_002_025_101 ~ 1_002_025_139（以现有 MQTT 1_002_025_xxx 号段扩展）。
 * 前端只使用 code 判断分支；msg 为固定、安全的操作提示，绝不拼接底层异常内容。
 */
public interface SelfRemoteUnlockErrorCodeConstants {
    ErrorCode REMOTE_UNLOCK_STORE_ID_INVALID = new ErrorCode(1_002_025_101, "门店ID不合法");
    ErrorCode REMOTE_UNLOCK_STORE_FORBIDDEN = new ErrorCode(1_002_025_102, "无权操作当前门店");
    ErrorCode REMOTE_UNLOCK_ROOM_IDS_INVALID = new ErrorCode(1_002_025_103, "房间ID列表不能为空且最多支持200条");
    ErrorCode REMOTE_UNLOCK_ROOM_ID_INVALID = new ErrorCode(1_002_025_104, "房间ID不合法");
    ErrorCode REMOTE_UNLOCK_LOCK_ID_INVALID = new ErrorCode(1_002_025_105, "门锁设备ID不合法");
    ErrorCode REMOTE_UNLOCK_DUPLICATE_TOPOLOGY = new ErrorCode(1_002_025_106, "该门锁存在重复的有效物理绑定关系，禁止开锁");
    ErrorCode REMOTE_UNLOCK_TOPOLOGY_NOT_READY = new ErrorCode(1_002_025_107, "当前房间没有可用的自有网关与门锁绑定关系");
    ErrorCode REMOTE_UNLOCK_LOCK_UNAVAILABLE = new ErrorCode(1_002_025_108, "当前门锁暂不可远程开锁");
    ErrorCode REMOTE_UNLOCK_DISABLED = new ErrorCode(1_002_025_109, "远程开锁已被运维停用");
    ErrorCode REMOTE_UNLOCK_STORE_NOT_FOUND = new ErrorCode(1_002_025_110, "门店档案不存在或已删除");
    ErrorCode REMOTE_UNLOCK_STORE_MARKER_INVALID = new ErrorCode(1_002_025_111, "门店标识格式不正确，无法生成开锁校验码");
    ErrorCode REMOTE_UNLOCK_BASE_ID_INVALID = new ErrorCode(1_002_025_112, "门店客户基准ID格式不正确");
    ErrorCode REMOTE_UNLOCK_GATEWAY_AUTH_INVALID = new ErrorCode(1_002_025_113, "网关MQTT认证信息不可用");
    ErrorCode REMOTE_UNLOCK_PRODUCT_MISMATCH = new ErrorCode(1_002_025_114, "网关产品与当前MQTT通道配置不一致");
    ErrorCode REMOTE_UNLOCK_GATEWAY_OFFLINE = new ErrorCode(1_002_025_115, "当前网关离线，无法远程开锁");
    ErrorCode REMOTE_UNLOCK_TOO_FREQUENT = new ErrorCode(1_002_025_116, "5秒内同一门锁已有开锁请求，请先查询执行结果");
    ErrorCode REMOTE_UNLOCK_ROOM_SEQUENCE_FAILED = new ErrorCode(1_002_025_117, "房间不存在或门店不匹配，无法生成开锁序号");
    ErrorCode REMOTE_UNLOCK_SEQUENCE_INVALID = new ErrorCode(1_002_025_118, "门锁开锁序号生成失败");
    ErrorCode REMOTE_UNLOCK_PROTOCOL_INVALID = new ErrorCode(1_002_025_119, "门锁开锁协议参数不合法");
    ErrorCode REMOTE_UNLOCK_SUBMIT_UNCERTAIN = new ErrorCode(1_002_025_120, "远程开锁指令提交异常，请先查询命令记录，勿立即重复开锁");
    ErrorCode REMOTE_UNLOCK_COMMAND_NOT_FOUND = new ErrorCode(1_002_025_121, "远程开锁命令不存在或类型不匹配");
    ErrorCode REMOTE_UNLOCK_QUERY_FAILED = new ErrorCode(1_002_025_122, "远程开锁数据查询失败，请稍后重试");
    ErrorCode REMOTE_UNLOCK_INTERNAL_ERROR = new ErrorCode(1_002_025_123, "远程开锁处理异常，请稍后重试");
    ErrorCode REMOTE_UNLOCK_REDIS_ERROR = new ErrorCode(1_002_025_124, "远程开锁防重复校验暂不可用，请稍后重试");
    ErrorCode REMOTE_UNLOCK_BLE_OFFLINE = new ErrorCode(1_002_025_125, "门锁BLE连接已断开或状态过期");
    ErrorCode REMOTE_UNLOCK_GATEWAY_STATUS_FAILED = new ErrorCode(1_002_025_126, "网关在线状态校验失败，请稍后重试");
    ErrorCode REMOTE_UNLOCK_DEVICE_REJECTED = new ErrorCode(1_002_025_127, "门锁B0报告本次开锁执行失败");
    ErrorCode REMOTE_UNLOCK_COMMAND_NO_INVALID = new ErrorCode(1_002_025_128, "远程开锁命令编号不合法");
    ErrorCode REMOTE_UNLOCK_PROTOCOL_BUILD_FAILED = new ErrorCode(1_002_025_129, "门锁开锁协议构造失败");
    ErrorCode REMOTE_UNLOCK_CLOCK_SYNC_FAILED = new ErrorCode(1_002_025_131, "门锁对时被设备拒绝，请检查门锁时间和固件协议");
    ErrorCode REMOTE_UNLOCK_CLOCK_SYNC_TIMEOUT = new ErrorCode(1_002_025_132, "门锁对时未收到B0确认，已停止开锁以避免重复执行");
    ErrorCode REMOTE_UNLOCK_CLOCK_DRIFT = new ErrorCode(1_002_025_133, "门锁时间与服务器UTC不一致，请检查设备固件时间基准");
    ErrorCode REMOTE_UNLOCK_DEVICE_TIME_EXPIRED = new ErrorCode(1_002_025_134, "门锁B0返回E5：开锁指令时间过期，请检查BLE对时和转发延迟");
    ErrorCode REMOTE_UNLOCK_INTERNAL_UNAUTHORIZED = new ErrorCode(1_002_025_135, "内部远程开锁接口认证失败");
    ErrorCode REMOTE_UNLOCK_REQUEST_ID_INVALID = new ErrorCode(1_002_025_136, "C端开锁请求编号不合法");
    ErrorCode REMOTE_UNLOCK_REQUEST_DUPLICATE = new ErrorCode(1_002_025_137, "当前开锁请求已受理，禁止重复下发");
    ErrorCode REMOTE_UNLOCK_INTERNAL_UNAVAILABLE = new ErrorCode(1_002_025_138, "内部远程开锁服务暂不可用");
    ErrorCode REMOTE_UNLOCK_GATEWAY_NOT_IN_STOCK = new ErrorCode(1_002_025_130, "网关不存在或未入库");
}
