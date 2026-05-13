-- pgvector extension (requires pgvector installed on Postgres).
CREATE EXTENSION IF NOT EXISTS vector;

-- Document metadata.
CREATE TABLE IF NOT EXISTS documents (
    id BIGSERIAL PRIMARY KEY,
    filename VARCHAR(512) NOT NULL,
    mime VARCHAR(255),
    size_bytes BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_documents_filename ON documents(filename);
CREATE INDEX IF NOT EXISTS idx_documents_created_at ON documents(created_at DESC);

CREATE TABLE IF NOT EXISTS rag_chunks (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT,
    tenant_id VARCHAR(128),
    source VARCHAR(255) NOT NULL,
    source_type VARCHAR(64) NOT NULL DEFAULT 'document',
    product_id BIGINT,
    category_id BIGINT,
    sku_id BIGINT,
    content TEXT NOT NULL,
    score DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    embedding vector(1536),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Keep existing databases compatible when schema.sql is re-run.
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS document_id BIGINT;
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(128);
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS source_type VARCHAR(64) NOT NULL DEFAULT 'document';
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS product_id BIGINT;
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS category_id BIGINT;
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS sku_id BIGINT;
ALTER TABLE IF EXISTS rag_chunks ADD COLUMN IF NOT EXISTS embedding vector(1536);

-- Query code uses cosine distance (<=>), so the index uses vector_cosine_ops.
CREATE INDEX IF NOT EXISTS idx_rag_chunks_embedding_hnsw ON rag_chunks
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64)
    WHERE embedding IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_rag_chunks_source ON rag_chunks(source);
CREATE INDEX IF NOT EXISTS idx_rag_chunks_source_type ON rag_chunks(source_type);
CREATE INDEX IF NOT EXISTS idx_rag_chunks_document_id ON rag_chunks(document_id);
CREATE INDEX IF NOT EXISTS idx_rag_chunks_product_id ON rag_chunks(product_id);

CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(128) NOT NULL,
    session_id VARCHAR(128) NOT NULL,
    role VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_chat_messages_user_session_id ON chat_messages(user_id, session_id, id DESC);
CREATE INDEX IF NOT EXISTS idx_chat_messages_created_at ON chat_messages(created_at);

-- Ecommerce scenario MVP.
CREATE TABLE IF NOT EXISTS commerce_categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(128) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE IF NOT EXISTS commerce_products (
    id BIGSERIAL PRIMARY KEY,
    category_id BIGINT REFERENCES commerce_categories(id),
    name VARCHAR(255) NOT NULL,
    brand VARCHAR(128) NOT NULL,
    description TEXT,
    tags TEXT,
    rating DOUBLE PRECISION NOT NULL DEFAULT 0,
    sales INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (brand, name)
);

CREATE TABLE IF NOT EXISTS commerce_skus (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL REFERENCES commerce_products(id),
    sku_name VARCHAR(255) NOT NULL,
    price NUMERIC(10, 2) NOT NULL,
    stock INTEGER NOT NULL DEFAULT 0,
    image_url TEXT,
    attributes JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (product_id, sku_name)
);

CREATE INDEX IF NOT EXISTS idx_commerce_products_category_id ON commerce_products(category_id);
CREATE INDEX IF NOT EXISTS idx_commerce_products_status ON commerce_products(status);
CREATE INDEX IF NOT EXISTS idx_commerce_skus_product_id ON commerce_skus(product_id);
CREATE INDEX IF NOT EXISTS idx_commerce_skus_price ON commerce_skus(price);
CREATE INDEX IF NOT EXISTS idx_commerce_skus_stock ON commerce_skus(stock);

-- Remove old demo rows that were created before SQL initialization was forced to UTF-8.
DELETE FROM rag_chunks existing
USING commerce_products p
WHERE existing.source_type = 'product'
  AND existing.product_id = p.id
  AND p.brand IN ('SoundBee', 'NovaTech')
  AND p.name NOT IN ('AirLite 学生蓝牙耳机', 'BassPro 降噪蓝牙耳机', 'NoteGo 14 轻薄本');

DELETE FROM commerce_skus s
USING commerce_products p
WHERE s.product_id = p.id
  AND p.brand IN ('SoundBee', 'NovaTech')
  AND p.name NOT IN ('AirLite 学生蓝牙耳机', 'BassPro 降噪蓝牙耳机', 'NoteGo 14 轻薄本');

DELETE FROM commerce_products p
WHERE p.brand IN ('SoundBee', 'NovaTech')
  AND p.name NOT IN ('AirLite 学生蓝牙耳机', 'BassPro 降噪蓝牙耳机', 'NoteGo 14 轻薄本');

INSERT INTO commerce_categories (name, description) VALUES
    ('蓝牙耳机', '面向音乐、通话、通勤和学习场景的无线耳机。'),
    ('智能手机', '移动通信、日常娱乐和生产力设备。'),
    ('笔记本电脑', '学习、办公、创作和游戏使用的便携电脑。')
ON CONFLICT (name) DO UPDATE SET
    description = EXCLUDED.description;

INSERT INTO commerce_products (category_id, name, brand, description, tags, rating, sales)
SELECT id, 'AirLite 学生蓝牙耳机', 'SoundBee',
       '轻量半入耳设计，单次续航 8 小时，配合充电仓最长 40 小时，适合学生党和通勤使用。',
       '耳机,学生,续航,通勤,高性价比', 4.7, 3860
FROM commerce_categories WHERE name = '蓝牙耳机'
ON CONFLICT (brand, name) DO UPDATE SET
    category_id = EXCLUDED.category_id,
    description = EXCLUDED.description,
    tags = EXCLUDED.tags,
    rating = EXCLUDED.rating,
    sales = EXCLUDED.sales,
    status = 'ACTIVE';

INSERT INTO commerce_products (category_id, name, brand, description, tags, rating, sales)
SELECT id, 'BassPro 降噪蓝牙耳机', 'SoundBee',
       '主动降噪、低延迟游戏模式和重低音调校，适合通勤、游戏和影音娱乐。',
       '耳机,降噪,低延迟,重低音,游戏', 4.6, 2140
FROM commerce_categories WHERE name = '蓝牙耳机'
ON CONFLICT (brand, name) DO UPDATE SET
    category_id = EXCLUDED.category_id,
    description = EXCLUDED.description,
    tags = EXCLUDED.tags,
    rating = EXCLUDED.rating,
    sales = EXCLUDED.sales,
    status = 'ACTIVE';

INSERT INTO commerce_products (category_id, name, brand, description, tags, rating, sales)
SELECT id, 'NoteGo 14 轻薄本', 'NovaTech',
       '14 英寸轻薄办公本，16GB 内存，适合学生写作业、网课、办公和轻度编程。',
       '笔记本,学生,办公,轻薄,编程', 4.8, 1280
FROM commerce_categories WHERE name = '笔记本电脑'
ON CONFLICT (brand, name) DO UPDATE SET
    category_id = EXCLUDED.category_id,
    description = EXCLUDED.description,
    tags = EXCLUDED.tags,
    rating = EXCLUDED.rating,
    sales = EXCLUDED.sales,
    status = 'ACTIVE';

INSERT INTO commerce_skus (product_id, sku_name, price, stock, image_url, attributes)
SELECT id, '米白色 标准版', 199.00, 120, '',
       '{"color":"米白色","battery":"40小时","noiseCancellation":"通话降噪"}'::jsonb
FROM commerce_products WHERE brand = 'SoundBee' AND name = 'AirLite 学生蓝牙耳机'
ON CONFLICT (product_id, sku_name) DO UPDATE SET
    price = EXCLUDED.price,
    stock = EXCLUDED.stock,
    image_url = EXCLUDED.image_url,
    attributes = EXCLUDED.attributes;

INSERT INTO commerce_skus (product_id, sku_name, price, stock, image_url, attributes)
SELECT id, '曜石黑 降噪版', 299.00, 64, '',
       '{"color":"曜石黑","battery":"36小时","noiseCancellation":"主动降噪","latency":"60ms低延迟"}'::jsonb
FROM commerce_products WHERE brand = 'SoundBee' AND name = 'BassPro 降噪蓝牙耳机'
ON CONFLICT (product_id, sku_name) DO UPDATE SET
    price = EXCLUDED.price,
    stock = EXCLUDED.stock,
    image_url = EXCLUDED.image_url,
    attributes = EXCLUDED.attributes;

INSERT INTO commerce_skus (product_id, sku_name, price, stock, image_url, attributes)
SELECT id, '银色 16GB+512GB', 4299.00, 18, '',
       '{"color":"银色","memory":"16GB","storage":"512GB","weight":"1.35kg"}'::jsonb
FROM commerce_products WHERE brand = 'NovaTech' AND name = 'NoteGo 14 轻薄本'
ON CONFLICT (product_id, sku_name) DO UPDATE SET
    price = EXCLUDED.price,
    stock = EXCLUDED.stock,
    image_url = EXCLUDED.image_url,
    attributes = EXCLUDED.attributes;

-- Generated ecommerce test catalog: 600 products and 600 SKUs.
-- RAG product chunks are generated by KnowledgeSeedRunner through the ingestion pipeline.
-- These rows are synthetic data for RAG/Agent testing only.
INSERT INTO commerce_categories (name, description) VALUES
    ('智能手表', '运动健康、消息提醒和轻量智能场景的可穿戴设备。'),
    ('家用电器', '面向家庭清洁、厨房和日常生活的智能家电。'),
    ('运动户外', '跑步、骑行、露营和健身训练相关装备。'),
    ('美妆个护', '护肤、清洁、护理和个人形象管理用品。'),
    ('办公外设', '键盘、鼠标、显示器、拓展坞等办公效率配件。')
ON CONFLICT (name) DO UPDATE SET
    description = EXCLUDED.description;

WITH generated_products AS (
    SELECT gs AS n,
           CASE gs % 8
               WHEN 0 THEN '蓝牙耳机'
               WHEN 1 THEN '智能手机'
               WHEN 2 THEN '笔记本电脑'
               WHEN 3 THEN '智能手表'
               WHEN 4 THEN '家用电器'
               WHEN 5 THEN '运动户外'
               WHEN 6 THEN '美妆个护'
               ELSE '办公外设'
           END AS category_name,
           'DemoBrand' || LPAD(((gs - 1) % 40 + 1)::text, 2, '0') AS brand,
           CASE gs % 8
               WHEN 0 THEN 'AirPods 风格长续航蓝牙耳机 T'
               WHEN 1 THEN 'VisionMax 高刷智能手机 T'
               WHEN 2 THEN 'WorkBook 轻薄办公笔记本 T'
               WHEN 3 THEN 'HealthRing 运动智能手表 T'
               WHEN 4 THEN 'CleanHome 智能家用电器 T'
               WHEN 5 THEN 'TrailGo 运动户外装备 T'
               WHEN 6 THEN 'GlowCare 美妆个护套装 T'
               ELSE 'DeskPro 办公外设套装 T'
           END || LPAD(gs::text, 4, '0') AS name,
           CASE gs % 8
               WHEN 0 THEN '适合学生、通勤和运动使用，强调蓝牙连接、续航、轻量佩戴和高性价比。'
               WHEN 1 THEN '适合拍照、游戏、日常办公和长续航使用，强调屏幕、影像和快充体验。'
               WHEN 2 THEN '适合网课、办公、轻度编程和移动创作，强调轻薄机身、内存和续航。'
               WHEN 3 THEN '适合运动健康监测、消息提醒和睡眠管理，强调轻量佩戴和防水能力。'
               WHEN 4 THEN '适合家庭清洁、厨房料理和智能生活，强调低噪音、节能和易维护。'
               WHEN 5 THEN '适合跑步、骑行、露营和健身训练，强调耐用、防水和便携。'
               WHEN 6 THEN '适合日常清洁、护肤和个人护理，强调温和配方和便携使用。'
               ELSE '适合办公、学习和桌面效率提升，强调稳定连接、人体工学和兼容性。'
           END AS description,
           CASE gs % 8
               WHEN 0 THEN '耳机,蓝牙耳机,学生,通勤,续航,高性价比'
               WHEN 1 THEN '手机,智能手机,拍照,游戏,快充,高刷'
               WHEN 2 THEN '电脑,笔记本,轻薄,办公,网课,编程'
               WHEN 3 THEN '手表,智能手表,运动,健康,睡眠,防水'
               WHEN 4 THEN '家电,家用电器,智能,清洁,厨房,节能'
               WHEN 5 THEN '运动,户外,露营,跑步,骑行,防水'
               WHEN 6 THEN '美妆,个护,护肤,清洁,护理,便携'
               ELSE '办公,外设,键盘,鼠标,显示器,效率'
           END AS tags,
           ROUND((4.1 + ((gs % 9) * 0.1))::numeric, 1)::double precision AS rating,
           100 + (gs * 37 % 9000) AS sales
    FROM generate_series(1, 600) AS gs
)
INSERT INTO commerce_products (category_id, name, brand, description, tags, rating, sales)
SELECT c.id, g.name, g.brand, g.description, g.tags, g.rating, g.sales
FROM generated_products g
JOIN commerce_categories c ON c.name = g.category_name
ON CONFLICT (brand, name) DO UPDATE SET
    category_id = EXCLUDED.category_id,
    description = EXCLUDED.description,
    tags = EXCLUDED.tags,
    rating = EXCLUDED.rating,
    sales = EXCLUDED.sales,
    status = 'ACTIVE';

WITH generated_skus AS (
    SELECT gs AS n,
           'DemoBrand' || LPAD(((gs - 1) % 40 + 1)::text, 2, '0') AS brand,
           CASE gs % 8
               WHEN 0 THEN 'AirPods 风格长续航蓝牙耳机 T'
               WHEN 1 THEN 'VisionMax 高刷智能手机 T'
               WHEN 2 THEN 'WorkBook 轻薄办公笔记本 T'
               WHEN 3 THEN 'HealthRing 运动智能手表 T'
               WHEN 4 THEN 'CleanHome 智能家用电器 T'
               WHEN 5 THEN 'TrailGo 运动户外装备 T'
               WHEN 6 THEN 'GlowCare 美妆个护套装 T'
               ELSE 'DeskPro 办公外设套装 T'
           END || LPAD(gs::text, 4, '0') AS product_name,
           CASE gs % 4
               WHEN 0 THEN '曜石黑 标准版'
               WHEN 1 THEN '云雾白 进阶版'
               WHEN 2 THEN '海盐蓝 长续航版'
               ELSE '星河银 专业版'
           END AS sku_name,
           CASE gs % 8
               WHEN 0 THEN 129 + (gs % 170)
               WHEN 1 THEN 1199 + (gs % 2400)
               WHEN 2 THEN 3299 + (gs % 2600)
               WHEN 3 THEN 199 + (gs % 900)
               WHEN 4 THEN 299 + (gs % 1800)
               WHEN 5 THEN 89 + (gs % 700)
               WHEN 6 THEN 59 + (gs % 500)
               ELSE 69 + (gs % 1200)
           END AS price,
           20 + (gs * 13 % 480) AS stock
    FROM generate_series(1, 600) AS gs
)
INSERT INTO commerce_skus (product_id, sku_name, price, stock, image_url, attributes)
SELECT p.id,
       g.sku_name,
       g.price,
       g.stock,
       '',
       jsonb_build_object(
           'series', 'bulk-test',
           'batchNo', g.n,
           'color', split_part(g.sku_name, ' ', 1),
           'warranty', CASE WHEN g.n % 3 = 0 THEN '2年' ELSE '1年' END,
           'scene', CASE g.n % 4 WHEN 0 THEN '学生' WHEN 1 THEN '通勤' WHEN 2 THEN '办公' ELSE '户外' END
       )
FROM generated_skus g
JOIN commerce_products p ON p.brand = g.brand AND p.name = g.product_name
ON CONFLICT (product_id, sku_name) DO UPDATE SET
    price = EXCLUDED.price,
    stock = EXCLUDED.stock,
    image_url = EXCLUDED.image_url,
    attributes = EXCLUDED.attributes;

-- Demo data for agent customer-service workflows.
-- These tables are not a real order/user system. They only provide stable test data
-- for tuning RAG, prompts, workflow routing, and tool-safety controls.
CREATE TABLE IF NOT EXISTS demo_customers (
    user_id VARCHAR(128) PRIMARY KEY,
    display_name VARCHAR(128) NOT NULL,
    masked_phone VARCHAR(32) NOT NULL,
    member_level VARCHAR(64) NOT NULL,
    default_city VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS demo_orders (
    order_no VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(128) NOT NULL REFERENCES demo_customers(user_id),
    status VARCHAR(64) NOT NULL,
    payment_status VARCHAR(64) NOT NULL,
    total_amount NUMERIC(10, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS demo_order_items (
    id BIGSERIAL PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL REFERENCES demo_orders(order_no),
    product_name VARCHAR(255) NOT NULL,
    sku_name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 1,
    price NUMERIC(10, 2) NOT NULL
);

CREATE TABLE IF NOT EXISTS demo_shipments (
    order_no VARCHAR(64) PRIMARY KEY REFERENCES demo_orders(order_no),
    carrier VARCHAR(128),
    tracking_no VARCHAR(128),
    shipment_status VARCHAR(64),
    last_event TEXT,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS demo_human_handoff_tickets (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(128) NOT NULL,
    session_id VARCHAR(128) NOT NULL,
    reason TEXT NOT NULL,
    summary TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    approval_state VARCHAR(32) NOT NULL DEFAULT 'CREATED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

ALTER TABLE demo_human_handoff_tickets
    ADD COLUMN IF NOT EXISTS approval_state VARCHAR(32) NOT NULL DEFAULT 'CREATED';
ALTER TABLE demo_human_handoff_tickets
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
UPDATE demo_human_handoff_tickets
SET approval_state = status
WHERE approval_state IS NULL OR approval_state = 'CREATED' AND status <> 'OPEN';
UPDATE demo_human_handoff_tickets
SET status = approval_state
WHERE status = 'OPEN' AND approval_state <> 'CREATED';

CREATE TABLE IF NOT EXISTS demo_approval_transitions (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL REFERENCES demo_human_handoff_tickets(id),
    from_state VARCHAR(32),
    to_state VARCHAR(32) NOT NULL,
    operator VARCHAR(128) NOT NULL,
    comment TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_demo_orders_user_id ON demo_orders(user_id);
CREATE INDEX IF NOT EXISTS idx_demo_handoff_user_id ON demo_human_handoff_tickets(user_id);
CREATE INDEX IF NOT EXISTS idx_demo_handoff_status ON demo_human_handoff_tickets(status);
CREATE INDEX IF NOT EXISTS idx_demo_approval_transitions_ticket_id ON demo_approval_transitions(ticket_id, id);

CREATE TABLE IF NOT EXISTS agent_tool_calls (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(128) NOT NULL,
    session_id VARCHAR(128) NOT NULL,
    workflow_type VARCHAR(64) NOT NULL,
    tool_name VARCHAR(128) NOT NULL,
    risk_level VARCHAR(32) NOT NULL,
    request_summary TEXT,
    response_summary TEXT,
    status VARCHAR(32) NOT NULL,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_agent_tool_calls_user_session ON agent_tool_calls(user_id, session_id, id DESC);
CREATE INDEX IF NOT EXISTS idx_agent_tool_calls_tool_name ON agent_tool_calls(tool_name);
CREATE INDEX IF NOT EXISTS idx_agent_tool_calls_created_at ON agent_tool_calls(created_at DESC);

INSERT INTO demo_customers (user_id, display_name, masked_phone, member_level, default_city) VALUES
    ('demo-user-1', '测试用户A', '138****5678', '金卡会员', '杭州'),
    ('demo-user-2', '测试用户B', '139****2468', '银卡会员', '上海')
ON CONFLICT (user_id) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    masked_phone = EXCLUDED.masked_phone,
    member_level = EXCLUDED.member_level,
    default_city = EXCLUDED.default_city;

INSERT INTO demo_orders (order_no, user_id, status, payment_status, total_amount) VALUES
    ('OD202605130001', 'demo-user-1', '已发货', '已支付', 199.00),
    ('OD202605130002', 'demo-user-1', '待发货', '已支付', 299.00),
    ('OD202605130003', 'demo-user-2', '已签收', '已支付', 4299.00)
ON CONFLICT (order_no) DO UPDATE SET
    user_id = EXCLUDED.user_id,
    status = EXCLUDED.status,
    payment_status = EXCLUDED.payment_status,
    total_amount = EXCLUDED.total_amount;

INSERT INTO demo_order_items (order_no, product_name, sku_name, quantity, price)
SELECT 'OD202605130001', 'AirLite 学生蓝牙耳机', '米白色 标准版', 1, 199.00
WHERE NOT EXISTS (SELECT 1 FROM demo_order_items WHERE order_no = 'OD202605130001');

INSERT INTO demo_order_items (order_no, product_name, sku_name, quantity, price)
SELECT 'OD202605130002', 'BassPro 降噪蓝牙耳机', '曜石黑 降噪版', 1, 299.00
WHERE NOT EXISTS (SELECT 1 FROM demo_order_items WHERE order_no = 'OD202605130002');

INSERT INTO demo_order_items (order_no, product_name, sku_name, quantity, price)
SELECT 'OD202605130003', 'NoteGo 14 轻薄本', '银色 16GB+512GB', 1, 4299.00
WHERE NOT EXISTS (SELECT 1 FROM demo_order_items WHERE order_no = 'OD202605130003');

INSERT INTO demo_shipments (order_no, carrier, tracking_no, shipment_status, last_event) VALUES
    ('OD202605130001', '顺丰速运', 'SF1234567890', '运输中', '包裹已离开发货仓，预计 2 天内送达。'),
    ('OD202605130002', '仓库待揽收', '', '待发货', '订单已支付，仓库正在准备出库。'),
    ('OD202605130003', '京东物流', 'JD9876543210', '已签收', '包裹已由本人签收。')
ON CONFLICT (order_no) DO UPDATE SET
    carrier = EXCLUDED.carrier,
    tracking_no = EXCLUDED.tracking_no,
    shipment_status = EXCLUDED.shipment_status,
    last_event = EXCLUDED.last_event,
    updated_at = CURRENT_TIMESTAMP;

-- Generated customer-service test orders: 600 orders, 600 order items and 600 shipment records.
-- These rows are synthetic data for Agent workflow and prompt testing only.
INSERT INTO demo_customers (user_id, display_name, masked_phone, member_level, default_city)
SELECT 'demo-user-' || gs,
       '测试用户' || gs,
       '13' || LPAD((100000000 + gs * 7919 % 900000000)::text, 9, '0'),
       CASE gs % 4
           WHEN 0 THEN '黑卡会员'
           WHEN 1 THEN '金卡会员'
           WHEN 2 THEN '银卡会员'
           ELSE '普通会员'
       END,
       CASE gs % 6
           WHEN 0 THEN '杭州'
           WHEN 1 THEN '上海'
           WHEN 2 THEN '北京'
           WHEN 3 THEN '深圳'
           WHEN 4 THEN '成都'
           ELSE '南京'
       END
FROM generate_series(3, 80) AS gs
ON CONFLICT (user_id) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    masked_phone = EXCLUDED.masked_phone,
    member_level = EXCLUDED.member_level,
    default_city = EXCLUDED.default_city;

WITH generated_orders AS (
    SELECT gs AS n,
           'OD202606' || LPAD(gs::text, 6, '0') AS order_no,
           CASE
               WHEN gs <= 300 THEN 'demo-user-1'
               WHEN gs <= 420 THEN 'demo-user-2'
               ELSE 'demo-user-' || (3 + (gs % 78))
           END AS user_id,
           CASE gs % 5
               WHEN 0 THEN '待发货'
               WHEN 1 THEN '已发货'
               WHEN 2 THEN '运输中'
               WHEN 3 THEN '已签收'
               ELSE '已取消'
           END AS status,
           CASE WHEN gs % 5 = 4 THEN '已退款' ELSE '已支付' END AS payment_status,
           (99 + (gs * 17 % 5600))::numeric(10, 2) AS total_amount,
           TIMESTAMP '2026-05-01 09:00:00' + (gs || ' minutes')::interval AS created_at
    FROM generate_series(1, 600) AS gs
)
INSERT INTO demo_orders (order_no, user_id, status, payment_status, total_amount, created_at)
SELECT order_no, user_id, status, payment_status, total_amount, created_at
FROM generated_orders
ON CONFLICT (order_no) DO UPDATE SET
    user_id = EXCLUDED.user_id,
    status = EXCLUDED.status,
    payment_status = EXCLUDED.payment_status,
    total_amount = EXCLUDED.total_amount,
    created_at = EXCLUDED.created_at;

DELETE FROM demo_order_items
WHERE order_no LIKE 'OD202606%';

WITH generated_items AS (
    SELECT gs AS n,
           'OD202606' || LPAD(gs::text, 6, '0') AS order_no,
           CASE gs % 8
               WHEN 0 THEN 'AirPods 风格长续航蓝牙耳机 T'
               WHEN 1 THEN 'VisionMax 高刷智能手机 T'
               WHEN 2 THEN 'WorkBook 轻薄办公笔记本 T'
               WHEN 3 THEN 'HealthRing 运动智能手表 T'
               WHEN 4 THEN 'CleanHome 智能家用电器 T'
               WHEN 5 THEN 'TrailGo 运动户外装备 T'
               WHEN 6 THEN 'GlowCare 美妆个护套装 T'
               ELSE 'DeskPro 办公外设套装 T'
           END || LPAD(gs::text, 4, '0') AS product_name,
           CASE gs % 4
               WHEN 0 THEN '曜石黑 标准版'
               WHEN 1 THEN '云雾白 进阶版'
               WHEN 2 THEN '海盐蓝 长续航版'
               ELSE '星河银 专业版'
           END AS sku_name,
           1 + (gs % 3) AS quantity,
           (99 + (gs * 17 % 5600))::numeric(10, 2) AS price
    FROM generate_series(1, 600) AS gs
)
INSERT INTO demo_order_items (order_no, product_name, sku_name, quantity, price)
SELECT order_no, product_name, sku_name, quantity, price
FROM generated_items;

WITH generated_shipments AS (
    SELECT gs AS n,
           'OD202606' || LPAD(gs::text, 6, '0') AS order_no,
           CASE gs % 5
               WHEN 0 THEN '仓库待揽收'
               WHEN 1 THEN '顺丰速运'
               WHEN 2 THEN '京东物流'
               WHEN 3 THEN '中通快递'
               ELSE '系统取消'
           END AS carrier,
           CASE gs % 5
               WHEN 0 THEN ''
               WHEN 4 THEN ''
               ELSE 'TRK' || LPAD((202606000000 + gs)::text, 12, '0')
           END AS tracking_no,
           CASE gs % 5
               WHEN 0 THEN '待发货'
               WHEN 1 THEN '已发货'
               WHEN 2 THEN '运输中'
               WHEN 3 THEN '已签收'
               ELSE '已取消'
           END AS shipment_status,
           CASE gs % 5
               WHEN 0 THEN '订单已支付，仓库正在排队出库。'
               WHEN 1 THEN '包裹已完成揽收，正在发往分拨中心。'
               WHEN 2 THEN '包裹运输中，预计 1-3 天送达。'
               WHEN 3 THEN '包裹已由本人或代收点签收。'
               ELSE '订单已取消，未生成有效物流。'
           END AS last_event,
           TIMESTAMP '2026-05-01 12:00:00' + (gs || ' minutes')::interval AS updated_at
    FROM generate_series(1, 600) AS gs
)
INSERT INTO demo_shipments (order_no, carrier, tracking_no, shipment_status, last_event, updated_at)
SELECT order_no, carrier, tracking_no, shipment_status, last_event, updated_at
FROM generated_shipments
ON CONFLICT (order_no) DO UPDATE SET
    carrier = EXCLUDED.carrier,
    tracking_no = EXCLUDED.tracking_no,
    shipment_status = EXCLUDED.shipment_status,
    last_event = EXCLUDED.last_event,
    updated_at = EXCLUDED.updated_at;
