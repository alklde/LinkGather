package com.linkgather.trade.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.trade.dto.GroupVO;
import com.linkgather.trade.service.GroupService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupController {

    private final GroupService groupService;

    /** 活动当前的拼团进度（成团/解散状态对所有人可见，放开白名单）。 */
    @GetMapping("/activities/{activityId}")
    public Result<GroupVO> byActivity(@PathVariable Long activityId) {
        GroupVO group = groupService.byActivity(activityId);
        if (group == null) {
            throw new BizException(ResultCode.GROUP_NOT_FOUND);
        }
        return Result.ok(group);
    }
}
