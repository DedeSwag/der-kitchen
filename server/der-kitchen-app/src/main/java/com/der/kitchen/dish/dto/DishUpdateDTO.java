package com.der.kitchen.dish.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DishUpdateDTO {
    @Size(min = 1, max = 20, message = "菜品名称长度应为1到20个字符")
    @Pattern(regexp = ".*\\S.*", message = "菜品名称不能为空")
    private String name;
    @Size(max = 200, message = "菜品描述不能超过200个字符")
    private String description;
    /** 通过文件接口上传后返回的 fileId，优先使用此字段 */
    @Positive(message = "文件ID必须为正数")
    private Long imageFileId;
    @Positive(message = "分类ID必须为正数")
    private Long categoryId;
    @Positive(message = "菜系ID必须为正数")
    private Long cuisineId;
    @Size(max = 20, message = "地方风味不能超过20个字符")
    private String region;
    @Min(value = 1, message = "份量不能小于1人")
    @Max(value = 50, message = "份量不能超过50人")
    private Integer servings;
    @Size(max = 2000, message = "用料不能超过2000个字符")
    private String ingredients;
    @Size(max = 4000, message = "做法不能超过4000个字符")
    private String steps;
    @Min(value = 1, message = "制作时长不能小于1分钟")
    @Max(value = 1440, message = "制作时长不能超过1440分钟")
    private Integer cookingTime;

    // 区分部分更新中未提供的字段和明确传 null 清空的字段。
    @JsonIgnore
    private boolean cuisineProvided;
    @JsonIgnore
    private boolean servingsProvided;
    @JsonIgnore
    private boolean cookingTimeProvided;

    public void setCuisineId(Long cuisineId) {
        this.cuisineProvided = true;
        this.cuisineId = cuisineId;
    }

    public void setServings(Integer servings) {
        this.servingsProvided = true;
        this.servings = servings;
    }

    public void setCookingTime(Integer cookingTime) {
        this.cookingTimeProvided = true;
        this.cookingTime = cookingTime;
    }
}
