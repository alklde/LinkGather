package com.linkgather.trade.job;

import com.linkgather.trade.entity.GroupInstance;
import com.linkgather.trade.mapper.GroupInstanceMapper;
import com.linkgather.trade.service.GroupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 拼团到期解散（多实例安全：dissolve 内部用状态机 CAS 抢占，只有一个实例能处理同一团）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GroupDissolveJob {

    private static final int BATCH_SIZE = 20;

    private final GroupInstanceMapper groupMapper;
    private final GroupService groupService;

    @Scheduled(fixedDelay = 30_000, initialDelay = 10_000)
    public void dissolveTimeoutGroups() {
        List<GroupInstance> timeout = groupMapper.selectTimeout(LocalDateTime.now(), BATCH_SIZE);
        for (GroupInstance group : timeout) {
            try {
                groupService.dissolve(group.getId());
            } catch (RuntimeException e) {
                log.error("拼团解散失败 groupInstanceId={}", group.getId(), e);
            }
        }
    }
}
