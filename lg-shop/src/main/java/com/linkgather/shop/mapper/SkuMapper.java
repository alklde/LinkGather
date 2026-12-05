package com.linkgather.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.shop.entity.Sku;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SkuMapper extends BaseMapper<Sku> {

    @Select("SELECT * FROM t_sku WHERE product_id = #{productId} AND status = 1")
    List<Sku> selectByProductId(Long productId);

    @Select("SELECT * FROM t_sku WHERE id = #{id}")
    Sku selectOneById(Long id);
}
