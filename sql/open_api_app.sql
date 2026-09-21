-- ----------------------------
-- 第三方应用表
-- ----------------------------
DROP TABLE IF EXISTS `open_api_app`;
CREATE TABLE `open_api_app` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `app_name` varchar(100) NOT NULL COMMENT '应用名称',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID（唯一）',
  `app_secret` varchar(128) NOT NULL COMMENT '应用密钥',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0-禁用 1-启用）',
  `api_scope` varchar(20) NOT NULL COMMENT '接口权限范围（basic/premium/all）',
  `ip_whitelist` varchar(1000) DEFAULT NULL COMMENT 'IP白名单（逗号分隔）',
  `rate_limit` int NOT NULL DEFAULT '100' COMMENT '调用频率限制（次/分钟）',
  `expire_time` datetime DEFAULT NULL COMMENT '过期时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_id` (`app_id`),
  KEY `idx_app_name` (`app_name`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='第三方应用表';