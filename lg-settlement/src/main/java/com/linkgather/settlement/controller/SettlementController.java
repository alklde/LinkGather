package com.linkgather.settlement.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.settlement.dto.SettlementBillVO;
import com.linkgather.settlement.dto.SettlementDetailVO;
import com.linkgather.settlement.service.SettlementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/settlement/bills")
@RequiredArgsConstructor
public class SettlementController {

    private final SettlementService settlementService;

    /** 生成某月账单（幂等：已生成则直接返回）。period 格式 2026-12。 */
    @PostMapping
    public Result<SettlementDetailVO> generate(@RequestParam String period) {
        return Result.ok(settlementService.generate(UserContext.require(), YearMonth.parse(period)));
    }

    @GetMapping
    public Result<List<SettlementBillVO>> list() {
        return Result.ok(settlementService.list(UserContext.require()));
    }

    @GetMapping("/{billNo}")
    public Result<SettlementDetailVO> detail(@PathVariable String billNo) {
        return Result.ok(settlementService.detail(UserContext.require(), billNo));
    }

    @PostMapping("/{billNo}/settle")
    public Result<SettlementBillVO> settle(@PathVariable String billNo) {
        return Result.ok(settlementService.settle(UserContext.require(), billNo));
    }
}
