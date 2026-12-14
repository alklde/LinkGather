package com.linkgather.shop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.shop.entity.Shop;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ShopMapper extends BaseMapper<Shop> {

    @Select("SELECT id FROM t_shop")
    List<Long> selectAllIds();

    @Select("SELECT * FROM t_shop WHERE leader_id = #{leaderId} ORDER BY id DESC")
    List<Shop> selectByLeaderId(@org.apache.ibatis.annotations.Param("leaderId") Long leaderId);
}
