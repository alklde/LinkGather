package com.linkgather.common.mq;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "linkgather.event")
public class EventBusProperties {

    private boolean enabled = true;

    private long pollIntervalMs = 200;

    private int batchSize = 16;

    /** 失败重试上限，超过进死信流 */
    private int maxAttempts = 3;

    private String consumerName = "lg-consumer-1";
}
