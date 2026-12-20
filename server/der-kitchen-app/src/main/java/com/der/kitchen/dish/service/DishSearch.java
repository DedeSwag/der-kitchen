package com.der.kitchen.dish.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.der.kitchen.category.entity.Category;
import com.der.kitchen.dish.entity.Dish;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static java.util.Map.entry;

/** 同一关键词的别称取并集，不同关键词取交集。仍然以可见性和显式筛选条件为准。 */
final class DishSearch {
    private DishSearch() {}

    private static final Map<String, String> CUISINES = Map.ofEntries(
            entry("福建", "闽菜"), entry("广东", "粤菜"), entry("江西", "赣菜"), entry("四川", "川菜"),
            entry("山东", "鲁菜"), entry("湖南", "湘菜"), entry("江苏", "苏菜"), entry("浙江", "浙菜"),
            entry("安徽", "徽菜"), entry("北京", "京菜"));

    // 这些词只匹配地域字段。例如搜「三明」也能找到标有「闽西·宁化」的菜。
    private static final Map<String, List<String>> REGIONS = Map.of(
            "福建", List.of("闽西", "闽东", "闽北", "闽南", "闽中", "福州", "莆田"),
            "龙岩", List.of("长汀", "连城", "武平", "上杭", "永定", "新罗", "漳平"),
            "三明", List.of("宁化", "明溪", "清流", "沙县", "建宁", "三元", "永安", "将乐", "尤溪", "泰宁", "大田"),
            "广东", List.of("粤东", "广府", "潮汕", "珠三角", "顺德"),
            "江西", List.of("赣南"));

    private static final List<List<String>> ALIASES = List.of(
            List.of("长汀", "汀州"), List.of("芋包", "芋子包"), List.of("菜脯", "萝卜干"),
            List.of("菜脯蛋", "萝卜干炒蛋"), List.of("芋子", "芋头"),
            List.of("西红柿", "番茄"), List.of("西红柿炒鸡蛋", "西红柿炒蛋", "番茄炒鸡蛋", "番茄炒蛋"),
            List.of("土豆", "马铃薯"), List.of("番薯", "红薯", "地瓜"), List.of("包菜", "卷心菜", "圆白菜"),
            List.of("花菜", "菜花"), List.of("玉米", "玉蜀黍"), List.of("空心菜", "通菜", "蕹菜"));

    static void apply(LambdaQueryWrapper<Dish> query, String keyword, List<Category> groups) {
        for (String term : terms(keyword)) {
            List<Long> matchingGroups = groups.stream()
                    .filter(group -> group.getName().contains(term) || (Category.CUISINE.equals(group.getKind())
                            && group.getName().equals(CUISINES.get(term))))
                    .map(Category::getId).toList();
            query.and(w -> {
                String text = escape(term);
                w.like(Dish::getName, text).or().like(Dish::getRegion, text)
                        .or().like(Dish::getDescription, text).or().like(Dish::getIngredients, text);
                if (!matchingGroups.isEmpty()) {
                    w.or().in(Dish::getCategoryId, matchingGroups).or().in(Dish::getCuisineId, matchingGroups);
                }
                for (String area : REGIONS.getOrDefault(term, List.of())) {
                    w.or().like(Dish::getRegion, area);
                }
                for (String alias : alternatives(term)) {
                    w.or().like(Dish::getName, alias).or().like(Dish::getIngredients, alias)
                            .or().like(Dish::getDescription, alias).or().like(Dish::getRegion, alias);
                }
            });
        }
    }

    private static List<String> terms(String keyword) {
        String expanded = keyword.strip()
                .replace("福建客家", "福建 客家")
                .replace("闽西客家", "闽西 客家");
        return Arrays.stream(expanded.split("[\\s\\p{Z}]+")).filter(s -> !s.isEmpty()).distinct().toList();
    }

    private static List<String> alternatives(String term) {
        return ALIASES.stream().filter(group -> group.contains(term)).flatMap(List::stream)
                .filter(alias -> !alias.equals(term)).toList();
    }

    private static String escape(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
