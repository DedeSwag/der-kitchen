package com.der.kitchen.dish.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.der.kitchen.category.entity.Category;
import com.der.kitchen.category.mapper.CategoryMapper;
import com.der.kitchen.common.exception.BizException;
import com.der.kitchen.common.result.PageResult;
import com.der.kitchen.common.util.SecurityUtils;
import com.der.kitchen.dish.dto.DishCreateDTO;
import com.der.kitchen.dish.dto.DishQueryDTO;
import com.der.kitchen.dish.dto.DishUpdateDTO;
import com.der.kitchen.dish.entity.Dish;
import com.der.kitchen.dish.mapper.DishMapper;
import com.der.kitchen.dish.vo.DishVO;
import com.der.kitchen.file.service.FileService;
import com.der.kitchen.file.vo.FileAccessVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DishService {

    private final DishMapper dishMapper;
    private final CategoryMapper categoryMapper;
    private final FileService fileService;

    // 列表、详情、收藏、购物车和下单共享可见性约束。未指定菜系的旧菜品仍可点。
    private LambdaQueryWrapper<Dish> visible() {
        return new LambdaQueryWrapper<Dish>()
                .eq(Dish::getIsListed, true)
                .inSql(Dish::getCategoryId,
                        "SELECT id FROM dish_category WHERE NOT deleted AND status='active' AND kind='menu'")
                .and(w -> w.isNull(Dish::getCuisineId).or().inSql(Dish::getCuisineId,
                        "SELECT id FROM dish_category WHERE NOT deleted AND status='active' AND kind='cuisine'"));
    }

    private LambdaQueryWrapper<Dish> summary(LambdaQueryWrapper<Dish> query) {
        // 长配方仅通过详情返回，搜索仍可匹配用料。
        return query.select(Dish.class, field ->
                !"ingredients".equals(field.getColumn()) && !"steps".equals(field.getColumn()));
    }

    public List<DishVO> listForUser(Long categoryId) {
        return toViews(dishMapper.selectList(summary(visible())
                .eq(categoryId != null, Dish::getCategoryId, categoryId)
                .orderByDesc(Dish::getCreateTime, Dish::getId)));
    }

    public DishVO getById(Long id) {
        return toVO(requireVisibleDish(id));
    }

    public DishVO getByIdForAdmin(Long id) {
        return toVO(requireDish(id));
    }

    public PageResult<DishVO> pageForUser(DishQueryDTO query) {
        return page(query, visible());
    }

    public PageResult<DishVO> pageForAdmin(DishQueryDTO query) {
        return page(query, new LambdaQueryWrapper<Dish>()
                .eq(query.getIsListed() != null, Dish::getIsListed, query.getIsListed()));
    }

    private PageResult<DishVO> page(DishQueryDTO query, LambdaQueryWrapper<Dish> wrapper) {
        wrapper.eq(query.getCategoryId() != null, Dish::getCategoryId, query.getCategoryId())
                .eq(query.getCuisineId() != null, Dish::getCuisineId, query.getCuisineId())
                .eq(query.getStatus() != null, Dish::getStatus, query.getStatus())
                .le(query.getMaxCookingTime() != null, Dish::getCookingTime, query.getMaxCookingTime());
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            List<Category> groups = categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                    .select(Category::getId, Category::getKind, Category::getName));
            DishSearch.apply(wrapper, query.getKeyword(), groups);
        }
        Page<Dish> result = dishMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()),
                summary(wrapper).orderByDesc(Dish::getCreateTime, Dish::getId));
        return PageResult.of(toViews(result.getRecords()), result.getTotal(),
                Math.toIntExact(result.getCurrent()), Math.toIntExact(result.getSize()));
    }

    @Transactional
    public DishVO create(DishCreateDTO dto) {
        validateCategory(dto.getCategoryId(), Category.MENU);
        if (dto.getCuisineId() != null) validateCategory(dto.getCuisineId(), Category.CUISINE);
        fileService.validateOwnedImage(dto.getImageFileId(), SecurityUtils.requireUserId());
        Dish dish = new Dish();
        dish.setName(dto.getName().strip());
        dish.setDescription(clean(dto.getDescription()));
        dish.setImageFileId(dto.getImageFileId());
        dish.setCategoryId(dto.getCategoryId());
        dish.setCuisineId(dto.getCuisineId());
        dish.setRegion(clean(dto.getRegion()));
        dish.setServings(dto.getServings());
        dish.setIngredients(clean(dto.getIngredients()));
        dish.setSteps(clean(dto.getSteps()));
        dish.setCookingTime(dto.getCookingTime());
        dish.setStatus("normal");
        dish.setIsListed(true);
        dishMapper.insert(dish);
        return toVO(dish);
    }

    @Transactional
    public DishVO update(Long id, DishUpdateDTO dto) {
        Dish existing = requireDish(id);
        if (dto.getImageFileId() != null && !dto.getImageFileId().equals(existing.getImageFileId())) {
            fileService.validateOwnedImage(dto.getImageFileId(), SecurityUtils.requireUserId());
        }
        if (dto.getCategoryId() != null) validateCategory(dto.getCategoryId(), Category.MENU);
        if (dto.getCuisineId() != null) validateCategory(dto.getCuisineId(), Category.CUISINE);
        Dish patch = new Dish();
        patch.setName(clean(dto.getName()));
        patch.setDescription(clean(dto.getDescription()));
        patch.setImageFileId(dto.getImageFileId());
        patch.setCategoryId(dto.getCategoryId());
        patch.setRegion(clean(dto.getRegion()));
        patch.setIngredients(clean(dto.getIngredients()));
        patch.setSteps(clean(dto.getSteps()));
        dishMapper.update(patch, new LambdaUpdateWrapper<Dish>().eq(Dish::getId, id)
                .set(dto.isCuisineProvided(), Dish::getCuisineId, dto.getCuisineId())
                .set(dto.isServingsProvided(), Dish::getServings, dto.getServings())
                .set(dto.isCookingTimeProvided(), Dish::getCookingTime, dto.getCookingTime()));
        return getByIdForAdmin(id);
    }

    private static String clean(String text) {
        return text == null ? null : text.strip().replace("\r\n", "\n").replace('\r', '\n');
    }

    public void delete(Long id) {
        if (dishMapper.deleteById(id) == 0) throw new BizException(404, "菜品不存在");
    }

    public void updateStatus(Long id, String status) {
        Dish patch = new Dish();
        patch.setId(id);
        patch.setStatus(status);
        if (dishMapper.updateById(patch) == 0) throw new BizException(404, "菜品不存在");
    }

    public void updateListing(Long id, boolean isListed) {
        batchListing(List.of(id), isListed);
    }

    @Transactional
    public void batchListing(List<Long> ids, boolean isListed) {
        Set<Long> unique = Set.copyOf(ids);
        if (unique.isEmpty()) throw new BizException("菜品ID列表不能为空");
        Dish patch = new Dish();
        patch.setIsListed(isListed);
        if (dishMapper.update(patch, new LambdaUpdateWrapper<Dish>().in(Dish::getId, unique)) != unique.size()) {
            throw new BizException(404, "菜品不存在");
        }
    }

    private Dish requireDish(Long id) {
        Dish dish = dishMapper.selectById(id);
        if (dish == null) throw new BizException(404, "菜品不存在");
        return dish;
    }

    public Dish requireVisibleDish(Long id) {
        Dish dish = dishMapper.selectOne(visible().eq(Dish::getId, id));
        if (dish == null) throw new BizException(404, "菜品不存在或未上架");
        return dish;
    }

    public Dish requireOrderableDish(Long id) {
        Dish dish = requireVisibleDish(id);
        if (!"normal".equals(dish.getStatus())) {
            throw new BizException("菜品当前不可点: " + dish.getName());
        }
        return dish;
    }

    public List<DishVO> listVisibleByIds(List<Long> orderedIds) {
        if (orderedIds.isEmpty()) return List.of();
        Map<Long, Dish> dishes = dishMapper.selectList(summary(visible()).in(Dish::getId, orderedIds))
                .stream().collect(Collectors.toMap(Dish::getId, Function.identity()));
        return toViews(orderedIds.stream().distinct().map(dishes::get).filter(Objects::nonNull).toList());
    }

    private void validateCategory(Long categoryId, String kind) {
        // 与分类删除互斥，避免检查完分类后被并发删除而留下悬空引用。
        Category category = categoryMapper.selectOne(new LambdaQueryWrapper<Category>()
                .eq(Category::getId, categoryId).last("FOR SHARE"));
        if (category == null || !kind.equals(category.getKind())) {
            throw new BizException(404, Category.MENU.equals(kind) ? "分类不存在" : "菜系不存在");
        }
    }

    private DishVO toVO(Dish dish) {
        return toViews(List.of(dish)).get(0);
    }

    private List<DishVO> toViews(List<Dish> dishes) {
        if (dishes.isEmpty()) return List.of();
        Set<Long> groupIds = new HashSet<>();
        for (Dish dish : dishes) {
            groupIds.add(dish.getCategoryId());
            if (dish.getCuisineId() != null) groupIds.add(dish.getCuisineId());
        }
        Map<Long, String> groups = categoryMapper.selectBatchIds(groupIds).stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));
        Map<Long, FileAccessVO> images = fileService.getAccessUrls(dishes.stream()
                .map(Dish::getImageFileId).filter(Objects::nonNull).distinct().toList());
        return dishes.stream().map(dish -> {
            DishVO vo = DishVO.from(dish);
            vo.setCategoryName(groups.get(dish.getCategoryId()));
            vo.setCuisineName(groups.get(dish.getCuisineId()));
            FileAccessVO image = images.get(dish.getImageFileId());
            if (image != null) {
                vo.setImageUrl(image.getUrl());
                vo.setThumbnailUrl(image.getThumbnailUrl());
                vo.setImageGenerated(image.isGenerated());
            }
            return vo;
        }).toList();
    }
}
