package com.linkgather.common.cache;

import java.util.List;

/**
 * 布隆过滤器数据源：各业务模块实现后在启动时自动预热。
 */
public interface BloomSource {

    String name();

    List<String> keys();
}
