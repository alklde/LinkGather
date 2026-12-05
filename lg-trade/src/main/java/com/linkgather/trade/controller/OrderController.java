package com.linkgather.trade.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.CreateOrderRequest;
import com.linkgather.trade.dto.OrderCreatedVO;
import com.linkgather.trade.dto.OrderVO;
import com.linkgather.trade.dto.PayResultVO;
import com.linkgather.trade.service.OrderService;
import com.linkgather.trade.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    /** 提交订单：返回订单号，随后调用 /pay 完成支付（demo 用模拟支付）。 */
    @PostMapping
    public Result<OrderCreatedVO> submit(@RequestBody @Valid CreateOrderRequest request) {
        return Result.ok(orderService.submit(UserContext.require(), request));
    }

    @GetMapping("/{orderNo}")
    public Result<OrderVO> detail(@PathVariable String orderNo) {
        return Result.ok(orderService.detail(UserContext.require(), orderNo));
    }

    @GetMapping
    public Result<PageResult<OrderVO>> page(@RequestParam(required = false) Integer status,
                                            @RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(orderService.page(UserContext.require(), status, page, size));
    }

    /** 用户取消未支付订单。 */
    @PostMapping("/{orderNo}/cancel")
    public Result<OrderVO> cancel(@PathVariable String orderNo) {
        return Result.ok(orderService.cancel(UserContext.require(), orderNo));
    }

    /** 模拟支付：内部生成支付单并签名回调，走的是和真实网关一致的验签/幂等逻辑。 */
    @PostMapping("/{orderNo}/pay")
    public Result<PayResultVO> pay(@PathVariable String orderNo) {
        return Result.ok(paymentService.pay(UserContext.require(), orderNo));
    }

    /** 批次支付：购物车结算出的多笔订单一次付完。 */
    @PostMapping("/batch/{batchNo}/pay")
    public Result<java.util.List<PayResultVO>> payBatch(@PathVariable String batchNo) {
        return Result.ok(paymentService.payBatch(UserContext.require(), batchNo));
    }
}
