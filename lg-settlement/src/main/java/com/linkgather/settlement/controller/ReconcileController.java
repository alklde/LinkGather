package com.linkgather.settlement.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.settlement.dto.ReconcileResultVO;
import com.linkgather.settlement.entity.ReconcileRecord;
import com.linkgather.settlement.service.ReconcileService;
import com.linkgather.user.service.LeaderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reconcile")
@RequiredArgsConstructor
public class ReconcileController {

    private final ReconcileService reconcileService;
    private final LeaderService leaderService;

    /** 手动触发某个活动的库存对账（团长）。 */
    @PostMapping("/activities/{activityId}")
    public Result<ReconcileResultVO> reconcile(@PathVariable Long activityId) {
        leaderService.requireApproved(UserContext.require());
        return Result.ok(reconcileService.reconcileActivity(activityId));
    }

    @GetMapping("/activities/{activityId}")
    public Result<List<ReconcileRecord>> history(@PathVariable Long activityId,
                                                 @RequestParam(defaultValue = "20") int limit) {
        leaderService.requireApproved(UserContext.require());
        return Result.ok(reconcileService.history(activityId, limit));
    }
}
