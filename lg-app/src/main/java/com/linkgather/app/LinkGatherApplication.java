package com.linkgather.app;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 邻集 LinkGather —— 以团长为核心的社区团购后端。
 *
 * <p>模块化单体：一个进程、一套部署，但代码按领域分 Maven 模块，
 * 模块之间只允许单向依赖（common ← 各领域 ← app），
 * 后续某个域流量上来可以整体拆成独立服务而不需要先做代码搬迁。</p>
 */
@SpringBootApplication(scanBasePackages = "com.linkgather")
@MapperScan(basePackages = "com.linkgather", annotationClass = Mapper.class)
@ConfigurationPropertiesScan("com.linkgather")
@EnableScheduling
public class LinkGatherApplication {

    public static void main(String[] args) {
        SpringApplication.run(LinkGatherApplication.class, args);
    }
}
