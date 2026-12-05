package com.linkgather.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.shop.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    @Select("SELECT id FROM t_product")
    List<Long> selectAllIds();
}
