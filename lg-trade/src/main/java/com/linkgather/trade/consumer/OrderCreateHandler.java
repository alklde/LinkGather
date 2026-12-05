package com.linkgather.trade.consumer;

import com.linkgather.common.mq.EventHandler;
import com.linkgather.common.util.JsonUtils;
import com.linkgather.trade.event.OrderCreateEvent;
import com.linkgather.trade.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 下单事件消费者：把 Redis 里扣过库存的订单真正写进 MySQL。
 *
 * <p>at-least-once：同一条消息可能被投递多次，靠 order_no 唯一键 + 先查后插兜底。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCreateHandler implements EventHandler {

    private final OrderService orderService;

    @Override
    public String topic() {
        return OrderService.TOPIC_ORDER_CREATE;
    }

    @Override
    public String group() {
        return "order-create";
    }

    @Override
    public void handle(String payload) {
        OrderCreateEvent event = JsonUtils.fromJson(payload, OrderCreateEvent.class);
        orderService.accept(event);
    }
}
