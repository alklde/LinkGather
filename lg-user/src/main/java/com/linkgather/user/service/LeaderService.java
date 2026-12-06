package com.linkgather.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.linkgather.common.api.PageResult;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.user.dto.LeaderApplyRequest;
import com.linkgather.user.dto.LeaderVO;
import com.linkgather.user.entity.Leader;
import com.linkgather.user.mapper.LeaderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaderService {

    /** 默认分佣比例 5%，审批时可调整 */
    private static final BigDecimal DEFAULT_COMMISSION_RATE = new BigDecimal("0.05");

    private final LeaderMapper leaderMapper;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public LeaderVO apply(Long userId, LeaderApplyRequest request) {
        Leader existing = leaderMapper.selectOne(
                Wrappers.<Leader>lambdaQuery().eq(Leader::getUserId, userId));
        if (existing != null) {
            if (existing.getStatus() == Leader.STATUS_REJECTED) {
                existing.setRealName(request.realName());
                existing.setPhone(request.phone());
                existing.setStatus(Leader.STATUS_PENDING);
                leaderMapper.updateById(existing);
                return LeaderVO.of(existing);
            }
            // 待审核或已通过，直接返回现状（幂等）
            return LeaderVO.of(existing);
        }
        Leader leader = new Leader();
        leader.setId(idGenerator.nextId());
        leader.setUserId(userId);
        leader.setRealName(request.realName());
        leader.setPhone(request.phone());
        leader.setCommissionRate(DEFAULT_COMMISSION_RATE);
        leader.setStatus(Leader.STATUS_PENDING);
        leaderMapper.insert(leader);
        return LeaderVO.of(leader);
    }

    public LeaderVO me(Long userId) {
        Leader leader = leaderMapper.selectOne(
                Wrappers.<Leader>lambdaQuery().eq(Leader::getUserId, userId));
        return leader == null ? null : LeaderVO.of(leader);
    }

    public Leader findByUserId(Long userId) {
        return leaderMapper.selectOne(Wrappers.<Leader>lambdaQuery().eq(Leader::getUserId, userId));
    }

    public Leader requireApproved(Long userId) {
        Leader leader = leaderMapper.selectOne(
                Wrappers.<Leader>lambdaQuery().eq(Leader::getUserId, userId));
        if (leader == null || leader.getStatus() != Leader.STATUS_APPROVED) {
            throw new BizException(ResultCode.FORBIDDEN, "仅审核通过的团长可操作");
        }
        return leader;
    }

    public Leader requireApprovedById(Long leaderId) {
        Leader leader = leaderMapper.selectById(leaderId);
        if (leader == null || leader.getStatus() != Leader.STATUS_APPROVED) {
            throw new BizException(ResultCode.FORBIDDEN, "团长不存在或未通过审核");
        }
        return leader;
    }

    /** 管理端：按状态分页查看团长申请。 */
    public PageResult<LeaderVO> adminPage(Integer status, long pageNo, long pageSize) {
        Page<Leader> page = leaderMapper.selectPage(Page.of(pageNo, pageSize),
                Wrappers.<Leader>lambdaQuery()
                        .eq(status != null, Leader::getStatus, status)
                        .orderByDesc(Leader::getId));
        List<LeaderVO> records = page.getRecords().stream().map(LeaderVO::of).toList();
        return PageResult.of(page.getTotal(), pageNo, pageSize, records);
    }

    /** 管理端：审批通过，可同时调整分佣比例。 */
    @Transactional
    public LeaderVO approve(Long leaderId, BigDecimal commissionRate) {
        Leader leader = leaderMapper.selectById(leaderId);
        if (leader == null) {
            throw new BizException(ResultCode.FORBIDDEN, "团长申请不存在");
        }
        if (commissionRate != null) {
            if (commissionRate.compareTo(BigDecimal.ZERO) <= 0
                    || commissionRate.compareTo(BigDecimal.ONE) > 0) {
                throw new BizException(ResultCode.PARAM_INVALID, "分佣比例需在 (0,1] 之间");
            }
            leader.setCommissionRate(commissionRate);
        }
        leader.setStatus(Leader.STATUS_APPROVED);
        leaderMapper.updateById(leader);
        return LeaderVO.of(leader);
    }

    /** 管理端：驳回申请，用户可修改资料后重新提交。 */
    @Transactional
    public LeaderVO reject(Long leaderId) {
        Leader leader = leaderMapper.selectById(leaderId);
        if (leader == null) {
            throw new BizException(ResultCode.FORBIDDEN, "团长申请不存在");
        }
        leader.setStatus(Leader.STATUS_REJECTED);
        leaderMapper.updateById(leader);
        return LeaderVO.of(leader);
    }
}
