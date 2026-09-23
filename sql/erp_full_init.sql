-- ============================================================
-- 第一部分：建表（erp_init.sql）
-- =====================
-- ----------------------------
-- ERP 采购管理系统 - 数据库脚本
-- ----------------------------

-- ----------------------------
-- 1. 工厂表（供应商）
-- ----------------------------
DROP TABLE IF EXISTS `erp_factory`;
CREATE TABLE `erp_factory` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '工厂编号',
  `name` varchar(100) NOT NULL COMMENT '工厂名称',
  `contact` varchar(50) DEFAULT NULL COMMENT '联系人',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 工厂表';

-- ----------------------------
-- 2. 产品分类表
-- ----------------------------
DROP TABLE IF EXISTS `erp_product_category`;
CREATE TABLE `erp_product_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '分类编号',
  `name` varchar(100) NOT NULL COMMENT '分类名称',
  `parent_id` bigint DEFAULT 0 COMMENT '父分类编号',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 产品分类表';

-- ----------------------------
-- 3. 产品表
-- ----------------------------
DROP TABLE IF EXISTS `erp_product`;
CREATE TABLE `erp_product` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '产品编号',
  `name` varchar(100) NOT NULL COMMENT '产品名称',
  `mac` varchar(50) DEFAULT NULL COMMENT 'MAC地址',
  `category_id` bigint DEFAULT NULL COMMENT '产品分类编号',
  `purchase_price` decimal(10,2) DEFAULT NULL COMMENT '采购价',
  `sale_price` decimal(10,2) DEFAULT NULL COMMENT '销售价',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 产品表';

-- ----------------------------
-- 4. 安装师傅表
-- ----------------------------
DROP TABLE IF EXISTS `erp_installer`;
CREATE TABLE `erp_installer` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '师傅编号',
  `name` varchar(50) NOT NULL COMMENT '师傅姓名',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `id_card` varchar(18) DEFAULT NULL COMMENT '身份证号',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1-空闲 2-工作中 3-暂停接单',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 安装师傅表';

-- ----------------------------
-- 5. 销售订单表
-- ----------------------------
DROP TABLE IF EXISTS `erp_order`;
CREATE TABLE `erp_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '订单编号',
  `order_no` varchar(50) NOT NULL COMMENT '订单号',
  `store_id` bigint DEFAULT NULL COMMENT '所属门店编号',
  `store_name` varchar(100) DEFAULT NULL COMMENT '所属门店名称',
  `order_date` date DEFAULT NULL COMMENT '订单日期',
  `expected_install_date` date DEFAULT NULL COMMENT '预计安装日期',
  `total_amount` decimal(10,2) DEFAULT NULL COMMENT '订单金额',
  `payment_type` tinyint DEFAULT NULL COMMENT '付款方式：1-全款 2-预付+尾款',
  `prepaid_amount` decimal(10,2) DEFAULT NULL COMMENT '预付金额',
  `final_amount` decimal(10,2) DEFAULT NULL COMMENT '尾款金额',
  `paid_amount` decimal(10,2) DEFAULT NULL COMMENT '已付金额',
  `payment_status` tinyint DEFAULT NULL COMMENT '付款状态：1-未付款 2-已付预付 3-已付全款 4-已收齐',
  `status` tinyint DEFAULT NULL COMMENT '订单状态：0-已取消 1-待确认 2-已确认 3-待出库 4-待发货 5-待签收 6-待安装 7-安装中 8-已安装 9-待验收 10-已完成',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 销售订单表';

