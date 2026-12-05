package com.linkgather.fulfillment.service;

import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.fulfillment.dto.VerifyOrderVO;
import com.linkgather.fulfillment.dto.VerifyRecordVO;
import com.linkgather.fulfillment.entity.VerifyRecord;
import com.linkgather.fulfillment.mapper.VerifyRecordMapper;
import com.linkgather.trade.entity.Order;
import com.linkgather.trade.mapper.OrderMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 到店核销。
 *
 * <p>并发安全靠两层：</p>
 * <ol>
 *   <li>t_verify_record.order_no 唯一键：同一订单只能核销一次，并发时第二个插入直接失败；</li>
 *   <li>t_order.markVerified 带 status = 1 条件：即使记录表因故没拦住，状态机也不会重复扣减。</li>
 * </ol>
 * <p>先插记录再改状态，顺序反了会出现"订单已核销但没有核销记录"的脏数据。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerifyService {

    private final OrderMapper orderMapper;
    private final VerifyRecordMapper verifyRecordMapper;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public VerifyOrderVO verify(Long operatorId, String code) {
        Order order = orderMapper.selectPaidByVerifyCode(code);
        if (order == null) {
            throw new BizException(ResultCode.VERIFY_CODE_INVALID);
        }
        if (order.getStatus() == Order.STATUS_VERIFIED) {
            throw new BizException(ResultCode.ORDER_ALREADY_VERIFIED);
        }

        VerifyRecord record = new VerifyRecord();
        record.setId(idGenerator.nextId());
        record.setOrderNo(order.getOrderNo());
        record.setVerifyCode(code);
        record.setOperatorId(operatorId);
        try {
            verifyRecordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.ORDER_ALREADY_VERIFIED);
        }

        LocalDateTime now = LocalDateTime.now();
        if (orderMapper.markVerified(order.getOrderNo(), now) == 0) {
            throw new BizException(ResultCode.ORDER_ALREADY_VERIFIED);
        }
        order.setStatus(Order.STATUS_VERIFIED);
        order.setVerifyTime(now);
        log.info("订单核销成功 orderNo={}, operatorId={}", order.getOrderNo(), operatorId);
        return VerifyOrderVO.of(order, operatorId);
    }

    /** 管理端：核销记录分页，按时间倒序。 */
    public PageResult<VerifyRecordVO> pageRecords(long pageNo, long pageSize) {
        Page<VerifyRecord> page = verifyRecordMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<VerifyRecord>lambdaQuery().orderByDesc(VerifyRecord::getId));
        List<VerifyRecordVO> records = page.getRecords().stream().map(VerifyRecordVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }
}
