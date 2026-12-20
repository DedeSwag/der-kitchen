package com.der.catalog;

import com.der.catalog.RecipeCatalog.Group;
import com.der.catalog.RecipeCatalog.Recipe;
import com.der.kitchen.file.config.MinioConfiguration;
import com.der.kitchen.file.config.MinioProperties;
import com.der.kitchen.file.image.ImageCompressUtil;
import com.der.kitchen.file.minio.MinioTemplate;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;

/**
 * 独立离线工具，不在业务应用扫描范围内。显式 --apply 才迁移并写入。
 * 只加载数据源、Flyway 和存储，不启动业务定时任务、微信投递或 Web 服务。
 */
@Configuration(proxyBeanMethods = false)
@ImportAutoConfiguration({DataSourceAutoConfiguration.class, FlywayAutoConfiguration.class})
@EnableConfigurationProperties(MinioProperties.class)
@Import(MinioConfiguration.class)
public class CatalogImporter {

    public static void main(String[] args) throws Exception {
        var dir = Path.of(System.getProperty("catalog.dir", "catalog"));
        RecipeCatalog catalog = RecipeCatalog.read(dir);
        System.out.printf("Validated %d recipes, %d categories.%n", catalog.recipes().size(), catalog.categories().size());
        if (args.length == 0) return;
        if (args.length != 1 || !Set.of("--apply", "--verify").contains(args[0])) {
            throw new IllegalArgumentException("Expected --apply, --verify, or no arguments for offline validation");
        }
        boolean apply = args[0].equals("--apply");
        try (var context = new SpringApplicationBuilder(CatalogImporter.class)
                .web(WebApplicationType.NONE)
                .run("--spring.flyway.enabled=" + apply)) {
            var store = new ImportStore(context.getBean(DataSource.class), context.getBean(MinioTemplate.class),
                    context.getBean(MinioProperties.class).getBucket(), dir);
            if (apply) store.insert(catalog);
            else store.verify(catalog, context.getBean(MinioClient.class));
        }
    }

    private record Photo(String key, int bytes, String thumb, int thumbBytes) {}
    private record ImportStore(DataSource dataSource, MinioTemplate storage, String bucket, Path directory) {
        private static final String AUTHOR = "recipe-catalog";

