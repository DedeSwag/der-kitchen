package com.der.kitchen.category.vo;

import com.der.kitchen.category.entity.Category;

public record CategoryVO(
        Long id,
        String name,
        String kind,
        String description,
        Integer sortOrder,
        String status,
        Long dishCount
) {
    public static CategoryVO from(Category category) {
        return new CategoryVO(
                category.getId(), category.getName(), category.getKind(), category.getDescription(),
                category.getSortOrder(), category.getStatus(), null);
    }
}
