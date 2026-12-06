package com.linkgather.marketing.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.marketing.dto.CouponRequest;
import com.linkgather.marketing.dto.CouponVO;
import com.linkgather.marketing.dto.UserCouponVO;
import com.linkgather.marketing.entity.Coupon;
import com.linkgather.marketing.entity.UserCoupon;
import com.linkgather.marketing.mapper.CouponMapper;
import com.linkgather.marketing.mapper.UserCouponMapper;
import com.linkgather.shop.service.ShopAccessService;
import com.linkgather.user.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouponService {

    private static final String STOCK_KEY = "lg:coupon:stock:";
    private static final DefaultRedisScript<Long> CLAIM_SCRIPT;

    static {
        CLAIM_SCRIPT = new DefaultRedisScript<>();
        CLAIM_SCRIPT.setLocation(new ClassPathResource("scripts/coupon_claim.lua"));
        CLAIM_SCRIPT.setResultType(Long.class);
    }

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final SnowflakeIdGenerator idGenerator;
    private final StringRedisTemplate redisTemplate;
    private final ShopAccessService shopAccess;
    private final AdminService adminService;

    public Coupon create(Long operatorId, CouponRequest request) {
        if (request.shopId() == null) {
            adminService.requireAdmin(operatorId);
        } else {
            shopAccess.requireManager(operatorId, request.shopId());
        }
        if (request.type() != Coupon.TYPE_CASH && request.type() != Coupon.TYPE_DISCOUNT) {
            throw new BizException(ResultCode.PARAM_INVALID, "优惠券类型不合法");
        }
        if (!request.endTime().isAfter(request.beginTime())) {
            throw new BizException(ResultCode.PARAM_INVALID, "结束时间必须晚于开始时间");
        }
        Coupon coupon = new Coupon();
        coupon.setId(idGenerator.nextId());
        coupon.setShopId(request.shopId());
        coupon.setTitle(request.title());
        coupon.setType(request.type());
        coupon.setThreshold(request.threshold());
        coupon.setAmount(request.amount() == null ? BigDecimal.ZERO : request.amount());
        coupon.setDiscount(request.discount());
        coupon.setStock(request.total());
        coupon.setTotal(request.total());
        coupon.setBeginTime(request.beginTime());
        coupon.setEndTime(request.endTime());
        coupon.setStatus(1);
        couponMapper.insert(coupon);
        redisTemplate.opsForValue().setIfAbsent(STOCK_KEY + coupon.getId(), String.valueOf(coupon.getStock()));
        return coupon;
    }

    public List<CouponVO> listByShop(Long userId, Long shopId) {
        List<Coupon> coupons = couponMapper.selectList(Wrappers.<Coupon>lambdaQuery()
                .eq(shopId != null, Coupon::getShopId, shopId)
                .eq(Coupon::getStatus, 1)
                .gt(Coupon::getEndTime, LocalDateTime.now())
                .orderByAsc(Coupon::getThreshold));
        return coupons.stream().map(c -> CouponVO.of(c, claimed(userId, c.getId()))).toList();
    }

    @Transactional
    public UserCoupon claim(Long userId, Long couponId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() == null || coupon.getStatus() != 1) {
            throw new BizException(ResultCode.COUPON_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(coupon.getBeginTime()) || !now.isBefore(coupon.getEndTime())) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE);
        }
        String key = STOCK_KEY + couponId;
        redisTemplate.opsForValue().setIfAbsent(key, String.valueOf(coupon.getStock()));
        Long remain = redisTemplate.execute(CLAIM_SCRIPT, List.of(key));
        if (remain == null || remain == -1) {
            redisTemplate.opsForValue().set(key, String.valueOf(coupon.getStock()));
            remain = redisTemplate.execute(CLAIM_SCRIPT, List.of(key));
        }
        if (remain == null || remain == -2) {
            throw new BizException(ResultCode.COUPON_SOLD_OUT);
        }
        if (couponMapper.decrementStock(couponId) == 0) {
            redisTemplate.opsForValue().increment(key);
            throw new BizException(ResultCode.COUPON_SOLD_OUT);
        }
        UserCoupon uc = new UserCoupon();
        uc.setId(idGenerator.nextId());
        uc.setUserId(userId);
        uc.setCouponId(couponId);
        uc.setStatus(UserCoupon.STATUS_UNUSED);
        uc.setExpireTime(coupon.getEndTime());
        try {
            userCouponMapper.insert(uc);
        } catch (DuplicateKeyException e) {
            // 同一用户只能领一张：把刚才扣的库存还回去
            redisTemplate.opsForValue().increment(key);
            couponMapper.incrementStock(couponId);
            throw new BizException(ResultCode.COUPON_ALREADY_CLAIMED);
        }
        return uc;
    }

    public List<UserCouponVO> mine(Long userId, Integer status) {
        return userCouponMapper.selectList(Wrappers.<UserCoupon>lambdaQuery()
                        .eq(UserCoupon::getUserId, userId)
                        .eq(status != null, UserCoupon::getStatus, status)
                        .orderByDesc(UserCoupon::getId))
                .stream().map(uc -> {
                    Coupon c = couponMapper.selectById(uc.getCouponId());
                    return c == null ? null : UserCouponVO.of(uc, c);
                }).filter(java.util.Objects::nonNull).toList();
    }

    public List<UserCouponVO> available(Long userId, Long shopId, BigDecimal amount) {
        BigDecimal gross = amount == null ? BigDecimal.ZERO : amount;
        return userCouponMapper.selectAvailable(userId, shopId, gross).stream()
                .map(uc -> {
                    Coupon c = couponMapper.selectById(uc.getCouponId());
                    return c == null ? null : UserCouponVO.of(uc, c);
                }).filter(java.util.Objects::nonNull).toList();
    }

    /** 下单时占用券，返回优惠金额；CAS 保证同一张券不会被两个订单同时使用。 */
    public BigDecimal use(Long userId, Long couponId, String orderNo, BigDecimal gross) {
        UserCoupon uc = userCouponMapper.selectOne(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId));
        if (uc == null) {
            throw new BizException(ResultCode.COUPON_NOT_FOUND);
        }
        if (uc.getStatus() != UserCoupon.STATUS_UNUSED || !uc.getExpireTime().isAfter(LocalDateTime.now())) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE);
        }
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || coupon.getStatus() != 1) {
            throw new BizException(ResultCode.COUPON_NOT_FOUND);
        }
        if (gross.compareTo(coupon.getThreshold()) < 0) {
            throw new BizException(ResultCode.COUPON_THRESHOLD_NOT_REACHED);
        }
        BigDecimal discount = calculate(coupon, gross);
        int rows = userCouponMapper.update(null, Wrappers.<UserCoupon>lambdaUpdate()
                .set(UserCoupon::getStatus, UserCoupon.STATUS_USED)
                .set(UserCoupon::getOrderNo, orderNo)
                .eq(UserCoupon::getId, uc.getId())
                .eq(UserCoupon::getStatus, UserCoupon.STATUS_UNUSED));
        if (rows == 0) {
            throw new BizException(ResultCode.DUPLICATE_REQUEST, "优惠券已被使用");
        }
        return discount;
    }

    public void releaseByOrderNo(String orderNo) {
        int rows = userCouponMapper.releaseByOrderNo(orderNo);
        if (rows > 0) {
            log.info("订单关闭/退款，优惠券已退回 orderNo={}", orderNo);
        }
    }

    public BigDecimal calculate(Coupon coupon, BigDecimal gross) {
        if (!LocalDateTime.now().isBefore(coupon.getEndTime())) {
            throw new BizException(ResultCode.COUPON_NOT_AVAILABLE);
        }
        BigDecimal discount;
        if (coupon.getType() == Coupon.TYPE_CASH) {
            discount = coupon.getAmount().min(gross);
        } else {
            BigDecimal rate = coupon.getDiscount() == null ? BigDecimal.ONE : coupon.getDiscount();
            discount = gross.multiply(BigDecimal.ONE.subtract(rate));
        }
        return discount.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    public UserCouponVO vo(UserCoupon uc) {
        Coupon c = couponMapper.selectById(uc.getCouponId());
        return UserCouponVO.of(uc, c);
    }

    private boolean claimed(Long userId, Long couponId) {
        return userCouponMapper.selectCount(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId).eq(UserCoupon::getCouponId, couponId)) > 0;
    }
}
