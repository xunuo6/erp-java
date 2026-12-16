-- H2 测试专用建表脚本（MySQL 兼容模式），字段与生产 schema.sql 一致

-- 为 H2 注册 MySQL DATE_FORMAT 兼容别名（仅测试环境用）
CREATE ALIAS IF NOT EXISTS DATE_FORMAT FOR "com.xunuo.erp.test.H2Compat.dateFormat";

CREATE TABLE IF NOT EXISTS suppliers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL, contact_person VARCHAR(50), phone VARCHAR(20),
    email VARCHAR(100), address VARCHAR(200), rating INT DEFAULT 3,
    cooperation_history TEXT, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS customers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL, contact_person VARCHAR(50), phone VARCHAR(20),
    email VARCHAR(100), address VARCHAR(200), region VARCHAR(50), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS products (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(50) UNIQUE NOT NULL, name VARCHAR(100) NOT NULL, category VARCHAR(50),
    model VARCHAR(100), manufacturer VARCHAR(100), unit VARCHAR(20) DEFAULT '个',
    purchase_price DOUBLE DEFAULT 0, sale_price DOUBLE DEFAULT 0, safety_stock INT DEFAULT 10,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS inventory (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT UNIQUE NOT NULL,
    quantity INT DEFAULT 0, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS inventory_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, product_id BIGINT NOT NULL, change_type VARCHAR(20),
    change_quantity INT NOT NULL, before_quantity INT, after_quantity INT,
    reference_no VARCHAR(50), remark VARCHAR(200), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_il_pc (product_id, created_at));
CREATE TABLE IF NOT EXISTS purchase_orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(50) UNIQUE NOT NULL,
    supplier_id BIGINT NOT NULL, status VARCHAR(20) DEFAULT 'draft', total_amount DOUBLE DEFAULT 0,
    remark VARCHAR(200), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_po_su (status, updated_at));
CREATE TABLE IF NOT EXISTS purchase_order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
    quantity INT NOT NULL, unit_price DOUBLE NOT NULL, subtotal DOUBLE, INDEX idx_poi_o (order_id));
CREATE TABLE IF NOT EXISTS sales_orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(50) UNIQUE NOT NULL,
    customer_id BIGINT NOT NULL, status VARCHAR(20) DEFAULT 'draft', total_amount DOUBLE DEFAULT 0,
    remark VARCHAR(200), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_so_su (status, updated_at));
CREATE TABLE IF NOT EXISTS sales_order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
    quantity INT NOT NULL, unit_price DOUBLE NOT NULL, subtotal DOUBLE, cost_price DOUBLE NOT NULL DEFAULT 0,
    INDEX idx_soi_o (order_id), INDEX idx_soi_p (product_id));
CREATE TABLE IF NOT EXISTS return_orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(30) UNIQUE NOT NULL,
    supplier_id BIGINT NOT NULL, status VARCHAR(20) DEFAULT 'draft', total_amount DOUBLE DEFAULT 0,
    remark VARCHAR(200), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS return_order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
    quantity INT NOT NULL, unit_price DOUBLE NOT NULL, subtotal DOUBLE);
CREATE TABLE IF NOT EXISTS customer_return_orders (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_no VARCHAR(30) UNIQUE NOT NULL,
    customer_id BIGINT NOT NULL, status VARCHAR(20) DEFAULT 'draft', total_amount DOUBLE DEFAULT 0,
    remark VARCHAR(200), created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS customer_return_order_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
    quantity INT NOT NULL, unit_price DOUBLE NOT NULL, subtotal DOUBLE);
CREATE TABLE IF NOT EXISTS damage_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, report_no VARCHAR(30) UNIQUE NOT NULL, product_id BIGINT NOT NULL,
    quantity INT NOT NULL, reason VARCHAR(50) NOT NULL, remark VARCHAR(200), status VARCHAR(20) DEFAULT 'draft',
    loss_amount DOUBLE DEFAULT 0, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
CREATE TABLE IF NOT EXISTS overflow_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, report_no VARCHAR(30) UNIQUE NOT NULL, product_id BIGINT NOT NULL,
    quantity INT NOT NULL, reason VARCHAR(50) NOT NULL, remark VARCHAR(200), status VARCHAR(20) DEFAULT 'draft',
    amount DOUBLE DEFAULT 0, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP);
