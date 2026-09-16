package com.nexloko.lkl.module.erp.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;

/**
 * ERP 错误码枚举类
 *
 * @author lkl
 */
public interface ErrorCodeConstants {

    // ========== 客户模块 1-001-000-000 ==========
    ErrorCode CUSTOMER_NOT_EXISTS = new ErrorCode(1_001_000_000, "客户不存在");
    
    // ========== 工厂模块 1-001-001-000 ==========
    ErrorCode FACTORY_NOT_EXISTS = new ErrorCode(1_001_001_000, "工厂不存在");
    
    // ========== 产品模块 1-001-002-000 ==========
    ErrorCode PRODUCT_NOT_EXISTS = new ErrorCode(1_001_002_000, "产品不存在");
    ErrorCode PRODUCT_CATEGORY_NOT_EXISTS = new ErrorCode(1_001_002_001, "产品分类不存在");
    
    // ========== 安装师傅模块 1-001-003-000 ==========
    ErrorCode INSTALLER_NOT_EXISTS = new ErrorCode(1_001_003_000, "安装师傅不存在");
    
    // ========== 订单模块 1-001-004-000 ==========
    ErrorCode ORDER_NOT_EXISTS = new ErrorCode(1_001_004_000, "订单不存在");
    ErrorCode ORDER_ITEM_NOT_EXISTS = new ErrorCode(1_001_004_001, "订单明细不存在");
    
    // ========== 采购模块 1-001-005-000 ==========
    ErrorCode PURCHASE_NOT_EXISTS = new ErrorCode(1_001_005_000, "采购单不存在");
    ErrorCode PURCHASE_ITEM_NOT_EXISTS = new ErrorCode(1_001_005_001, "采购明细不存在");
    
    // ========== 出库模块 1-001-006-000 ==========
    ErrorCode OUTBOUND_NOT_EXISTS = new ErrorCode(1_001_006_000, "出库单不存在");
    ErrorCode OUTBOUND_ITEM_NOT_EXISTS = new ErrorCode(1_001_006_001, "出库明细不存在");
    
    // ========== 发货模块 1-001-007-000 ==========
    ErrorCode DELIVERY_NOT_EXISTS = new ErrorCode(1_001_007_000, "发货单不存在");
    
    // ========== 签收模块 1-001-008-000 ==========
    ErrorCode SIGN_NOT_EXISTS = new ErrorCode(1_001_008_000, "签收记录不存在");
    
    // ========== 安装模块 1-001-009-000 ==========
    ErrorCode INSTALLATION_NOT_EXISTS = new ErrorCode(1_001_009_000, "安装记录不存在");
    
    // ========== 费用模块 1-001-010-000 ==========
    ErrorCode EXPENSE_NOT_EXISTS = new ErrorCode(1_001_010_000, "费用记录不存在");
    
    // ========== 退换货模块 1-001-011-000 ==========
    ErrorCode RETURN_EXCHANGE_NOT_EXISTS = new ErrorCode(1_001_011_000, "退换货记录不存在");
    
    // ========== 验收模块 1-001-012-000 ==========
    ErrorCode ACCEPTANCE_NOT_EXISTS = new ErrorCode(1_001_012_000, "验收记录不存在");

    // ========== 供应商模块 1-001-014-000 ==========
    ErrorCode SUPPLIER_NOT_EXISTS = new ErrorCode(1_001_014_000, "供应商不存在");

    // ========== 财务管理模块 1-001-013-000 ==========
    ErrorCode FINANCE_ACCOUNT_NOT_EXISTS = new ErrorCode(1_001_013_000, "账户不存在");
    ErrorCode FINANCE_RECEIPT_NOT_EXISTS = new ErrorCode(1_001_013_001, "收款单不存在");
    ErrorCode FINANCE_PAYMENT_NOT_EXISTS = new ErrorCode(1_001_013_002, "付款单不存在");
    ErrorCode FINANCE_RECEIPT_AUDITED = new ErrorCode(1_001_013_003, "收款单已审核，不允许修改或删除");
    ErrorCode FINANCE_PAYMENT_AUDITED = new ErrorCode(1_001_013_004, "付款单已审核，不允许修改或删除");
    ErrorCode FINANCE_ACCOUNT_IN_USE = new ErrorCode(1_001_013_005, "账户已被收款单或付款单引用，不允许删除");

}