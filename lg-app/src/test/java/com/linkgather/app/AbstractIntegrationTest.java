package com.linkgather.app;

import com.linkgather.marketing.dto.ActivityDetailVO;
import com.linkgather.marketing.dto.CreateActivityRequest;
import com.linkgather.marketing.service.ActivityService;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.mapper.OrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.awaitility.Awaitility.await;

/**
 * 集成测试基类：用 Testcontainers 起一套「按需创建」的 MySQL 8 + Redis 7，
 * 建表与种子数据直接复用仓库里的 db/schema.sql、db/seed.sql，保证测试环境与线上一致。
 *
 * <p>容器是 JVM 级单例：多个测试类共享同一套容器与 Spring 上下文，只付一次启动成本。</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
public abstract class AbstractIntegrationTest {

    protected static final MySQLContainer<?> MYSQL = new MySQLContainer<>(DockerImageName.parse("mysql:8.0"))
            .withDatabaseName("linkgather")
            .withUsername("linkgather")
            .withPassword("linkgather")
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Path.of("..", "db", "schema.sql").toAbsolutePath()),
                    "/docker-entrypoint-initdb.d/01-schema.sql")
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Path.of("..", "db", "seed.sql").toAbsolutePath()),
                    "/docker-entrypoint-initdb.d/02-seed.sql");

    protected static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379)
            .withCommand("redis-server", "--appendonly", "no");

    static {
        MYSQL.start();
        REDIS.start();
    }

    @DynamicPropertySource
    static void containers(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        // 集成测试不跑真实短信，验证码走回显；支付超时保持默认
        registry.add("linkgather.sms.echo-code", () -> "true");
    }

    @Autowired
    protected ActivityService activityService;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected OrderMapper orderMapper;

    /** 下单是异步落库的：等消费组把订单写进 MySQL，再继续断言。 */
    protected Order awaitOrder(String orderNo) {
        await().atMost(Duration.ofSeconds(10))
                .pollInterval(Duration.ofMillis(100))
                .until(() -> orderMapper.selectByOrderNo(orderNo) != null);
        return orderMapper.selectByOrderNo(orderNo);
    }

    protected int count(String sql, Object... args) {
        Integer value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }

    protected long createActivity(String title, int stock, int targetMembers) {
        return createActivity(title, stock, targetMembers, new BigDecimal("9.90"));
    }

    /** 在种子店铺 3001 上开一个测试团，返回活动 id。库存由 ActivityService.create 初始化到 Redis。 */
    protected long createActivity(String title, int stock, int targetMembers, BigDecimal price) {
        ActivityDetailVO detail = activityService.create(2001L, new CreateActivityRequest(
                3001L, 4001L, 5001L, title,
                price, price.multiply(new BigDecimal("3")),
                targetMembers, stock,
                LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusDays(1)));
        return detail.activity().id();
    }
}
