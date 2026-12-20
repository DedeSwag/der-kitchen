package com.der.kitchen.database;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseBaselineSourceTest {

    private static final List<String> FINAL_TABLES = List.of(
            "sys_user",
            "sys_file",
            "dish_category",
            "dish_info",
            "biz_order",
            "biz_order_item",
            "biz_order_event",
            "sys_notification",
            "biz_favorite"
    );

    @Test
    void containsVersionedMigrationsWithFinalTableNames() throws Exception {
        Path migrationDirectory = Path.of("src/main/resources/db/migration");
        try (var files = Files.list(migrationDirectory)) {
            assertThat(files.filter(path -> path.getFileName().toString().endsWith(".sql")).toList())
                    .extracting(path -> path.getFileName().toString())
                    .containsExactlyInAnyOrder(
                            "V1__init.sql",
                            "V1_1__remove_foreign_keys.sql",
                            "V2__monitor_tasks.sql",
                            "V3__monitor_multiple_recipients.sql",
                            "V4__dish_recipes.sql");
        }

        String sql = new ClassPathResource("db/migration/V1__init.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        FINAL_TABLES.forEach(table -> assertThat(sql).contains("CREATE TABLE " + table));
        assertThat(sql)
                .doesNotContain("CREATE TABLE users")
                .doesNotContain("CREATE TABLE categories")
                .doesNotContain("CREATE TABLE dishes")
                .doesNotContain("CREATE TABLE orders")
                .doesNotContain("CREATE TABLE order_items")
                .doesNotContain("CREATE TABLE favorites")
                .doesNotContain("CREATE TRIGGER")
                .doesNotContain("set_update_time")
                .doesNotContain("ALTER TABLE");
        // V1 已在真实数据库执行，必须保持不可变；历史外键由 V1.1 前向迁移删除。
        assertThat(sql).contains("CONSTRAINT fk_sys_file_upload_by FOREIGN KEY");

        String compatibilitySql = new ClassPathResource("db/migration/V1_1__remove_foreign_keys.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(compatibilitySql)
                .contains("constraint_info.contype = 'f'")
                .contains("DROP CONSTRAINT");

        String monitorSql = new ClassPathResource("db/migration/V2__monitor_tasks.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(monitorSql)
                .contains("CREATE TABLE sys_monitor_task")
                .contains("CREATE TABLE sys_monitor_run_log")
                .contains("CREATE TABLE sys_monitor_event")
                .contains("monitor_event_id")
                .doesNotContain("FOREIGN KEY")
                .doesNotContain("REFERENCES ")
                .doesNotContain("ck_sys_notification_source");

        String recipes = new ClassPathResource("db/migration/V4__dish_recipes.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(recipes).contains("ADD COLUMN kind", "ADD COLUMN cuisine_id", "ADD COLUMN ingredients",
                "ADD COLUMN steps", "uk_dish_catalog_key").doesNotContain("FOREIGN KEY", "REFERENCES ");

        String recipientsSql = new ClassPathResource("db/migration/V3__monitor_multiple_recipients.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(recipientsSql)
                .contains("ADD COLUMN recipient_ids JSONB")
                .contains("ALTER TABLE sys_monitor_task DROP COLUMN recipient_id")
                .contains("ALTER TABLE sys_monitor_event DROP COLUMN recipient_id")
                .doesNotContain("FOREIGN KEY")
                .doesNotContain("REFERENCES ");
    }
}
