package com.linkgather.trade.controller;

import com.linkgather.common.api.Result;
import com.linkgather.trade.dto.PayResultVO;
import com.linkgather.trade.dto.PaymentCallbackRequest;
import com.linkgather.trade.service.PaymentCallbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 支付网关回调入口（白名单，不走登录鉴权，靠签名保证身份）。
 */
@RestController
@RequestMapping("/api/pay")
@RequiredArgsConstructor
public class PayController {

    private final PaymentCallbackService paymentCallbackService;

    @PostMapping("/callback")
    public Result<PayResultVO> callback(@RequestBody @Valid PaymentCallbackRequest request) {
        return Result.ok(paymentCallbackService.handle(request));
    }
}
