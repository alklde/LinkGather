package com.linkgather.trade.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.trade.review.entity.Review;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    @Select("SELECT * FROM t_review WHERE shop_id = #{shopId} AND status = 1 ORDER BY create_time DESC")
    IPage<Review> pageByShop(Page<Review> page, @Param("shopId") Long shopId);

    @Select("SELECT * FROM t_review WHERE product_id = #{productId} AND status = 1 ORDER BY create_time DESC")
    IPage<Review> pageByProduct(Page<Review> page, @Param("productId") Long productId);

    @Select("SELECT COUNT(*) FROM t_review WHERE shop_id = #{shopId} AND status = 1")
    long countVisibleByShop(@Param("shopId") Long shopId);

    @Select("SELECT COALESCE(AVG(rating), 0) FROM t_review WHERE shop_id = #{shopId} AND status = 1")
    BigDecimal avgByShop(@Param("shopId") Long shopId);

    @Select("SELECT COUNT(*) FROM t_review WHERE product_id = #{productId} AND status = 1")
    long countVisibleByProduct(@Param("productId") Long productId);

    @Select("SELECT COALESCE(AVG(rating), 0) FROM t_review WHERE product_id = #{productId} AND status = 1")
    BigDecimal avgByProduct(@Param("productId") Long productId);
}
