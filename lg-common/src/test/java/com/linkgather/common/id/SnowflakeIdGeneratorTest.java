package com.linkgather.common.id;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SnowflakeIdGeneratorTest {

    @Test
    void 单线程生成的id单调递增且不重复() {
        SnowflakeIdGenerator generator = new SnowflakeIdGenerator(1, 1);
        Set<Long> ids = new HashSet<>();
        long previous = 0;
        for (int i = 0; i < 10_000; i++) {
            long id = generator.nextId();
            assertTrue(id > previous, "id 应单调递增");
            previous = id;
            ids.add(id);
        }
        assertEquals(10_000, ids.size());
    }

    @Test
    void 不同机器生成的id不会冲突() {
        SnowflakeIdGenerator a = new SnowflakeIdGenerator(1, 1);
        SnowflakeIdGenerator b = new SnowflakeIdGenerator(2, 1);
        Set<Long> ids = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            ids.add(a.nextId());
            ids.add(b.nextId());
        }
        assertEquals(2_000, ids.size());
    }
}
