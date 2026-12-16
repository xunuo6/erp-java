-- ============================================
-- 企业进销存智能管理系统 - MySQL 建表脚本 (Java 版)
-- 对应 Python 版 schema.sql，表名/字段完全一致，保证前端零改动复用
-- 数据库: MySQL 8.x   字符集: utf8mb4
-- ============================================

CREATE DATABASE IF NOT EXISTS erp_db DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE erp_db;

-- ----------------------------------------
-- 1. 供应商表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS suppliers (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(100) NOT NULL COMMENT '供应商名称',
    contact_person      VARCHAR(50)  COMMENT '联系人',
    phone               VARCHAR(20)  COMMENT '联系电话',
    email               VARCHAR(100) COMMENT '邮箱',
    address             VARCHAR(200) COMMENT '地址',
    rating              INT DEFAULT 3 COMMENT '评级(1-5)',
    cooperation_history TEXT         COMMENT '合作历史',
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='供应商表';

-- ----------------------------------------
-- 2. 客户表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS customers (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    name           VARCHAR(100) NOT NULL COMMENT '客户名称',
    contact_person VARCHAR(50)  COMMENT '联系人',
    phone          VARCHAR(20)  COMMENT '联系电话',
    email          VARCHAR(100) COMMENT '邮箱',
    address        VARCHAR(200) COMMENT '地址',
    region         VARCHAR(50)  COMMENT '所在区域',
    created_at     DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户表';

-- ----------------------------------------
-- 3. 商品表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS products (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    code           VARCHAR(50) UNIQUE NOT NULL COMMENT '商品编码',
    name           VARCHAR(100) NOT NULL COMMENT '商品名称',
    category       VARCHAR(50)  COMMENT '商品类别',
    model          VARCHAR(100) COMMENT '型号',
    manufacturer   VARCHAR(100) COMMENT '生产厂商',
    unit           VARCHAR(20) DEFAULT '个' COMMENT '单位',
    purchase_price DOUBLE DEFAULT 0 COMMENT '采购参考价',
    sale_price     DOUBLE DEFAULT 0 COMMENT '销售单价',
    safety_stock   INT DEFAULT 10 COMMENT '安全库存量',
    created_at     DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品表';

-- ----------------------------------------
-- 4. 实时库存表 (一对一)
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS inventory (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT UNIQUE NOT NULL COMMENT '商品ID(一对一)',
    quantity   INT DEFAULT 0 COMMENT '当前库存数量',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实时库存表';

-- ----------------------------------------
-- 5. 库存变动日志表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS inventory_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id      BIGINT NOT NULL COMMENT '商品ID',
    change_type     VARCHAR(20) COMMENT '变动类型: purchase_in/sales_out/adjust/create/...',
    change_quantity INT NOT NULL COMMENT '变动数量(正=入库,负=出库)',
    before_quantity INT COMMENT '变动前库存',
    after_quantity  INT COMMENT '变动后库存',
    reference_no    VARCHAR(50) COMMENT '关联单号',
    remark          VARCHAR(200) COMMENT '备注',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (product_id) REFERENCES products(id),
    INDEX ix_inventory_logs_product_created (product_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='库存变动日志表';

-- ----------------------------------------
-- 6. 采购订单表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS purchase_orders (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no     VARCHAR(50) UNIQUE NOT NULL COMMENT '订单编号',
    supplier_id  BIGINT NOT NULL COMMENT '供应商ID',
    status       VARCHAR(20) DEFAULT 'draft' COMMENT 'draft/approved/paid/received/cancelled',
    total_amount DOUBLE DEFAULT 0 COMMENT '总金额',
    remark       VARCHAR(200) COMMENT '备注',
    created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (supplier_id) REFERENCES suppliers(id),
    INDEX ix_purchase_orders_status_updated (status, updated_at),
    INDEX ix_purchase_orders_supplier (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购订单表';

-- ----------------------------------------
-- 7. 采购订单明细表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS purchase_order_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT NOT NULL COMMENT '采购订单ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    quantity   INT NOT NULL COMMENT '采购数量',
    unit_price DOUBLE NOT NULL COMMENT '采购单价',
    subtotal   DOUBLE COMMENT '小计金额',
    FOREIGN KEY (order_id) REFERENCES purchase_orders(id),
    FOREIGN KEY (product_id) REFERENCES products(id),
    INDEX ix_purchase_items_order (order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购订单明细表';

-- ----------------------------------------
-- 8. 销售订单表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS sales_orders (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no     VARCHAR(50) UNIQUE NOT NULL COMMENT '订单编号',
    customer_id  BIGINT NOT NULL COMMENT '客户ID',
    status       VARCHAR(20) DEFAULT 'draft' COMMENT 'draft/confirmed/collected/shipped/completed/cancelled',
    total_amount DOUBLE DEFAULT 0 COMMENT '总金额',
    remark       VARCHAR(200) COMMENT '备注',
    created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customers(id),
    INDEX ix_sales_orders_status_updated (status, updated_at),
    INDEX ix_sales_orders_customer (customer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售订单表';

-- ----------------------------------------
-- 9. 销售订单明细表 (含历史成本快照)
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS sales_order_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT NOT NULL COMMENT '销售订单ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    quantity   INT NOT NULL COMMENT '销售数量',
    unit_price DOUBLE NOT NULL COMMENT '销售单价',
    subtotal   DOUBLE COMMENT '小计金额',
    cost_price DOUBLE NOT NULL DEFAULT 0 COMMENT '销售时单位成本快照',
    FOREIGN KEY (order_id) REFERENCES sales_orders(id),
    FOREIGN KEY (product_id) REFERENCES products(id),
    INDEX ix_sales_items_order (order_id),
    INDEX ix_sales_items_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售订单明细表';

-- ----------------------------------------
-- 10. 退货单(供应商)主表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS return_orders (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no     VARCHAR(30) UNIQUE NOT NULL COMMENT '退货单号',
    supplier_id  BIGINT NOT NULL COMMENT '供应商ID',
    status       VARCHAR(20) DEFAULT 'draft' COMMENT 'draft/submitted/approved/returned/refunded/completed/cancelled',
    total_amount DOUBLE DEFAULT 0 COMMENT '退货总金额',
    remark       VARCHAR(200) COMMENT '备注',
    created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (supplier_id) REFERENCES suppliers(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='供应商退货单主表';

-- ----------------------------------------
-- 11. 退货单(供应商)明细表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS return_order_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT NOT NULL COMMENT '退货单ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    quantity   INT NOT NULL COMMENT '退货数量',
    unit_price DOUBLE NOT NULL COMMENT '退货单价',
    subtotal   DOUBLE COMMENT '小计金额',
    FOREIGN KEY (order_id) REFERENCES return_orders(id),
    FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='供应商退货明细表';

-- ----------------------------------------
-- 12. 客户退货单主表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS customer_return_orders (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no     VARCHAR(30) UNIQUE NOT NULL COMMENT '退货单号',
    customer_id  BIGINT NOT NULL COMMENT '客户ID',
    status       VARCHAR(20) DEFAULT 'draft' COMMENT 'draft/submitted/approved/received/refunded/completed/cancelled',
    total_amount DOUBLE DEFAULT 0 COMMENT '退货总金额',
    remark       VARCHAR(200) COMMENT '备注',
    created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id) REFERENCES customers(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户退货单主表';

-- ----------------------------------------
-- 13. 客户退货单明细表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS customer_return_order_items (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT NOT NULL COMMENT '退货单ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    quantity   INT NOT NULL COMMENT '退货数量',
    unit_price DOUBLE NOT NULL COMMENT '退货单价',
    subtotal   DOUBLE COMMENT '小计金额',
    FOREIGN KEY (order_id) REFERENCES customer_return_orders(id),
    FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户退货明细表';

-- ----------------------------------------
-- 14. 商品报损单表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS damage_reports (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_no   VARCHAR(30) UNIQUE NOT NULL COMMENT '报损单号',
    product_id  BIGINT NOT NULL COMMENT '商品ID',
    quantity    INT NOT NULL COMMENT '报损数量',
    reason      VARCHAR(50) NOT NULL COMMENT '报损原因',
    remark      VARCHAR(200) COMMENT '备注',
    status      VARCHAR(20) DEFAULT 'draft' COMMENT 'draft/submitted/approved/executed/cancelled',
    loss_amount DOUBLE DEFAULT 0 COMMENT '损失金额',
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品报损单表';

-- ----------------------------------------
-- 15. 商品报溢单表
-- ----------------------------------------
CREATE TABLE IF NOT EXISTS overflow_reports (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_no  VARCHAR(30) UNIQUE NOT NULL COMMENT '报溢单号',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    quantity   INT NOT NULL COMMENT '报溢数量',
    reason     VARCHAR(50) NOT NULL COMMENT '报溢原因',
    remark     VARCHAR(200) COMMENT '备注',
    status     VARCHAR(20) DEFAULT 'draft' COMMENT 'draft/submitted/approved/executed/cancelled',
    amount     DOUBLE DEFAULT 0 COMMENT '金额',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (product_id) REFERENCES products(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品报溢单表';
