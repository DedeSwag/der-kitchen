package com.der.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/** 入库前完整检查本地菜谱和配图，无需数据库或网络。 */
record RecipeCatalog(List<Group> categories, List<Recipe> recipes) {
    record Group(String kind, String name, String description, int sortOrder) {}

    record Recipe(String key, String name, String cuisine, String region, String category,
                  int minutes, int servings, String description, List<String> ingredients, List<String> steps) {}

    static RecipeCatalog read(Path directory) throws IOException {
        ObjectMapper json = new ObjectMapper();
        RecipeCatalog catalog = json.readValue(directory.resolve("catalog.json").toFile(), RecipeCatalog.class);
        Set<String> groups = new HashSet<>();
        for (Group g : catalog.categories) {
            check(Set.of("menu", "cuisine").contains(g.kind) && g.sortOrder >= 0, g.name);
            check(groups.add(g.kind + "/" + g.name) && valid(g.name, 20) && valid(g.description, 200), g.name);
        }
        Set<String> keys = new HashSet<>();
        Set<String> names = new HashSet<>();
        Set<String> images = new HashSet<>();
        check(!catalog.recipes.isEmpty(), "空菜谱");
        for (Recipe r : catalog.recipes) {
            check(r.key.matches("cn-[0-9]{3,6}") && keys.add(r.key), r.key);
            check(valid(r.name, 20) && names.add(r.name), r.key + " 菜名");
            check(groups.contains("menu/" + r.category) && groups.contains("cuisine/" + r.cuisine), r.name + " 分类");
            check(r.region != null && r.region.length() <= 20 && valid(r.description, 200), r.name + " 地域或简介");
            check(r.minutes > 0 && r.minutes <= 1440 && r.servings > 0 && r.servings <= 50, r.name + " 分量或时长");
            check(lines(r.ingredients, 2000) && lines(r.steps, 4000), r.name + " 用料或做法");
            Path image = directory.resolve("images").resolve(r.key + ".jpg");
            check(Files.size(image) <= 5 * 1024 * 1024 && images.add(digest(Files.readAllBytes(image))), r.name + " 重复或超大图片");
            try (var input = ImageIO.createImageInputStream(image.toFile())) {
                var readers = ImageIO.getImageReaders(input);
                check(readers.hasNext(), r.name + " 无法识别图片");
                var reader = readers.next();
                try {
                    reader.setInput(input);
                    check("JPEG".equalsIgnoreCase(reader.getFormatName()) && reader.getWidth(0) >= 320
                            && reader.getHeight(0) >= 320 && reader.getWidth(0) <= 4096
                            && reader.getHeight(0) <= 4096 && reader.read(0) != null, r.name + " 图像格式或尺寸错误");
                } finally {
                    reader.dispose();
                }
            }
        }
        return catalog;
    }

    static String digest(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void check(boolean ok, String name) {
        if (!ok) throw new IllegalArgumentException("菜谱校验失败 " + name);
    }

    private static boolean valid(String value, int limit) {
        return value != null && !value.isBlank() && value.equals(value.strip()) && value.length() <= limit;
    }

    private static boolean lines(List<String> values, int limit) {
        return values != null && values.size() >= 3 && values.stream().allMatch(s ->
                valid(s, limit) && s.lines().count() == 1) && String.join("\n", values).length() <= limit;
    }
}
