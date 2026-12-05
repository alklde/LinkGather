package com.linkgather.common.mq;

/**
 * 事件处理器。每个 topic 一个消费组，组内多实例竞争消费。
 */
public interface EventHandler {

    String topic();

    String group();

    void handle(String payload) throws Exception;
}
