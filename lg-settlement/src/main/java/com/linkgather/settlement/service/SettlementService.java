package com.linkgather.settlement.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.settlement.dto.AdminBillVO;
import com.linkgather.settlement.dto.SettlementBillVO;
import com.linkgather.settlement.dto.SettlementDetailVO;
import com.linkgather.settlement.dto.SettlementItemVO;
import com.linkgather.settlement.entity.SettlementBill;
import com.linkgather.settlement.entity.SettlementItem;
import com.linkgather.settlement.entity.VerifiedOrderRow;
import com.linkgather.settlement.mapper.SettlementBillMapper;
import com.linkgather.settlement.mapper.SettlementItemMapper;
import com.linkgather.settlement.mapper.SettlementQueryMapper;
import com.linkgather.user.entity.Leader;
import com.linkgather.user.service.LeaderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 团长结算。
 *
 * <p>结算口径：<b>已核销</b>订单才计入（用户没来自提的不算 GMV，也不该给团长分佣）。</p>
 * <p>幂等：同一期账单唯一键 (leader_id, period_start, period_end)，
 * 重复生成返回已有账单，不会把明细算两遍。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementService {

    private static final DateTimeFormatter BILL_NO_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private final SettlementBillMapper billMapper;
    private final SettlementItemMapper itemMapper;
    private final SettlementQueryMapper queryMapper;
    private final LeaderService leaderService;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public SettlementDetailVO generate(Long userId, YearMonth period) {
        Leader leader = leaderService.requireApproved(userId);
        LocalDate start = period.atDay(1);
        LocalDate end = start.plusMonths(1);
        SettlementBill existing = billMapper.selectByLeaderAndPeriod(leader.getId(), start, end);
        if (existing != null) {
            return detailOf(existing);
        }
        List<VerifiedOrderRow> rows = queryMapper.selectVerifiedOrders(leader.getId(),
                start.atStartOfDay(), end.atStartOfDay());
        BigDecimal totalAmount = rows.stream().map(VerifiedOrderRow::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal commission = totalAmount.multiply(leader.getCommissionRate())
                .setScale(2, RoundingMode.HALF_UP);

        SettlementBill bill = new SettlementBill();
        bill.setId(idGenerator.nextId());
        bill.setBillNo(generateBillNo(start));
        bill.setLeaderId(leader.getId());
        bill.setPeriodStart(start);
        bill.setPeriodEnd(end);
        bill.setOrderCount(rows.size());
        bill.setTotalAmount(totalAmount);
        bill.setCommissionRate(leader.getCommissionRate());
        bill.setCommission(commission);
        bill.setStatus(SettlementBill.STATUS_PENDING);
        try {
            billMapper.insert(bill);
        } catch (DuplicateKeyException e) {
            // 并发生成：另一请求已生成，直接返回它
            return detailOf(billMapper.selectByLeaderAndPeriod(leader.getId(), start, end));
        }
        for (VerifiedOrderRow row : rows) {
            SettlementItem item = new SettlementItem();
            item.setId(idGenerator.nextId());
            item.setBillId(bill.getId());
            item.setOrderNo(row.getOrderNo());
            item.setAmount(row.getAmount());
            item.setCommission(row.getAmount().multiply(leader.getCommissionRate())
                    .setScale(2, RoundingMode.HALF_UP));
            itemMapper.insert(item);
        }
        log.info("生成结算账单 billNo={}, leaderId={}, orderCount={}, commission={}",
                bill.getBillNo(), leader.getId(), rows.size(), commission);
        return detailOf(bill);
    }

    public List<SettlementBillVO> list(Long userId) {
        Leader leader = leaderService.requireApproved(userId);
        return billMapper.selectByLeader(leader.getId()).stream().map(SettlementBillVO::of).toList();
    }

    public SettlementDetailVO detail(Long userId, String billNo) {
        Leader leader = leaderService.requireApproved(userId);
        SettlementBill bill = billMapper.selectByBillNo(billNo);
        if (bill == null || !bill.getLeaderId().equals(leader.getId())) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND, "账单不存在");
        }
        return detailOf(bill);
    }

    /** 团长点击"确认收款"：CAS 置为已结算，重复调用返回当前状态。 */
    public SettlementBillVO settle(Long userId, String billNo) {
        Leader leader = leaderService.requireApproved(userId);
        SettlementBill bill = billMapper.selectByBillNo(billNo);
        if (bill == null || !bill.getLeaderId().equals(leader.getId())) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND, "账单不存在");
        }
        bill.setStatus(SettlementBill.STATUS_SETTLED);
        billMapper.update(bill, com.baomidou.mybatisplus.core.toolkit.Wrappers.<SettlementBill>lambdaUpdate()
                .eq(SettlementBill::getBillNo, billNo)
                .eq(SettlementBill::getStatus, SettlementBill.STATUS_PENDING));
        return SettlementBillVO.of(billMapper.selectByBillNo(billNo));
    }

    // ---------- 管理端 ----------

    public PageResult<AdminBillVO> adminPage(Integer status, long pageNo, long pageSize) {
        Page<SettlementBill> page = billMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<SettlementBill>lambdaQuery()
                        .eq(status != null, SettlementBill::getStatus, status)
                        .orderByDesc(SettlementBill::getId));
        List<AdminBillVO> records = page.getRecords().stream().map(AdminBillVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    /** 管理端确认打款：不校验团长归属，CAS 置为已结算，重复调用返回当前状态。 */
    public AdminBillVO adminSettle(String billNo) {
        SettlementBill bill = billMapper.selectByBillNo(billNo);
        if (bill == null) {
            throw new BizException(ResultCode.ORDER_NOT_FOUND, "账单不存在");
        }
        billMapper.update(null, Wrappers.<SettlementBill>lambdaUpdate()
                .eq(SettlementBill::getBillNo, billNo)
                .eq(SettlementBill::getStatus, SettlementBill.STATUS_PENDING)
                .set(SettlementBill::getStatus, SettlementBill.STATUS_SETTLED));
        return AdminBillVO.of(billMapper.selectByBillNo(billNo));
    }

    private SettlementDetailVO detailOf(SettlementBill bill) {
        List<SettlementItemVO> items = itemMapper.selectByBillId(bill.getId()).stream()
                .map(SettlementItemVO::of).toList();
        return new SettlementDetailVO(SettlementBillVO.of(bill), items);
    }

    private String generateBillNo(LocalDate periodStart) {
        return "B" + periodStart.format(BILL_NO_MONTH) + idGenerator.nextIdStr().substring(9);
    }
}
