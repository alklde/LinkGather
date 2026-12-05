package com.linkgather.trade.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.CartAddRequest;
import com.linkgather.trade.dto.CartItemVO;
import com.linkgather.trade.dto.CartUpdateRequest;
import com.linkgather.trade.dto.CartVO;
import com.linkgather.trade.dto.CheckoutResultVO;
import com.linkgather.trade.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public Result<CartVO> list() {
        return Result.ok(cartService.list(UserContext.require()));
    }

    /** 加入购物车：同一活动重复加入会累加数量。 */
    @PostMapping
    public Result<CartItemVO> add(@RequestBody @Valid CartAddRequest request) {
        return Result.ok(cartService.add(UserContext.require(), request));
    }

    /** 修改数量或勾选状态。 */
    @PutMapping("/{id}")
    public Result<CartItemVO> update(@PathVariable Long id, @RequestBody CartUpdateRequest request) {
        return Result.ok(cartService.update(UserContext.require(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id) {
        cartService.remove(UserContext.require(), id);
        return Result.ok(null);
    }

    @DeleteMapping("/checked")
    public Result<Integer> clearChecked() {
        return Result.ok(cartService.clearChecked(UserContext.require()));
    }

    /** 结算：勾选商品按活动拆单，返回批次号与订单号列表，可调用批次支付一次付完。 */
    @PostMapping("/checkout")
    public Result<CheckoutResultVO> checkout() {
        return Result.ok(cartService.checkout(UserContext.require()));
    }
}
