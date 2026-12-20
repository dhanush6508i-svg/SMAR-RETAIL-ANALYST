-- ============================================================================
-- Retail Analytics, Dataset Management & Demand Forecasting System
-- Target Database: Neon PostgreSQL (PostgreSQL 15+)
-- ============================================================================

-- 1. Products Table
CREATE TABLE IF NOT EXISTS products (
    product_id      BIGSERIAL PRIMARY KEY,
    sku             VARCHAR(64) NOT NULL UNIQUE,
    product_name    VARCHAR(200) NOT NULL,
    category        VARCHAR(100) NOT NULL,
    price           NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    stock_quantity  INTEGER NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
    reorder_level   INTEGER NOT NULL DEFAULT 10 CHECK (reorder_level >= 0),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_products_category ON products (category);
CREATE INDEX IF NOT EXISTS idx_products_stock_reorder ON products (stock_quantity, reorder_level);

-- 2. Customers Table
CREATE TABLE IF NOT EXISTS customers (
    customer_id       BIGSERIAL PRIMARY KEY,
    customer_code     VARCHAR(64) NOT NULL UNIQUE,
    customer_name     VARCHAR(150) NOT NULL,
    email             VARCHAR(180),
    phone_number      VARCHAR(30),
    city              VARCHAR(100),
    registration_date DATE NOT NULL DEFAULT CURRENT_DATE,
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_customers_city ON customers (city);
CREATE INDEX IF NOT EXISTS idx_customers_email ON customers (email);

-- 3. Sales Transactions Table
-- Historical sales remain intact even when inventory levels change.
-- external_transaction_id ensures idempotent bulk imports; dedup_hash handles imports without transaction IDs.
CREATE TABLE IF NOT EXISTS sales (
    sale_id                 BIGSERIAL PRIMARY KEY,
    external_transaction_id VARCHAR(100) UNIQUE,
    dedup_hash              VARCHAR(64) UNIQUE,
    product_id              BIGINT NOT NULL REFERENCES products(product_id) ON DELETE RESTRICT,
    customer_id             BIGINT REFERENCES customers(customer_id) ON DELETE SET NULL,
    quantity                INTEGER NOT NULL CHECK (quantity > 0),
    unit_price              NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    total_amount            NUMERIC(14, 2) NOT NULL CHECK (total_amount >= 0),
    transaction_date        DATE NOT NULL,
    source                  VARCHAR(30) NOT NULL DEFAULT 'MANUAL', -- MANUAL | DATASET_IMPORT
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sales_transaction_date ON sales (transaction_date);
CREATE INDEX IF NOT EXISTS idx_sales_product_id ON sales (product_id);
CREATE INDEX IF NOT EXISTS idx_sales_customer_id ON sales (customer_id);
CREATE INDEX IF NOT EXISTS idx_sales_product_date ON sales (product_id, transaction_date);

-- 4. Inventory Transactions (Audit Trail)
CREATE TABLE IF NOT EXISTS inventory_transactions (
    inventory_tx_id BIGSERIAL PRIMARY KEY,
    product_id      BIGINT NOT NULL REFERENCES products(product_id) ON DELETE CASCADE,
    change_type     VARCHAR(30) NOT NULL, -- SALE, RESTOCK, ADJUSTMENT, DATASET_IMPORT
    quantity_change INTEGER NOT NULL,
    previous_stock  INTEGER NOT NULL,
    new_stock       INTEGER NOT NULL,
    reference_note  VARCHAR(255),
    recorded_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_inv_tx_product ON inventory_transactions (product_id);
CREATE INDEX IF NOT EXISTS idx_inv_tx_recorded_at ON inventory_transactions (recorded_at DESC);

-- 5. Dataset Import History
CREATE TABLE IF NOT EXISTS dataset_import_history (
    import_id       BIGSERIAL PRIMARY KEY,
    dataset_type    VARCHAR(40) NOT NULL, -- PRODUCTS, CUSTOMERS, SALES, INVENTORY, WORKBOOK
    file_name       VARCHAR(255) NOT NULL,
    total_rows      INTEGER NOT NULL DEFAULT 0,
    success_count   INTEGER NOT NULL DEFAULT 0,
    skipped_count   INTEGER NOT NULL DEFAULT 0,
    failed_count    INTEGER NOT NULL DEFAULT 0,
    status          VARCHAR(30) NOT NULL, -- COMPLETED, PARTIAL, FAILED
    error_summary   TEXT,
    imported_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_import_history_imported_at ON dataset_import_history (imported_at DESC);
