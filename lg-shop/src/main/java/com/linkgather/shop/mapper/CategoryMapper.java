package com.linkgather.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.shop.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

    @Select("SELECT * FROM t_category WHERE shop_id = #{shopId} AND status = 1 ORDER BY sort ASC, id ASC")
    List<Category> selectByShop(@Param("shopId") Long shopId);
}
