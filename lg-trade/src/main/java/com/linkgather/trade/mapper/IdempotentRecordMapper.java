package com.linkgather.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.trade.entity.IdempotentRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IdempotentRecordMapper extends BaseMapper<IdempotentRecord> {
}
