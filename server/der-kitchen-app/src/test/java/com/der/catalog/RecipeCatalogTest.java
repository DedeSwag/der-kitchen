package com.der.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecipeCatalogTest {

    private static final Path CATALOG = Path.of("../catalog");

    @Test
    void bundledRecipesHaveDistinctDecodablePhotosAndCompleteRecipes() throws IOException {
        var catalog = RecipeCatalog.read(CATALOG);
        assertThat(catalog.recipes()).hasSizeGreaterThan(300);
        assertThat(catalog.recipes()).filteredOn(r -> r.cuisine().equals("客家菜"))
                .hasSizeGreaterThanOrEqualTo(50);
        assertThat(catalog.recipes()).filteredOn(r -> r.cuisine().equals("闽菜"))
                .hasSizeGreaterThanOrEqualTo(50);
        assertThat(catalog.recipes()).filteredOn(r -> r.category().equals("家常菜"))
                .hasSizeGreaterThan(100);
        assertThat(catalog.recipes()).extracting(RecipeCatalog.Recipe::cuisine)
                .contains("川菜", "粤菜", "东北菜", "鲁菜", "湘菜", "苏菜", "浙菜", "徽菜");
        try (var files = Files.list(CATALOG.resolve("images"))) {
            var actual = files.filter(f -> f.toString().endsWith(".jpg")).map(f -> f.getFileName().toString()).toList();
            assertThat(actual).containsExactlyInAnyOrderElementsOf(
                    catalog.recipes().stream().map(r -> r.key() + ".jpg").toList());
        }
    }

    @Test
    void rejectsIncorrectDimensionsAndDuplicateImagesBeforeImport(@TempDir Path tmp) throws IOException {
        var mapper = new ObjectMapper();
        var catalog = mapper.readValue(CATALOG.resolve("catalog.json").toFile(), RecipeCatalog.class);
        var first = catalog.recipes().get(0);
        var second = catalog.recipes().get(1);
        var file = tmp.resolve("catalog.json").toFile();
        var onlyMenu = catalog.categories().stream().filter(g -> g.kind().equals("menu")).toList();
        mapper.writeValue(file, new RecipeCatalog(onlyMenu, List.of(first)));
        assertThatThrownBy(() -> RecipeCatalog.read(tmp)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("分类");

        var images = Files.createDirectory(tmp.resolve("images"));
        var photo = CATALOG.resolve("images").resolve(first.key() + ".jpg");
        Files.copy(photo, images.resolve(first.key() + ".jpg"));
        Files.copy(photo, images.resolve(second.key() + ".jpg"));
        mapper.writeValue(file, new RecipeCatalog(catalog.categories(), List.of(first, second)));
        assertThatThrownBy(() -> RecipeCatalog.read(tmp)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("重复或超大图片");
    }
}
