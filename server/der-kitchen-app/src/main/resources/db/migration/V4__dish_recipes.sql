-- 用餐分类和菜系独立排序、编辑和控制可见性。原有分类均为用餐分类。
ALTER TABLE dish_category
    ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'menu',
    ADD COLUMN description VARCHAR(200),
    ADD CONSTRAINT ck_dish_category_kind CHECK (kind IN ('menu', 'cuisine'));

CREATE UNIQUE INDEX uk_dish_category_kind_name
    ON dish_category(kind, name) WHERE deleted = FALSE;
DROP INDEX uk_dish_category_name;

-- 旧菜品没有配方和地域信息也可正常点餐。用料与做法均按行存放。
ALTER TABLE dish_info
    ADD COLUMN cuisine_id BIGINT,
    ADD COLUMN region VARCHAR(20),
    ADD COLUMN servings INTEGER,
    ADD COLUMN ingredients VARCHAR(2000),
    ADD COLUMN steps VARCHAR(4000),
    ADD COLUMN catalog_key VARCHAR(64),
    ADD CONSTRAINT ck_dish_servings CHECK (servings BETWEEN 1 AND 50);

CREATE INDEX idx_dish_info_cuisine ON dish_info(cuisine_id) WHERE deleted = FALSE;
-- 即使管理员改名或删除菜品，也不在重复导入时重新创建。
CREATE UNIQUE INDEX uk_dish_catalog_key ON dish_info(catalog_key) WHERE catalog_key IS NOT NULL;
