package com.linkgather.fulfillment.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.fulfillment.dto.VerifyOrderVO;
import com.linkgather.fulfillment.dto.VerifyRequest;
import com.linkgather.fulfillment.service.VerifyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 团长/核销员/平台管理员扫码核销，权限在 Service 内按店铺校验。
 */
@RestController
@RequestMapping("/api/verify")
@RequiredArgsConstructor
public class VerifyController {

    private final VerifyService verifyService;

    @PostMapping
    public Result<VerifyOrderVO> verify(@RequestBody @Valid VerifyRequest request) {
        Long operatorId = UserContext.require();
        return Result.ok(verifyService.verify(operatorId, request.code()));
    }
}
