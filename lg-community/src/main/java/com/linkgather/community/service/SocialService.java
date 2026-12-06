package com.linkgather.community.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.community.dto.ActionVO;
import com.linkgather.community.dto.UserProfileVO;
import com.linkgather.community.entity.Follow;
import com.linkgather.community.entity.Note;
import com.linkgather.community.mapper.FollowMapper;
import com.linkgather.community.mapper.NoteMapper;
import com.linkgather.user.dto.UserVO;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SocialService {

    private final FollowMapper followMapper;
    private final NoteMapper noteMapper;
    private final UserMapper userMapper;
    private final SnowflakeIdGenerator idGenerator;

    @Transactional
    public ActionVO follow(Long userId, Long targetUserId) {
        if (userId.equals(targetUserId)) {
            throw new BizException(ResultCode.FOLLOW_SELF);
        }
        requireUser(targetUserId);
        Follow existing = followMapper.selectOne(Wrappers.<Follow>lambdaQuery()
                .eq(Follow::getUserId, userId).eq(Follow::getFollowUserId, targetUserId));
        boolean following;
        if (existing == null) {
            Follow follow = new Follow();
            follow.setId(idGenerator.nextId());
            follow.setUserId(userId);
            follow.setFollowUserId(targetUserId);
            followMapper.insert(follow);
            following = true;
        } else {
            followMapper.deleteById(existing.getId());
            following = false;
        }
        return new ActionVO(following, followMapper.countFollowers(targetUserId));
    }

    public UserProfileVO profile(Long currentUserId, Long targetUserId) {
        User user = requireUser(targetUserId);
        long noteCount = noteMapper.selectCount(Wrappers.<Note>lambdaQuery()
                .eq(Note::getUserId, targetUserId).eq(Note::getStatus, 1));
        boolean followed = followMapper.selectCount(Wrappers.<Follow>lambdaQuery()
                .eq(Follow::getUserId, currentUserId).eq(Follow::getFollowUserId, targetUserId)) > 0;
        return new UserProfileVO(user.getId(), user.getNickname(), user.getAvatar(), user.getBio(),
                noteCount, followMapper.countFollowers(targetUserId), followMapper.countFollowing(targetUserId),
                followed, currentUserId.equals(targetUserId));
    }

    public List<UserVO> followers(Long targetUserId) {
        requireUser(targetUserId);
        return followMapper.selectList(Wrappers.<Follow>lambdaQuery()
                        .eq(Follow::getFollowUserId, targetUserId).orderByDesc(Follow::getId).last("LIMIT 100"))
                .stream().map(f -> userMapper.selectById(f.getUserId()))
                .filter(java.util.Objects::nonNull).map(UserVO::of).toList();
    }

    public List<UserVO> following(Long targetUserId) {
        requireUser(targetUserId);
        return followMapper.selectList(Wrappers.<Follow>lambdaQuery()
                        .eq(Follow::getUserId, targetUserId).orderByDesc(Follow::getId).last("LIMIT 100"))
                .stream().map(f -> userMapper.selectById(f.getFollowUserId()))
                .filter(java.util.Objects::nonNull).map(UserVO::of).toList();
    }

    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户不存在");
        }
        return user;
    }
}
