package com.linkgather.app.ws;

import com.linkgather.common.util.JsonUtils;
import com.linkgather.trade.event.OrderPaidEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/** 支付成功后广播来单提醒；失败只记日志，不影响主链路。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPaidListener {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final OrderNotifyHandler handler;

    @EventListener
    public void onOrderPaid(OrderPaidEvent event) {
        try {
            handler.broadcast(JsonUtils.toJson(Map.of(
                    "type", "order.paid",
                    "orderNo", event.orderNo(),
                    "amount", event.amount(),
                    "activityId", event.activityId(),
                    "time", LocalDateTime.now().format(TIME))));
        } catch (Exception e) {
            log.warn("来单提醒广播失败 orderNo={}", event.orderNo(), e);
        }
    }
}
