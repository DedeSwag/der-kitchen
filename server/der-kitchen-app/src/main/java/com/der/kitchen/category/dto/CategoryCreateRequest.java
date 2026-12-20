package com.der.kitchen.category.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryCreateRequest {

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 20, message = "分类名称不能超过20个字符")
    private String name;

    @Size(max = 200, message = "分类说明不能超过200个字符")
    private String description;

    @Pattern(regexp = "menu|cuisine", message = "分类类型不合法")
    private String kind = "menu";

    @Min(value = 0, message = "排序值不能小于0")
    private Integer sortOrder;
}