        void insert(RecipeCatalog catalog) throws Exception {
            var jdbc = new JdbcTemplate(dataSource);
            Set<String> imported = new HashSet<>(jdbc.queryForList(
                    "SELECT catalog_key FROM dish_info WHERE catalog_key IS NOT NULL", String.class));
            Set<String> names = new HashSet<>(jdbc.queryForList(
                    "SELECT name FROM dish_info WHERE NOT deleted", String.class));
            var pending = new ArrayList<Recipe>();
            for (var recipe : catalog.recipes()) {
                if (imported.contains(recipe.key())) continue;
                if (names.contains(recipe.name())) {
                    System.out.println("Preserved existing dish: " + recipe.name());
                    continue;
                }
                pending.add(recipe);
            }
            System.out.printf("Adding %d recipes. Existing dishes will be preserved.%n", pending.size());
            if (pending.isEmpty()) return;
            var admins = jdbc.queryForList("""
                    SELECT id FROM sys_user WHERE role='admin' AND status='active' AND NOT deleted
                    ORDER BY id
                    """, Long.class);
            Long owner = Long.getLong("catalog.owner");
            if (owner == null && admins.size() == 1) owner = admins.get(0);
            if (owner == null || !admins.contains(owner)) {
                throw new IllegalArgumentException("Specify an active admin ID with -Dcatalog.owner");
            }
            final long uploader = owner;
            var prefix = "images/catalog/" + UUID.randomUUID() + "/";
            var photos = new ConcurrentHashMap<String, Photo>();
            var uploaded = new ConcurrentLinkedQueue<String>();
            // 先上传，避免把跨网络的对象存储请求放进数据库事务。
            try {
                var compressor = new ImageCompressUtil();
                parallel(pending, recipe -> {
                    byte[] bytes = Files.readAllBytes(imagePath(recipe));
                    byte[] thumb = compressor.thumbnail(bytes, "jpg").getBytes();
                    String key = prefix + recipe.key() + ".jpg";
                    String thumbKey = prefix + "thumb/" + recipe.key() + ".jpg";
                    storage.upload(bucket, key, new ByteArrayInputStream(bytes), bytes.length, "image/jpeg");
                    uploaded.add(key);
                    storage.upload(bucket, thumbKey, new ByteArrayInputStream(thumb), thumb.length, "image/jpeg");
                    uploaded.add(thumbKey);
                    photos.put(recipe.key(), new Photo(key, bytes.length, thumbKey, thumb.length));
                });
                Collections.reverse(pending); // 创建时间相同时按 id 倒序，优先展示客家菜。
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)).executeWithoutResult(tx -> {
                    Map<String, Long> groups = new HashMap<>();
                    for (Group group : catalog.categories()) {
                        groups.put(group.kind() + "/" + group.name(), ensureGroup(jdbc, group));
                    }
                    for (Recipe r : pending) {
                        insertDish(jdbc, r, photos.get(r.key()), uploader, groups);
                    }
                });
            } catch (Exception error) {
                // 提交结果不明确时先查引用。存储补偿只触及本次 UUID 前缀下的对象。
                try {
                    Long count = jdbc.queryForObject("SELECT count(*) FROM sys_file WHERE bucket=? AND file_key LIKE ?",
                            Long.class, bucket, prefix + "%");
                    if (Long.valueOf(0).equals(count)) {
                        for (String key : uploaded) {
                            try {
                                storage.delete(bucket, key);
                            } catch (RuntimeException cleanup) {
                                error.addSuppressed(cleanup);
                            }
                        }
                    }
                } catch (RuntimeException cleanup) {
                    error.addSuppressed(cleanup);
                }
                System.err.println("Import failed. Inspect storage prefix " + prefix);
                throw error;
            }
            System.out.printf("Committed %d dishes and %d image objects.%n", pending.size(), uploaded.size());
        }

        private long ensureGroup(JdbcTemplate jdbc, Group g) {
            jdbc.update("""
                    INSERT INTO dish_category(kind, name, description, sort_order, create_by, update_by)
                    VALUES (?, ?, ?, ?, ?, ?)
                    ON CONFLICT (kind, name) WHERE NOT deleted DO UPDATE
                    SET description=excluded.description, update_time=now(), update_by=excluded.update_by
                    WHERE dish_category.description IS NULL AND dish_category.create_by='system'
                    """, g.kind(), g.name(), g.description(), g.sortOrder(), AUTHOR, AUTHOR);
            return jdbc.queryForObject("""
                    SELECT id FROM dish_category WHERE kind=? AND name=? AND NOT deleted FOR SHARE
                    """, Long.class, g.kind(), g.name());
        }

        private void insertDish(JdbcTemplate jdbc, Recipe r, Photo photo, long owner, Map<String, Long> groups) {
            Long fileId = jdbc.queryForObject("""
                    INSERT INTO sys_file(original_name, file_key, bucket, size_bytes, mime_type, thumb_key,
                        thumb_size_bytes, thumb_mime_type, upload_by, create_by, update_by)
                    VALUES (?, ?, ?, ?, 'image/jpeg', ?, ?, 'image/jpeg', ?, ?, ?) RETURNING id
                    """, Long.class, r.name() + ".jpg", photo.key(), bucket, photo.bytes(), photo.thumb(),
                    photo.thumbBytes(), owner, AUTHOR, AUTHOR);
            jdbc.update("""
                    INSERT INTO dish_info(catalog_key, name, category_id, cuisine_id, region, description, cooking_time,
                        servings, ingredients, steps, image_file_id, create_by, update_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, r.key(), r.name(), groups.get("menu/" + r.category()), groups.get("cuisine/" + r.cuisine()),
                    r.region(), r.description(), r.minutes(), r.servings(), String.join("\n", r.ingredients()),
                    String.join("\n", r.steps()), fileId, AUTHOR, AUTHOR);
        }

        private Path imagePath(Recipe r) {
            return directory.resolve("images").resolve(r.key() + ".jpg");
        }

        void verify(RecipeCatalog catalog, MinioClient client) throws Exception {
            Map<String, Photo> photos = new HashMap<>();
            Map<String, Recipe> stored = new HashMap<>();
            new JdbcTemplate(dataSource).query("""
                    SELECT d.catalog_key, f.file_key, f.size_bytes, f.thumb_key, f.thumb_size_bytes,
                           d.name, c.name AS cuisine, d.region, m.name AS menu, d.cooking_time, d.servings,
                           d.description, d.ingredients, d.steps
                    FROM dish_info d
                    JOIN dish_category m ON m.id=d.category_id AND m.kind='menu' AND NOT m.deleted
                    JOIN dish_category c ON c.id=d.cuisine_id AND c.kind='cuisine' AND NOT c.deleted
                    JOIN sys_file f ON f.id=d.image_file_id AND NOT f.deleted
                    WHERE d.catalog_key IS NOT NULL AND NOT d.deleted AND f.bucket=?
                      AND d.servings>0 AND d.cooking_time>0 AND length(trim(d.description))>0
                      AND array_length(string_to_array(d.ingredients, chr(10)), 1)>=3
                      AND array_length(string_to_array(d.steps, chr(10)), 1)>=3
                    """, rs -> {
                String key = rs.getString("catalog_key");
                photos.put(key, new Photo(rs.getString("file_key"), rs.getInt("size_bytes"),
                        rs.getString("thumb_key"), rs.getInt("thumb_size_bytes")));
                stored.put(key, new Recipe(key, rs.getString("name"), rs.getString("cuisine"),
                        rs.getString("region"), rs.getString("menu"), rs.getInt("cooking_time"),
                        rs.getInt("servings"), rs.getString("description"),
                        rs.getString("ingredients").lines().toList(), rs.getString("steps").lines().toList()));
            }, bucket);
            for (var expected : catalog.recipes()) {
                if (!expected.equals(stored.get(expected.key()))) {
                    throw new IllegalStateException("Missing or edited recipe " + expected.key());
                }
            }
            parallel(catalog.recipes(), r -> {
                var photo = photos.get(r.key());
                try (var stream = client.getObject(GetObjectArgs.builder().bucket(bucket).object(photo.key()).build())) {
                    byte[] content = stream.readAllBytes();
                    if (content.length != photo.bytes() || !RecipeCatalog.digest(content)
                            .equals(RecipeCatalog.digest(Files.readAllBytes(imagePath(r))))) {
                        throw new IllegalStateException("Changed image " + r.key());
                    }
                }
                try (var stream = client.getObject(GetObjectArgs.builder().bucket(bucket).object(photo.thumb()).build())) {
                    byte[] thumb = stream.readAllBytes();
                    var image = ImageIO.read(new ByteArrayInputStream(thumb));
                    if (thumb.length != photo.thumbBytes() || image == null || image.getWidth() != 320
                            || !photo.thumb().endsWith("/" + r.key() + ".jpg")) {
                        throw new IllegalStateException("Invalid thumbnail " + r.key());
                    }
                }
            });
            System.out.printf("Verified %d database records, originals and thumbnails.%n", catalog.recipes().size());
        }

        private interface Task {
            void run(Recipe r) throws Exception;
        }

        private void parallel(List<Recipe> recipes, Task task) throws Exception {
            var pool = Executors.newFixedThreadPool(5);
            try {
                var jobs = recipes.stream().<java.util.concurrent.Callable<Void>>map(r -> () -> {
                    task.run(r);
                    return null;
                }).toList();
                for (var future : pool.invokeAll(jobs)) future.get();
            } finally {
                pool.shutdownNow();
            }
        }
    }
}
