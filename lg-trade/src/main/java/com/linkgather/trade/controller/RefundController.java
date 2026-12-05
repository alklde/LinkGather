package com.linkgather.trade.controller;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.trade.dto.RefundApplyRequest;
import com.linkgather.trade.dto.RefundVO;
import com.linkgather.trade.service.RefundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 用户侧退款：申请 + 查看自己的退款单。 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RefundController {

    private final RefundService refundService;

    @PostMapping("/orders/{orderNo}/refund")
    public Result<RefundVO> apply(@PathVariable String orderNo,
                                  @RequestBody(required = false) @Valid RefundApplyRequest request) {
        String reason = request == null ? null : request.reason();
        return Result.ok(refundService.apply(UserContext.require(), orderNo, reason));
    }

    @GetMapping("/refunds")
    public Result<PageResult<RefundVO>> mine(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        return Result.ok(refundService.pageMine(UserContext.require(), status, page, size));
    }

    @GetMapping("/refunds/{refundNo}")
    public Result<RefundVO> detail(@PathVariable String refundNo) {
        return Result.ok(refundService.detail(UserContext.require(), refundNo));
    }
}
