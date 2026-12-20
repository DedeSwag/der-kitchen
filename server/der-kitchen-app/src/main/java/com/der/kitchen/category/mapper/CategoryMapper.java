package com.der.kitchen.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.der.kitchen.category.entity.Category;
import com.der.kitchen.category.vo.CategoryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

    // 管理端统计包括下架、缺货和隐藏的菜品，便于查找分类的所有引用。
    @Select("""
            SELECT c.id, c.name, c.kind, c.description, c.sort_order, c.status, count(d.id) AS dish_count
            FROM dish_category c
            LEFT JOIN dish_info d ON NOT d.deleted AND c.id =
                CASE WHEN c.kind = 'menu' THEN d.category_id ELSE d.cuisine_id END
            WHERE NOT c.deleted AND c.kind = #{kind}
            GROUP BY c.id
            ORDER BY c.sort_order, c.id
            """)
    List<CategoryVO> listWithCounts(@Param("kind") String kind);
}
