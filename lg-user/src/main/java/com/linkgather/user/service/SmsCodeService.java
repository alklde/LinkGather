package com.linkgather.user.service;

import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.ratelimit.RateLimiterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;

/**
 * 短信验证码。演示环境把验证码直接返回给调用方（echo-code=true），生产环境应关闭并接入短信服务商。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsCodeService {

    private static final String CODE_KEY = "lg:sms:code:";
    private static final String LIMIT_KEY = "lg:sms:limit:";
    private static final Duration CODE_TTL = Duration.ofMinutes(5);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;
    private final RateLimiterService rateLimiterService;

    @Value("${linkgather.sms.echo-code:true}")
    private boolean echoCode;

    public String send(String phone) {
        // 同一手机号 1 分钟内只能发一次，防止短信轰炸（真实项目按天再叠加配额）
        if (!rateLimiterService.tryAcquire(LIMIT_KEY + phone, 1, 60_000)) {
            throw new BizException(ResultCode.RATE_LIMITED);
        }
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        redisTemplate.opsForValue().set(CODE_KEY + phone, code, CODE_TTL);
        log.info("发送验证码 phone={}, code={}", phone, code);
        return echoCode ? code : null;
    }

    public void verify(String phone, String code) {
        String key = CODE_KEY + phone;
        String expected = redisTemplate.opsForValue().get(key);
        if (expected == null || !expected.equals(code)) {
            throw new BizException(ResultCode.SMS_CODE_INVALID);
        }
        redisTemplate.delete(key);
    }
}