-- ----------------------------
-- 6. 订单明细表
-- ----------------------------
DROP TABLE IF EXISTS `erp_order_item`;
CREATE TABLE `erp_order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '明细编号',
  `order_id` bigint NOT NULL COMMENT '订单编号',
  `product_id` bigint NOT NULL COMMENT '产品编号',
  `product_name` varchar(100) DEFAULT NULL COMMENT '产品名称',
  `quantity` int NOT NULL COMMENT '数量',
  `price` decimal(10,2) NOT NULL COMMENT '单价',
  `amount` decimal(10,2) DEFAULT NULL COMMENT '金额',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 订单明细表';

-- ----------------------------
-- 7. 采购单表
-- ----------------------------
DROP TABLE IF EXISTS `erp_purchase`;
CREATE TABLE `erp_purchase` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '采购单编号',
  `purchase_no` varchar(50) NOT NULL COMMENT '采购单号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `factory_id` bigint NOT NULL COMMENT '供应商（工厂）编号',
  `factory_name` varchar(100) DEFAULT NULL COMMENT '供应商名称',
  `purchase_date` date DEFAULT NULL COMMENT '采购日期',
  `expected_delivery_date` date DEFAULT NULL COMMENT '预计交货日期',
  `total_amount` decimal(10,2) DEFAULT NULL COMMENT '采购金额',
  `payment_type` tinyint DEFAULT NULL COMMENT '付款方式：1-全款 2-预付+尾款',
  `prepaid_amount` decimal(10,2) DEFAULT NULL COMMENT '预付金额',
  `final_amount` decimal(10,2) DEFAULT NULL COMMENT '尾款金额',
  `paid_amount` decimal(10,2) DEFAULT NULL COMMENT '已付金额',
  `payment_status` tinyint DEFAULT NULL COMMENT '付款状态：1-未付款 2-已付预付 3-已付全款 4-已收齐',
  `status` tinyint DEFAULT NULL COMMENT '采购状态：1-待采购 2-采购中 3-已完成 4-已取消',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `attachments` json DEFAULT NULL COMMENT '附件列表',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_purchase_no` (`purchase_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 采购单表';

-- ----------------------------
-- 8. 采购明细表
-- ----------------------------
DROP TABLE IF EXISTS `erp_purchase_item`;
CREATE TABLE `erp_purchase_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '明细编号',
  `purchase_id` bigint NOT NULL COMMENT '采购单编号',
  `product_id` bigint NOT NULL COMMENT '产品编号',
  `product_name` varchar(100) DEFAULT NULL COMMENT '产品名称',
  `quantity` int NOT NULL COMMENT '数量',
  `price` decimal(10,2) NOT NULL COMMENT '采购价',
  `amount` decimal(10,2) DEFAULT NULL COMMENT '金额',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  KEY `idx_purchase_id` (`purchase_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 采购明细表';

-- ----------------------------
-- 9. 出库单表
-- ----------------------------
DROP TABLE IF EXISTS `erp_outbound`;
CREATE TABLE `erp_outbound` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '出库单编号',
  `outbound_no` varchar(50) NOT NULL COMMENT '出库单号',
  `purchase_id` bigint DEFAULT NULL COMMENT '关联采购单编号',
  `purchase_no` varchar(50) DEFAULT NULL COMMENT '采购单号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）',
  `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称',
  `outbound_date` date DEFAULT NULL COMMENT '出库日期',
  `factory_id` bigint DEFAULT NULL COMMENT '出库去向（工厂编号）',
  `factory_name` varchar(100) DEFAULT NULL COMMENT '工厂名称',
  `status` tinyint DEFAULT NULL COMMENT '出库状态：1-待出库 2-已出库 3-已取消',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_outbound_no` (`outbound_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 出库单表';

-- ----------------------------
-- 10. 出库明细表
-- ----------------------------
DROP TABLE IF EXISTS `erp_outbound_item`;
CREATE TABLE `erp_outbound_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '明细编号',
  `outbound_id` bigint NOT NULL COMMENT '出库单编号',
  `product_id` bigint NOT NULL COMMENT '产品编号',
  `product_name` varchar(100) DEFAULT NULL COMMENT '产品名称',
  `quantity` int NOT NULL COMMENT '数量',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  KEY `idx_outbound_id` (`outbound_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 出库明细表';

-- ----------------------------
-- 11. 工厂发货表
-- ----------------------------
DROP TABLE IF EXISTS `erp_delivery`;
CREATE TABLE `erp_delivery` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '发货单编号',
  `delivery_no` varchar(50) DEFAULT NULL COMMENT '发货单号',
  `outbound_id` bigint DEFAULT NULL COMMENT '关联出库单编号',
  `outbound_no` varchar(50) DEFAULT NULL COMMENT '出库单号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `logistics_no` varchar(100) DEFAULT NULL COMMENT '物流单号',
  `logistics_company` varchar(100) DEFAULT NULL COMMENT '物流公司',
  `delivery_date` date DEFAULT NULL COMMENT '发货日期',
  `status` tinyint DEFAULT NULL COMMENT '发货状态：1-待发货 2-已发货 3-已签收',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 工厂发货表';

-- ----------------------------
-- 12. 签收表
-- ----------------------------
DROP TABLE IF EXISTS `erp_sign`;
CREATE TABLE `erp_sign` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '签收编号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `delivery_id` bigint DEFAULT NULL COMMENT '关联发货单编号',
  `sign_date` date DEFAULT NULL COMMENT '签收日期',
  `status` tinyint DEFAULT NULL COMMENT '签收状态：1-正常签收 2-异常签收',
  `sign_image_url` varchar(500) DEFAULT NULL COMMENT '签收单照片URL',
  `expected_install_date` date DEFAULT NULL COMMENT '预约安装日期',
  `installer_id` bigint DEFAULT NULL COMMENT '安装师傅编号',
  `installer_name` varchar(50) DEFAULT NULL COMMENT '安装师傅姓名',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 签收表';

-- ----------------------------
-- 13. 安装表
-- ----------------------------
DROP TABLE IF EXISTS `erp_installation`;
CREATE TABLE `erp_installation` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '安装编号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `installer_id` bigint DEFAULT NULL COMMENT '安装师傅编号',
  `installer_name` varchar(50) DEFAULT NULL COMMENT '安装师傅姓名',
  `install_date` date DEFAULT NULL COMMENT '安装日期',
  `status` tinyint DEFAULT NULL COMMENT '安装状态：1-待安装 2-安装中 3-已安装',
  `install_fee` decimal(10,2) DEFAULT NULL COMMENT '安装费用',
  `complete_time` datetime DEFAULT NULL COMMENT '安装完成时间',
  `install_address` varchar(255) DEFAULT NULL COMMENT '安装地址',
  `install_image_url` varchar(500) DEFAULT NULL COMMENT '安装照片URL',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 安装表';

-- ----------------------------
-- 14. 费用表
-- ----------------------------
DROP TABLE IF EXISTS `erp_expense`;
CREATE TABLE `erp_expense` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '费用编号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `expense_type` tinyint DEFAULT NULL COMMENT '费用类型：1-安装费 2-运输费 3-其他费用',
  `amount` decimal(10,2) DEFAULT NULL COMMENT '费用金额',
  `expense_date` date DEFAULT NULL COMMENT '费用日期',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 费用表';

-- ----------------------------
-- 15. 退换货表
-- ----------------------------
DROP TABLE IF EXISTS `erp_return_exchange`;
CREATE TABLE `erp_return_exchange` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '退换货编号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `type` tinyint DEFAULT NULL COMMENT '退换货类型：1-退货 2-换货',
  `node` tinyint DEFAULT NULL COMMENT '退换货节点：1-发货后/签收前 2-安装中 3-安装后/验收前',
  `product_id` bigint DEFAULT NULL COMMENT '产品编号',
  `product_name` varchar(100) DEFAULT NULL COMMENT '产品名称',
  `quantity` int DEFAULT NULL COMMENT '数量',
  `price` decimal(10,2) DEFAULT NULL COMMENT '单价',
  `amount` decimal(10,2) DEFAULT NULL COMMENT '设备金额',
  `install_fee_handle_type` tinyint DEFAULT NULL COMMENT '安装费处理方式：1-退还 2-补缴 3-分摊',
  `install_fee_amount` decimal(10,2) DEFAULT NULL COMMENT '安装费处理金额',
  `reason` varchar(500) DEFAULT NULL COMMENT '原因',
  `image_url` varchar(500) DEFAULT NULL COMMENT '图片URL',
  `status` tinyint DEFAULT NULL COMMENT '处理状态：1-待处理 2-处理中 3-已完成',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 退换货表';

-- ----------------------------
-- 16. 验收表
-- ----------------------------
DROP TABLE IF EXISTS `erp_acceptance`;
CREATE TABLE `erp_acceptance` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '验收编号',
  `order_id` bigint DEFAULT NULL COMMENT '关联订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '订单号',
  `acceptance_time` datetime DEFAULT NULL COMMENT '验收时间',
  `status` tinyint DEFAULT NULL COMMENT '验收状态：1-已通过',
  `image_url` varchar(500) DEFAULT NULL COMMENT '验收照片URL',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 验收表';

-- ----------------------------
-- 17. 财务收款单表
-- ----------------------------
DROP TABLE IF EXISTS `erp_finance_receipt`;
CREATE TABLE `erp_finance_receipt` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '收款单编号',
  `no` varchar(50) NOT NULL COMMENT '收款单号',
  `order_id` bigint DEFAULT NULL COMMENT '销售订单编号',
  `order_no` varchar(50) DEFAULT NULL COMMENT '销售订单号',
  `account_id` bigint DEFAULT NULL COMMENT '收款账户编号',
  `receipt_date` date DEFAULT NULL COMMENT '收款日期',
  `price` decimal(10,2) DEFAULT NULL COMMENT '收款金额',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0-待审核 1-已审核 2-已作废',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_no` (`no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 收款单表';

-- ----------------------------
-- 18. 财务付款单表
-- ----------------------------
DROP TABLE IF EXISTS `erp_finance_payment`;
CREATE TABLE `erp_finance_payment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '付款单编号',
  `no` varchar(50) NOT NULL COMMENT '付款单号',
  `supplier_id` bigint DEFAULT NULL COMMENT '供应商编号',
  `purchase_id` bigint DEFAULT NULL COMMENT '采购单编号',
  `purchase_no` varchar(50) DEFAULT NULL COMMENT '采购单号',
  `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）',
  `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称',
  `account_id` bigint DEFAULT NULL COMMENT '付款账户编号',
  `payment_date` date DEFAULT NULL COMMENT '付款日期',
  `price` decimal(10,2) DEFAULT NULL COMMENT '付款金额',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0-待审核 1-已审核 2-已作废',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_no` (`no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 付款单表';

-- ----------------------------
-- 19. 财务账户表
-- ----------------------------
DROP TABLE IF EXISTS `erp_finance_account`;
CREATE TABLE `erp_finance_account` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '账户编号',
  `name` varchar(100) NOT NULL COMMENT '账户名称',
  `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）',
  `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称',
  `no` varchar(50) DEFAULT NULL COMMENT '账户编号',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态：0-开启 1-关闭',
  `sort` int NOT NULL DEFAULT 0 COMMENT '排序',
  `default_status` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否默认',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 财务账户表';

-- ----------------------------
-- 20. 供应商表
-- ----------------------------
DROP TABLE IF EXISTS `erp_supplier`;
CREATE TABLE `erp_supplier` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '供应商编号',
  `name` varchar(100) NOT NULL COMMENT '供应商名称',
  `contact` varchar(50) DEFAULT NULL COMMENT '联系人',
  `phone` varchar(20) DEFAULT NULL COMMENT '联系电话',
  `address` varchar(255) DEFAULT NULL COMMENT '地址',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `creator` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` bit(1) NOT NULL DEFAULT b'0' COMMENT '是否删除',
  `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户编号',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='ERP 供应商表';

-- ----------------------------
-- 21. 为业务表添加附件字段
-- ----------------------------
ALTER TABLE `erp_order` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_delivery` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_sign` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_installation` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_acceptance` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_return_exchange` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_outbound` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_sign` ADD COLUMN `delivery_no` varchar(50) DEFAULT NULL COMMENT '发货单号' AFTER `delivery_id`;
ALTER TABLE `erp_sign` ADD COLUMN `sign_person` varchar(50) DEFAULT NULL COMMENT '签收人' AFTER `remark`;
ALTER TABLE `erp_installation` ADD COLUMN `installation_date` date DEFAULT NULL COMMENT '安装日期' AFTER `installer_name`;
ALTER TABLE `erp_acceptance` ADD COLUMN `acceptance_date` date DEFAULT NULL COMMENT '验收日期' AFTER `order_no`;
ALTER TABLE `erp_acceptance` ADD COLUMN `acceptance_person` varchar(50) DEFAULT NULL COMMENT '验收人' AFTER `acceptance_date`;
ALTER TABLE `erp_acceptance` ADD COLUMN `result` varchar(500) DEFAULT NULL COMMENT '验收结果' AFTER `status`;
ALTER TABLE `erp_return_exchange` ADD COLUMN `apply_date` date DEFAULT NULL COMMENT '申请日期' AFTER `type`;
ALTER TABLE `erp_expense` ADD COLUMN `description` varchar(500) DEFAULT NULL COMMENT '费用说明' AFTER `expense_date`;
ALTER TABLE `erp_expense` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_finance_receipt` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
ALTER TABLE `erp_finance_payment` ADD COLUMN `attachments` json DEFAULT NULL COMMENT '附件列表' AFTER `remark`;
UPDATE `erp_finance_receipt` SET `status` = 1 WHERE `status` = 0;
UPDATE `erp_finance_payment` SET `status` = 1 WHERE `status` = 0;

-- ----------------------------
-- 22. 门店（酒店）维度：出库单关联 h_store
-- ----------------------------
-- [已移除] 重复列（建表时已包含，避免 duplicate column 报错）: ALTER TABLE `erp_outbound` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
-- [已移除] 重复列（建表时已包含，避免 duplicate column 报错）: ALTER TABLE `erp_outbound` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 存量数据回填：按 订单 关联把 store_id 补上
UPDATE `erp_outbound` o
    JOIN `erp_order` r ON o.`order_id` = r.`id`
SET o.`store_id` = r.`store_id`, o.`store_name` = r.`store_name`
WHERE o.`order_id` IS NOT NULL;
-- =====================
-- 第二部分：门店隔离（erp_store_isolation.sql，已剔除重复列）
-- =====================
-- ----------------------------
-- ERP 模块按酒店（门店）隔离 store_id 迁移脚本
-- ----------------------------
-- 目标：
-- 1. ERP 全部业务单据表与基础资料表增加 store_id / store_name；
-- 2. 存量数据按“关联订单 -> 关联采购 -> 酒店名称文本 -> 默认酒店”四级兜底回填；
-- 3. 回填完成后，后端所有列表查询按 store_id 过滤，实现按酒店数据分离。
--
-- 执行顺序：必须先执行本脚本完成回填，再发布后端过滤逻辑，
-- 否则未归属的存量单据在切换酒店后会查不到。
--
-- 说明：
-- 1. ALTER TABLE ADD COLUMN 在 MySQL 中不支持 IF NOT EXISTS，重复执行会报
--    duplicate column，属正常现象，按需注释已执行过的段落即可；
-- 2. 默认酒店取 h_store 中 id 最小的门店，如需指定请修改 @default_store_id。
-- ----------------------------

SET @default_store_id = (SELECT `id` FROM `h_store` ORDER BY `id` LIMIT 1);

-- ----------------------------
-- 1. 业务单据表增加 store_id / store_name
-- ----------------------------

-- 1.1 采购单
ALTER TABLE `erp_purchase` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_purchase` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.2 工厂发货单
ALTER TABLE `erp_delivery` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_delivery` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.3 签收单
ALTER TABLE `erp_sign` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_sign` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.4 安装单
ALTER TABLE `erp_installation` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_installation` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.5 费用单
ALTER TABLE `erp_expense` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_expense` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.6 退换货单
ALTER TABLE `erp_return_exchange` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_return_exchange` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.7 验收单
ALTER TABLE `erp_acceptance` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_acceptance` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.8 财务收款单
ALTER TABLE `erp_finance_receipt` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `order_no`;
ALTER TABLE `erp_finance_receipt` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 1.9 财务付款单
-- [已移除] 重复列（建表时已包含，避免 duplicate column 报错）: ALTER TABLE `erp_finance_payment` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `purchase_no`;
-- [已移除] 重复列（建表时已包含，避免 duplicate column 报错）: ALTER TABLE `erp_finance_payment` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- ----------------------------
-- 2. 基础资料表增加 store_id / store_name（按酒店隔离）
-- ----------------------------

-- 2.1 产品
ALTER TABLE `erp_product` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `name`;
ALTER TABLE `erp_product` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 2.2 产品分类
ALTER TABLE `erp_product_category` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `name`;
ALTER TABLE `erp_product_category` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 2.3 工厂（供应商）
ALTER TABLE `erp_factory` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `name`;
ALTER TABLE `erp_factory` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 2.4 安装师傅
ALTER TABLE `erp_installer` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `name`;
ALTER TABLE `erp_installer` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 2.5 供应商
ALTER TABLE `erp_supplier` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `name`;
ALTER TABLE `erp_supplier` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- 2.6 财务账户
-- [已移除] 重复列（建表时已包含，避免 duplicate column 报错）: ALTER TABLE `erp_finance_account` ADD COLUMN `store_id` bigint DEFAULT NULL COMMENT '所属酒店编号（h_store.id）' AFTER `name`;
-- [已移除] 重复列（建表时已包含，避免 duplicate column 报错）: ALTER TABLE `erp_finance_account` ADD COLUMN `store_name` varchar(100) DEFAULT NULL COMMENT '所属酒店名称' AFTER `store_id`;

-- ----------------------------
-- 3. 索引
-- ----------------------------
ALTER TABLE `erp_purchase` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_delivery` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_sign` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_installation` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_expense` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_return_exchange` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_acceptance` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_finance_receipt` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_finance_payment` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_order` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_outbound` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_product` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_product_category` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_factory` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_installer` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_supplier` ADD INDEX `idx_store_id` (`store_id`);
ALTER TABLE `erp_finance_account` ADD INDEX `idx_store_id` (`store_id`);

-- ----------------------------
-- 4. 存量回填：一级，通过关联销售订单取 store_id
-- ----------------------------

UPDATE `erp_purchase` p
    JOIN `erp_order` o ON p.`order_id` = o.`id`
SET p.`store_id` = o.`store_id`,
    p.`store_name` = o.`store_name`
WHERE p.`order_id` IS NOT NULL
  AND p.`store_id` IS NULL;

UPDATE `erp_delivery` d
    JOIN `erp_order` o ON d.`order_id` = o.`id`
SET d.`store_id` = o.`store_id`,
    d.`store_name` = o.`store_name`
WHERE d.`order_id` IS NOT NULL
  AND d.`store_id` IS NULL;

UPDATE `erp_sign` s
    JOIN `erp_order` o ON s.`order_id` = o.`id`
SET s.`store_id` = o.`store_id`,
    s.`store_name` = o.`store_name`
WHERE s.`order_id` IS NOT NULL
  AND s.`store_id` IS NULL;

UPDATE `erp_installation` i
    JOIN `erp_order` o ON i.`order_id` = o.`id`
SET i.`store_id` = o.`store_id`,
    i.`store_name` = o.`store_name`
WHERE i.`order_id` IS NOT NULL
  AND i.`store_id` IS NULL;

UPDATE `erp_expense` e
    JOIN `erp_order` o ON e.`order_id` = o.`id`
SET e.`store_id` = o.`store_id`,
    e.`store_name` = o.`store_name`
WHERE e.`order_id` IS NOT NULL
  AND e.`store_id` IS NULL;

UPDATE `erp_return_exchange` r
    JOIN `erp_order` o ON r.`order_id` = o.`id`
SET r.`store_id` = o.`store_id`,
    r.`store_name` = o.`store_name`
WHERE r.`order_id` IS NOT NULL
  AND r.`store_id` IS NULL;

UPDATE `erp_acceptance` a
    JOIN `erp_order` o ON a.`order_id` = o.`id`
SET a.`store_id` = o.`store_id`,
    a.`store_name` = o.`store_name`
WHERE a.`order_id` IS NOT NULL
  AND a.`store_id` IS NULL;

UPDATE `erp_finance_receipt` f
    JOIN `erp_order` o ON f.`order_id` = o.`id`
SET f.`store_id` = o.`store_id`,
    f.`store_name` = o.`store_name`
WHERE f.`order_id` IS NOT NULL
  AND f.`store_id` IS NULL;

-- ----------------------------
-- 5. 存量回填：二级，通过关联单据取 store_id
-- ----------------------------

-- 5.1 发货单：order_id 为空时，退回用出库单反查
UPDATE `erp_delivery` d
    JOIN `erp_outbound` ob ON d.`outbound_id` = ob.`id`
SET d.`store_id` = ob.`store_id`,
    d.`store_name` = ob.`store_name`
WHERE d.`outbound_id` IS NOT NULL
  AND d.`store_id` IS NULL;

-- 5.2 付款单：通过采购单取（采购单已在第 4 节回填）
UPDATE `erp_finance_payment` fp
    JOIN `erp_purchase` p ON fp.`purchase_id` = p.`id`
SET fp.`store_id` = p.`store_id`,
    fp.`store_name` = p.`store_name`
WHERE fp.`purchase_id` IS NOT NULL
  AND fp.`store_id` IS NULL;

-- 5.3 签收单：通过发货单取
UPDATE `erp_sign` s
    JOIN `erp_delivery` d ON s.`delivery_id` = d.`id`
SET s.`store_id` = d.`store_id`,
    s.`store_name` = d.`store_name`
WHERE s.`delivery_id` IS NOT NULL
  AND s.`store_id` IS NULL;

-- ----------------------------
-- 6. 存量回填：三级，按酒店名称文本匹配 h_store
-- ----------------------------

UPDATE `erp_order` o
    JOIN `h_store` st ON o.`store_name` = st.`name`
SET o.`store_id` = st.`id`
WHERE o.`store_id` IS NULL
  AND o.`store_name` IS NOT NULL;

UPDATE `erp_outbound` ob
    JOIN `h_store` st ON ob.`store_name` = st.`name`
SET ob.`store_id` = st.`id`
WHERE ob.`store_id` IS NULL
  AND ob.`store_name` IS NOT NULL;

-- 订单 store_id 回填后，重新刷一遍下游单据（覆盖第 4 节时订单还没归属的情况）
UPDATE `erp_purchase` p
    JOIN `erp_order` o ON p.`order_id` = o.`id`
SET p.`store_id` = o.`store_id`,
    p.`store_name` = o.`store_name`
WHERE p.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_sign` s
    JOIN `erp_order` o ON s.`order_id` = o.`id`
SET s.`store_id` = o.`store_id`,
    s.`store_name` = o.`store_name`
WHERE s.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_installation` i
    JOIN `erp_order` o ON i.`order_id` = o.`id`
SET i.`store_id` = o.`store_id`,
    i.`store_name` = o.`store_name`
WHERE i.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_expense` e
    JOIN `erp_order` o ON e.`order_id` = o.`id`
SET e.`store_id` = o.`store_id`,
    e.`store_name` = o.`store_name`
WHERE e.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_return_exchange` r
    JOIN `erp_order` o ON r.`order_id` = o.`id`
SET r.`store_id` = o.`store_id`,
    r.`store_name` = o.`store_name`
WHERE r.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_acceptance` a
    JOIN `erp_order` o ON a.`order_id` = o.`id`
SET a.`store_id` = o.`store_id`,
    a.`store_name` = o.`store_name`
WHERE a.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_finance_receipt` f
    JOIN `erp_order` o ON f.`order_id` = o.`id`
SET f.`store_id` = o.`store_id`,
    f.`store_name` = o.`store_name`
WHERE f.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_delivery` d
    JOIN `erp_order` o ON d.`order_id` = o.`id`
SET d.`store_id` = o.`store_id`,
    d.`store_name` = o.`store_name`
WHERE d.`store_id` IS NULL
  AND o.`store_id` IS NOT NULL;

UPDATE `erp_finance_payment` fp
    JOIN `erp_purchase` p ON fp.`purchase_id` = p.`id`
SET fp.`store_id` = p.`store_id`,
    fp.`store_name` = p.`store_name`
WHERE fp.`store_id` IS NULL
  AND p.`store_id` IS NOT NULL;

-- ----------------------------
-- 7. 存量回填：四级，剩余未归属统一挂默认酒店
-- ----------------------------

UPDATE `erp_order` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_outbound` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_purchase` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_delivery` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_sign` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_installation` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_expense` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_return_exchange` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_acceptance` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_finance_receipt` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_finance_payment` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;

-- 基础资料无关联链路，直接归默认酒店
UPDATE `erp_product` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_product_category` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_factory` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_installer` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_supplier` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;
UPDATE `erp_finance_account` SET `store_id` = @default_store_id WHERE `store_id` IS NULL;

-- ----------------------------
-- 8. 统一刷新 store_name（以 h_store.name 为准）
-- ----------------------------

UPDATE `erp_order` o JOIN `h_store` st ON o.`store_id` = st.`id` SET o.`store_name` = st.`name`;
UPDATE `erp_outbound` ob JOIN `h_store` st ON ob.`store_id` = st.`id` SET ob.`store_name` = st.`name`;
UPDATE `erp_purchase` p JOIN `h_store` st ON p.`store_id` = st.`id` SET p.`store_name` = st.`name`;
UPDATE `erp_delivery` d JOIN `h_store` st ON d.`store_id` = st.`id` SET d.`store_name` = st.`name`;
UPDATE `erp_sign` s JOIN `h_store` st ON s.`store_id` = st.`id` SET s.`store_name` = st.`name`;
UPDATE `erp_installation` i JOIN `h_store` st ON i.`store_id` = st.`id` SET i.`store_name` = st.`name`;
UPDATE `erp_expense` e JOIN `h_store` st ON e.`store_id` = st.`id` SET e.`store_name` = st.`name`;
UPDATE `erp_return_exchange` r JOIN `h_store` st ON r.`store_id` = st.`id` SET r.`store_name` = st.`name`;
UPDATE `erp_acceptance` a JOIN `h_store` st ON a.`store_id` = st.`id` SET a.`store_name` = st.`name`;
UPDATE `erp_finance_receipt` f JOIN `h_store` st ON f.`store_id` = st.`id` SET f.`store_name` = st.`name`;
UPDATE `erp_finance_payment` fp JOIN `h_store` st ON fp.`store_id` = st.`id` SET fp.`store_name` = st.`name`;
UPDATE `erp_product` pd JOIN `h_store` st ON pd.`store_id` = st.`id` SET pd.`store_name` = st.`name`;
UPDATE `erp_product_category` pc JOIN `h_store` st ON pc.`store_id` = st.`id` SET pc.`store_name` = st.`name`;
UPDATE `erp_factory` fa JOIN `h_store` st ON fa.`store_id` = st.`id` SET fa.`store_name` = st.`name`;
UPDATE `erp_installer` ins JOIN `h_store` st ON ins.`store_id` = st.`id` SET ins.`store_name` = st.`name`;
UPDATE `erp_supplier` su JOIN `h_store` st ON su.`store_id` = st.`id` SET su.`store_name` = st.`name`;
UPDATE `erp_finance_account` acc JOIN `h_store` st ON acc.`store_id` = st.`id` SET acc.`store_name` = st.`name`;

-- ----------------------------
-- 9. 校验：以下查询应全部返回 0，否则说明仍有未归属数据
-- ----------------------------

SELECT 'erp_order', COUNT(*) FROM `erp_order` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_outbound', COUNT(*) FROM `erp_outbound` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_purchase', COUNT(*) FROM `erp_purchase` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_delivery', COUNT(*) FROM `erp_delivery` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_sign', COUNT(*) FROM `erp_sign` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_installation', COUNT(*) FROM `erp_installation` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_expense', COUNT(*) FROM `erp_expense` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_return_exchange', COUNT(*) FROM `erp_return_exchange` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_acceptance', COUNT(*) FROM `erp_acceptance` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_finance_receipt', COUNT(*) FROM `erp_finance_receipt` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_finance_payment', COUNT(*) FROM `erp_finance_payment` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_product', COUNT(*) FROM `erp_product` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_product_category', COUNT(*) FROM `erp_product_category` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_factory', COUNT(*) FROM `erp_factory` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_installer', COUNT(*) FROM `erp_installer` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_supplier', COUNT(*) FROM `erp_supplier` WHERE `store_id` IS NULL
UNION ALL SELECT 'erp_finance_account', COUNT(*) FROM `erp_finance_account` WHERE `store_id` IS NULL;

-- 各酒店数据分布复核
SELECT `store_id`, `store_name`, COUNT(*) AS `cnt`
FROM `erp_order`
GROUP BY `store_id`, `store_name`;

-- =====================
-- 第三部分：菜单（erp_menu.sql，自带先删后插，幂等）
-- =====================
-- ============================================
-- ERP 管理系统 - 菜单配置（优化版）
-- ============================================

-- 0. 清理已存在的 ERP 菜单和权限关联（彻底清理，支持任意层级，可重复执行）
-- 用临时表收集所有 ERP 相关菜单 id（根 + 任意层级子菜单），避免 MySQL "不能更新 FROM 子句中的目标表" 限制
DROP TEMPORARY TABLE IF EXISTS `tmp_erp_menu_ids`;
CREATE TEMPORARY TABLE `tmp_erp_menu_ids` (`id` BIGINT PRIMARY KEY);

-- 0.1 收集根菜单（多重兜底，兼容历史上任意命名/路径/父级的残留菜单，确保重跑必干净）
-- 匹配维度：erp: 权限、component 以 erp/ 开头（所有 ERP 叶子菜单组件前缀，精准无副作用）、
-- 已知模块 path、ERP 菜单全量名称清单、名称/路径含 ERP/erp
INSERT IGNORE INTO `tmp_erp_menu_ids` (`id`)
SELECT `id` FROM `system_menu`
WHERE `permission` LIKE 'erp:%'
   OR `component` LIKE 'erp/%'
   OR `path` IN ('/erp', 'base', 'sale', 'purchase', 'logistics', 'installation', 'after-sale', 'finance')
   OR `name` IN ('ERP管理', '基础管理', '销售管理', '采购管理', '物流管理', '安装服务', '售后管理', '财务管理',
                 '工厂管理', '销售订单', '费用管理', '采购单', '出库管理', '发货管理', '签收管理',
                 '安装管理', '验收管理', '退换货管理', '收款单', '付款单', '账户管理')
   OR `name` LIKE '%ERP%'
   OR `path` LIKE '%erp%';

-- 0.2 按 parent_id 逐层向下收集所有子菜单（覆盖深层嵌套，本系统最深约 4 层）
-- 注意：MySQL 禁止同一临时表在同一条语句里既作 INSERT 目标又作 JOIN 源（报 1137 Can't reopen table），
-- 故用第二张临时表 tmp_erp_child 做迭代收集：每轮把"父在 tmp_erp_menu_ids 中的子菜单"写入 child，
-- 再合并回主表，逐层下钻，避免对 tmp_erp_menu_ids 自连接。
DROP TEMPORARY TABLE IF EXISTS `tmp_erp_child`;
CREATE TEMPORARY TABLE `tmp_erp_child` (`id` BIGINT PRIMARY KEY);

-- 第 1 轮：根的直接子菜单
INSERT IGNORE INTO `tmp_erp_child` (`id`)
SELECT m.`id` FROM `system_menu` m WHERE m.`parent_id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);
INSERT IGNORE INTO `tmp_erp_menu_ids` (`id`) SELECT `id` FROM `tmp_erp_child`;
TRUNCATE TABLE `tmp_erp_child`;

-- 第 2 轮：孙菜单
INSERT IGNORE INTO `tmp_erp_child` (`id`)
SELECT m.`id` FROM `system_menu` m WHERE m.`parent_id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);
INSERT IGNORE INTO `tmp_erp_menu_ids` (`id`) SELECT `id` FROM `tmp_erp_child`;
TRUNCATE TABLE `tmp_erp_child`;

-- 第 3 轮
INSERT IGNORE INTO `tmp_erp_child` (`id`)
SELECT m.`id` FROM `system_menu` m WHERE m.`parent_id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);
INSERT IGNORE INTO `tmp_erp_menu_ids` (`id`) SELECT `id` FROM `tmp_erp_child`;
TRUNCATE TABLE `tmp_erp_child`;

-- 第 4 轮（最深约 4 层，已足够）
INSERT IGNORE INTO `tmp_erp_child` (`id`)
SELECT m.`id` FROM `system_menu` m WHERE m.`parent_id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);
INSERT IGNORE INTO `tmp_erp_menu_ids` (`id`) SELECT `id` FROM `tmp_erp_child`;
TRUNCATE TABLE `tmp_erp_child`;

-- 第 5 轮（兜底）
INSERT IGNORE INTO `tmp_erp_child` (`id`)
SELECT m.`id` FROM `system_menu` m WHERE m.`parent_id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);
INSERT IGNORE INTO `tmp_erp_menu_ids` (`id`) SELECT `id` FROM `tmp_erp_child`;
TRUNCATE TABLE `tmp_erp_child`;

DROP TEMPORARY TABLE IF EXISTS `tmp_erp_child`;

-- 0.3 先删角色菜单关联，再删菜单
DELETE FROM `system_role_menu` WHERE `menu_id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);
DELETE FROM `system_menu` WHERE `id` IN (SELECT `id` FROM `tmp_erp_menu_ids`);

