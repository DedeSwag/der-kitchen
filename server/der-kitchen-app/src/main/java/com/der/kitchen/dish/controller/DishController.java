package com.der.kitchen.dish.controller;

import com.der.kitchen.common.result.R;
import com.der.kitchen.common.result.PageResult;
import com.der.kitchen.dish.dto.DishQueryDTO;
import com.der.kitchen.dish.service.DishService;
import com.der.kitchen.dish.vo.DishVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "菜品-用户端")
@RestController
@RequestMapping("/api/v1/dishes")
@RequiredArgsConstructor
@Validated
public class DishController {

    private final DishService dishService;

    @Operation(summary = "菜品列表（已上架）")
    @GetMapping
    public R<List<DishVO>> list(@RequestParam(required = false) @Positive Long categoryId) {
        return R.ok(dishService.listForUser(categoryId));
    }

    @Operation(summary = "按分类、菜系、时长和食材分页查找上架菜品")
    @GetMapping("/page")
    public R<PageResult<DishVO>> page(@Valid DishQueryDTO query) {
        return R.ok(dishService.pageForUser(query));
    }

    @Operation(summary = "按购物车中的 ID 批量刷新可见菜品")
    @GetMapping("/by-ids")
    public R<List<DishVO>> byIds(@RequestParam @Size(min = 1, max = 100) List<@NotNull @Positive Long> ids) {
        return R.ok(dishService.listVisibleByIds(ids));
    }

    @Operation(summary = "菜品详情")
    @GetMapping("/{id}")
    public R<DishVO> detail(@PathVariable @Positive Long id) {
        return R.ok(dishService.getById(id));
    }
}
