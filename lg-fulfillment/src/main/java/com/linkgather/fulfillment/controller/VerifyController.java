package com.linkgather.fulfillment.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.fulfillment.dto.VerifyOrderVO;
import com.linkgather.fulfillment.dto.VerifyRequest;
import com.linkgather.fulfillment.service.VerifyService;
import com.linkgather.user.service.LeaderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 团长/店员扫码核销。只有审核通过的团长可以操作。
 */
@RestController
@RequestMapping("/api/verify")
@RequiredArgsConstructor
public class VerifyController {

    private final VerifyService verifyService;
    private final LeaderService leaderService;

    @PostMapping
    public Result<VerifyOrderVO> verify(@RequestBody @Valid VerifyRequest request) {
        Long operatorId = UserContext.require();
        leaderService.requireApproved(operatorId);
        return Result.ok(verifyService.verify(operatorId, request.code()));
    }
}
