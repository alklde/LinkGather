package com.linkgather.common.tx;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事务提交后执行。
 *
 * <p>用于"DB 事务"和"外部副作用"（Redis 库存回滚、发 MQ 事件）之间的衔接：
 * 若在事务内直接回滚库存，事务一旦回滚，库存就白涨了；
 * 放到 afterCommit 里，只有数据真正落库才产生副作用。</p>
 *
 * <p>注意：afterCommit 内异常不会回滚事务，需要自己保证幂等/可重试（库存回滚有唯一流水兜底）。</p>
 */
@Slf4j
public final class AfterCommit {

    private AfterCommit() {
    }

    public static void run(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        action.run();
                    } catch (RuntimeException e) {
                        log.error("事务提交后的副作用执行失败", e);
                    }
                }
            });
        } else {
            action.run();
        }
    }
}
