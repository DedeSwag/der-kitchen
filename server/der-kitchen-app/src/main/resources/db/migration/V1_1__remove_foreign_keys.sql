-- 兼容已经执行过旧版 V1 的数据库。
-- 可由 Flyway 在 V1 后执行，也可单独在 PostgreSQL 中执行。
-- 删除当前 schema 下的全部外键，只保留业务关联字段和索引。
DO $$
DECLARE
    fk RECORD;
BEGIN
    FOR fk IN
        SELECT namespace.nspname AS schema_name,
               relation.relname AS table_name,
               constraint_info.conname AS constraint_name
        FROM pg_constraint constraint_info
        JOIN pg_class relation ON relation.oid = constraint_info.conrelid
        JOIN pg_namespace namespace ON namespace.oid = relation.relnamespace
        WHERE constraint_info.contype = 'f'
          AND namespace.nspname = current_schema()
    LOOP
        EXECUTE format(
            'ALTER TABLE %I.%I DROP CONSTRAINT %I',
            fk.schema_name,
            fk.table_name,
            fk.constraint_name
        );
    END LOOP;
END
$$;
