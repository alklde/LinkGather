package com.linkgather.common.mq;

/**
 * 领域事件发布：默认 Redis Stream 实现，可整体替换为 RocketMQ。
 * 业务代码只依赖这个接口，换 MQ 不影响业务。
 */
public interface EventPublisher {

    void publish(String topic, Object payload);
}
