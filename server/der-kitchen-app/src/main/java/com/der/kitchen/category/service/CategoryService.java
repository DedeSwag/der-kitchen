package com.der.kitchen.category.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.der.kitchen.category.entity.Category;
import com.der.kitchen.category.dto.CategoryCreateRequest;
import com.der.kitchen.category.dto.CategorySortRequest;
import com.der.kitchen.category.dto.CategoryUpdateRequest;
import com.der.kitchen.category.mapper.CategoryMapper;
import com.der.kitchen.category.vo.CategoryVO;
import com.der.kitchen.common.exception.BizException;
import com.der.kitchen.dish.entity.Dish;
import com.der.kitchen.dish.mapper.DishMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryMapper categoryMapper;
    private final DishMapper dishMapper;

    private static void validateKind(String kind) {
        if (!Category.MENU.equals(kind) && !Category.CUISINE.equals(kind)) {
            throw new BizException("分类类型不合法");
        }
    }

    public List<CategoryVO> listForAdmin(String kind) {
        validateKind(kind);
        return categoryMapper.listWithCounts(kind);
    }

    public List<Category> listActive(String kind) {
        validateKind(kind);
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getKind, kind)
                .eq(Category::getStatus, "active")
                .orderByAsc(Category::getSortOrder, Category::getId));
    }

    public Category create(CategoryCreateRequest req) {
        Category c = new Category();
        c.setName(req.getName().trim());
        c.setKind(req.getKind() == null ? Category.MENU : req.getKind());
        if (req.getDescription() != null) c.setDescription(req.getDescription().trim());
        c.setSortOrder(req.getSortOrder() != null ? req.getSortOrder() : 0);
        c.setStatus("active");
        categoryMapper.insert(c);
        return c;
    }

    public Category update(Long id, CategoryUpdateRequest req) {
        Category patch = new Category();
        patch.setId(id);
        if (req.getName() != null) patch.setName(req.getName().trim());
        if (req.getDescription() != null) patch.setDescription(req.getDescription().trim());
        patch.setSortOrder(req.getSortOrder());
        patch.setStatus(req.getStatus());
        if (categoryMapper.updateById(patch) == 0) throw new BizException(404, "分类不存在");
        return categoryMapper.selectById(id);
    }

    @Transactional
    public void delete(Long id) {
        Category current = categoryMapper.selectOne(new LambdaQueryWrapper<Category>()
                .eq(Category::getId, id).last("FOR UPDATE"));
        if (current == null) {
            throw new BizException(404, "分类不存在");
        }
        Long count = dishMapper.selectCount(
                new LambdaQueryWrapper<Dish>().eq(Dish::getCategoryId, id).or().eq(Dish::getCuisineId, id));
        if (count > 0) {
            String title = Category.CUISINE.equals(current.getKind()) ? "菜系" : "分类";
            throw new BizException(409, "该" + title + "下仍有" + count + "道菜，无法删除");
        }
        categoryMapper.deleteById(id);
    }

    @Transactional
    public void batchSort(List<CategorySortRequest> sortList) {
        Set<Long> ids = new HashSet<>();
        for (CategorySortRequest item : sortList) {
            if (!ids.add(item.getId())) {
                throw new BizException("分类排序列表包含重复ID");
            }
            Category c = new Category();
            c.setId(item.getId());
            c.setSortOrder(item.getSortOrder());
            if (categoryMapper.updateById(c) == 0) {
                throw new BizException(404, "分类不存在: " + item.getId());
            }
        }
    }
}