DROP TEMPORARY TABLE IF EXISTS `tmp_erp_menu_ids`;

-- 1. 创建 ERP 一级菜单（目录）
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  'ERP管理', '', 1, 100, 0, 
  '/erp', 'ep:shopping-cart', '', '', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @erp_parent_id = LAST_INSERT_ID();

-- ============================================
-- 2. 基础管理模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '基础管理', '', 1, 1, @erp_parent_id, 
  'base', 'ep:folder-opened', '', '', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @base_parent_id = LAST_INSERT_ID();

-- 2.1 工厂管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '工厂管理', 'erp:factory:query', 2, 1, @base_parent_id, 
  'factory', 'ep:office-building', 'erp/factory/index', 'ErpFactory', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @factory_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('工厂查询', 'erp:factory:query', 3, 1, @factory_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('工厂创建', 'erp:factory:create', 3, 2, @factory_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('工厂更新', 'erp:factory:update', 3, 3, @factory_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('工厂删除', 'erp:factory:delete', 3, 4, @factory_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);


-- 2.2 安装师傅管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '安装师傅', 'erp:installer:query', 2, 2, @base_parent_id, 
  'installer', 'ep:user-filled', 'erp/installer/index', 'ErpInstaller', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @installer_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('师傅查询', 'erp:installer:query', 3, 1, @installer_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('师傅创建', 'erp:installer:create', 3, 2, @installer_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('师傅更新', 'erp:installer:update', 3, 3, @installer_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('师傅删除', 'erp:installer:delete', 3, 4, @installer_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 3. 销售管理模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '销售管理', '', 1, 2, @erp_parent_id, 
  'sale', 'ep:document', '', '', 
  0, 1, 1, 1, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @sale_parent_id = LAST_INSERT_ID();

-- 3.1 销售订单
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '销售订单', 'erp:order:query', 2, 1, @sale_parent_id, 
  'order', 'ep:document', 'erp/order/index', 'ErpOrder', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @order_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('订单查询', 'erp:order:query', 3, 1, @order_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('订单创建', 'erp:order:create', 3, 2, @order_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('订单更新', 'erp:order:update', 3, 3, @order_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('订单删除', 'erp:order:delete', 3, 4, @order_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('订单导出', 'erp:order:export', 3, 5, @order_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- 3.2 费用管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '费用管理', 'erp:expense:query', 2, 2, @sale_parent_id, 
  'expense', 'ep:money', 'erp/expense/index', 'ErpExpense', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @expense_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('费用查询', 'erp:expense:query', 3, 1, @expense_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('费用创建', 'erp:expense:create', 3, 2, @expense_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('费用更新', 'erp:expense:update', 3, 3, @expense_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('费用删除', 'erp:expense:delete', 3, 4, @expense_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 4. 采购管理模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '采购管理', '', 1, 3, @erp_parent_id, 
  'purchase', 'ep:shopping-cart-full', '', '', 
  0, 1, 1, 1, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @purchase_parent_id = LAST_INSERT_ID();

-- 4.1 采购单
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '采购单', 'erp:purchase:query', 2, 1, @purchase_parent_id, 
  'purchase', 'ep:shopping-cart-full', 'erp/purchase/index', 'ErpPurchase', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @purchase_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('采购查询', 'erp:purchase:query', 3, 1, @purchase_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('采购创建', 'erp:purchase:create', 3, 2, @purchase_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('采购更新', 'erp:purchase:update', 3, 3, @purchase_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('采购删除', 'erp:purchase:delete', 3, 4, @purchase_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('采购导出', 'erp:purchase:export', 3, 5, @purchase_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 5. 物流管理模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '物流管理', '', 1, 4, @erp_parent_id, 
  'logistics', 'ep:van', '', '', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @logistics_parent_id = LAST_INSERT_ID();

-- 4.1 出库管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '出库管理', 'erp:outbound:query', 2, 1, @logistics_parent_id, 
  'outbound', 'ep:box', 'erp/outbound/index', 'ErpOutbound', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @outbound_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('出库查询', 'erp:outbound:query', 3, 1, @outbound_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('出库创建', 'erp:outbound:create', 3, 2, @outbound_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('出库更新', 'erp:outbound:update', 3, 3, @outbound_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('出库删除', 'erp:outbound:delete', 3, 4, @outbound_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- 4.2 发货管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '发货管理', 'erp:delivery:query', 2, 2, @logistics_parent_id, 
  'delivery', 'ep:van', 'erp/delivery/index', 'ErpDelivery', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @delivery_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('发货查询', 'erp:delivery:query', 3, 1, @delivery_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('发货创建', 'erp:delivery:create', 3, 2, @delivery_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('发货更新', 'erp:delivery:update', 3, 3, @delivery_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('发货删除', 'erp:delivery:delete', 3, 4, @delivery_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- 4.3 签收管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '签收管理', 'erp:sign:query', 2, 3, @logistics_parent_id, 
  'sign', 'ep:circle-check', 'erp/sign/index', 'ErpSign', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @sign_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('签收查询', 'erp:sign:query', 3, 1, @sign_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('签收创建', 'erp:sign:create', 3, 2, @sign_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('签收更新', 'erp:sign:update', 3, 3, @sign_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 6. 安装服务模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '安装服务', '', 1, 5, @erp_parent_id, 
  'installation', 'ep:tools', '', '', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @installation_parent_id = LAST_INSERT_ID();

-- 5.1 安装管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '安装管理', 'erp:installation:query', 2, 1, @installation_parent_id, 
  'installation', 'ep:tools', 'erp/installation/index', 'ErpInstallation', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @installation_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('安装查询', 'erp:installation:query', 3, 1, @installation_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('安装创建', 'erp:installation:create', 3, 2, @installation_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('安装更新', 'erp:installation:update', 3, 3, @installation_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('安装删除', 'erp:installation:delete', 3, 4, @installation_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- 验收管理（挂在「安装服务」下，作为安装流程的一环）
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '验收管理', 'erp:acceptance:query', 2, 2, @installation_parent_id, 
  'acceptance', 'ep:finished', 'erp/acceptance/index', 'ErpAcceptance', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @acceptance_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('验收查询', 'erp:acceptance:query', 3, 1, @acceptance_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('验收创建', 'erp:acceptance:create', 3, 2, @acceptance_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('验收更新', 'erp:acceptance:update', 3, 3, @acceptance_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 6. 售后管理模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '售后管理', '', 1, 6, @erp_parent_id, 
  'after-sale', 'ep:service', '', '', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @after_sale_parent_id = LAST_INSERT_ID();

-- 6.1 退换货管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '退换货管理', 'erp:return-exchange:query', 2, 2, @after_sale_parent_id, 
  'return-exchange', 'ep:refresh-left', 'erp/returnexchange/index', 'ErpReturnExchange', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @return_exchange_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('退换货查询', 'erp:return-exchange:query', 3, 1, @return_exchange_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('退换货创建', 'erp:return-exchange:create', 3, 2, @return_exchange_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('退换货更新', 'erp:return-exchange:update', 3, 3, @return_exchange_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('退换货删除', 'erp:return-exchange:delete', 3, 4, @return_exchange_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 7. 财务管理模块（二级目录）
-- ============================================

INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '财务管理', '', 1, 7, @erp_parent_id, 
  'finance', 'ep:money', '', '', 
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);

SET @finance_parent_id = LAST_INSERT_ID();

-- 7.1 收款单
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '收款单', 'erp:finance-receipt:query', 2, 2, @finance_parent_id, 
  'receipt', 'ep:wallet', 'erp/finance/receipt/index', 'ErpFinanceReceipt',
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @finance_receipt_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('收款查询', 'erp:finance-receipt:query', 3, 1, @finance_receipt_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('收款创建', 'erp:finance-receipt:create', 3, 2, @finance_receipt_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('收款更新', 'erp:finance-receipt:update', 3, 3, @finance_receipt_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('收款删除', 'erp:finance-receipt:delete', 3, 4, @finance_receipt_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- 7.2 付款单
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '付款单', 'erp:finance-payment:query', 2, 3, @finance_parent_id, 
  'payment', 'ep:credit-card', 'erp/finance/payment/index', 'ErpFinancePayment',
  0, 1, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @finance_payment_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('付款查询', 'erp:finance-payment:query', 3, 1, @finance_payment_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('付款创建', 'erp:finance-payment:create', 3, 2, @finance_payment_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('付款更新', 'erp:finance-payment:update', 3, 3, @finance_payment_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('付款删除', 'erp:finance-payment:delete', 3, 4, @finance_payment_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- 7.3 账户管理
INSERT INTO `system_menu` (
  `name`, `permission`, `type`, `sort`, `parent_id`, 
  `path`, `icon`, `component`, `component_name`, 
  `status`, `visible`, `keep_alive`, `always_show`, 
  `creator`, `create_time`, `updater`, `update_time`, `deleted`
) 
VALUES (
  '账户管理', 'erp:finance-account:query', 2, 1, @finance_parent_id, 
  'account', 'ep:gold-medal', 'erp/finance/account/index', 'ErpFinanceAccount',
  0, 0, 1, 0, 
  'admin', NOW(), 'admin', NOW(), 0
);
SET @finance_account_menu_id = LAST_INSERT_ID();

INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('账户查询', 'erp:finance-account:query', 3, 1, @finance_account_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('账户创建', 'erp:finance-account:create', 3, 2, @finance_account_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('账户更新', 'erp:finance-account:update', 3, 3, @finance_account_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);
INSERT INTO `system_menu` (`name`, `permission`, `type`, `sort`, `parent_id`, `status`, `visible`, `keep_alive`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
VALUES ('账户删除', 'erp:finance-account:delete', 3, 4, @finance_account_menu_id, 0, 1, 1, 'admin', NOW(), 'admin', NOW(), 0);

-- ============================================
-- 9. 为超级管理员角色分配所有 ERP 菜单权限
-- ============================================

INSERT INTO `system_role_menu` (`role_id`, `menu_id`, `creator`, `create_time`, `updater`, `update_time`, `deleted`) 
SELECT 1, `id`, 'admin', NOW(), 'admin', NOW(), 0 
FROM `system_menu` 
WHERE (`permission` LIKE 'erp:%'
   OR `name` IN ('ERP管理', '基础管理', '销售管理', '采购管理', '物流管理', '安装服务', '售后管理', '财务管理'))
AND `deleted` = 0
AND `id` NOT IN (SELECT menu_id FROM system_role_menu WHERE role_id = 1 AND deleted = 0);
-- ============================================
-- 10. 隐藏非本系统的独立模块菜单（客户管理来自 CRM 模块、设备管理来自 IoT 模块）
--     将它们从左侧导航隐藏。visible 置 0 即不显示；若需恢复，改回 1 即可（可逆）。
-- ============================================
UPDATE `system_menu`
SET `visible` = 0, `updater` = 'admin', `update_time` = NOW()
WHERE `name` IN ('客户管理', '设备管理')
  AND `deleted` = 0;
