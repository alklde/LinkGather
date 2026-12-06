package com.linkgather.community.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.linkgather.common.api.ResultCode;
import com.linkgather.common.exception.BizException;
import com.linkgather.common.id.SnowflakeIdGenerator;
import com.linkgather.community.dto.ActionVO;
import com.linkgather.community.dto.CommentRequest;
import com.linkgather.community.dto.CommentVO;
import com.linkgather.community.dto.NotePublishRequest;
import com.linkgather.community.dto.NoteVO;
import com.linkgather.community.entity.Note;
import com.linkgather.community.entity.NoteComment;
import com.linkgather.community.entity.NoteFavorite;
import com.linkgather.community.entity.NoteLike;
import com.linkgather.community.mapper.NoteCommentMapper;
import com.linkgather.community.mapper.NoteFavoriteMapper;
import com.linkgather.community.mapper.NoteLikeMapper;
import com.linkgather.community.mapper.NoteMapper;
import com.linkgather.user.entity.User;
import com.linkgather.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NoteService {

    private static final String HOT_KEY = "lg:note:hot";
    private static final int MAX_IMAGES = 6;

    private final NoteMapper noteMapper;
    private final NoteLikeMapper likeMapper;
    private final NoteFavoriteMapper favoriteMapper;
    private final NoteCommentMapper commentMapper;
    private final UserMapper userMapper;
    private final SnowflakeIdGenerator idGenerator;
    private final StringRedisTemplate redisTemplate;

    @Transactional
    public NoteVO publish(Long userId, NotePublishRequest request) {
        List<String> images = request.images() == null ? List.of() : request.images();
        if (images.size() > MAX_IMAGES) {
            throw new BizException(ResultCode.PARAM_INVALID, "最多上传 6 张图片");
        }
        Note note = new Note();
        note.setId(idGenerator.nextId());
        note.setUserId(userId);
        note.setTitle(request.title().trim());
        note.setContent(request.content().trim());
        note.setImages(images.isEmpty() ? null : String.join(",", images));
        note.setShopId(request.shopId());
        note.setActivityId(request.activityId());
        note.setLikeCount(0);
        note.setFavoriteCount(0);
        note.setCommentCount(0);
        note.setViewCount(0);
        note.setStatus(1);
        noteMapper.insert(note);
        return build(List.of(note), userId).get(0);
    }

    public NoteVO detail(Long userId, Long noteId) {
        Note note = requireNote(noteId);
        noteMapper.incrView(noteId);
        return build(List.of(note), userId).get(0);
    }

    /**
     * 关注流：自己 + 关注的人，按 id 游标倒序。
     * 数据量上来后可改为「发件箱写扩散 + Redis ZSet」，当前用一条 JOIN 查询，简单且不会丢。
     */
    public List<NoteVO> feed(Long userId, Long lastId, int size) {
        String sub = "SELECT follow_user_id FROM t_follow WHERE user_id = " + userId;
        List<Note> notes = noteMapper.selectList(Wrappers.<Note>lambdaQuery()
                .eq(Note::getStatus, 1)
                .and(w -> w.eq(Note::getUserId, userId).or().inSql(Note::getUserId, sub))
                .lt(lastId != null, Note::getId, lastId)
                .orderByDesc(Note::getId)
                .last("LIMIT " + Math.min(Math.max(size, 1), 20)));
        return build(notes, userId);
    }

    public List<NoteVO> hot(Long userId, int limit) {
        int n = Math.min(Math.max(limit, 1), 20);
        Set<String> ids = redisTemplate.opsForZSet().reverseRange(HOT_KEY, 0, n - 1);
        List<Note> notes;
        if (ids == null || ids.isEmpty()) {
            notes = noteMapper.selectList(Wrappers.<Note>lambdaQuery()
                    .eq(Note::getStatus, 1).orderByDesc(Note::getLikeCount).last("LIMIT " + n));
        } else {
            List<Long> noteIds = ids.stream().map(Long::valueOf).toList();
            Map<Long, Note> map = noteMapper.selectBatchIds(noteIds).stream()
                    .collect(Collectors.toMap(Note::getId, Function.identity()));
            notes = noteIds.stream().map(map::get).filter(java.util.Objects::nonNull).toList();
        }
        return build(notes, userId);
    }

    public List<NoteVO> userNotes(Long currentUserId, Long targetUserId, int limit) {
        List<Note> notes = noteMapper.selectList(Wrappers.<Note>lambdaQuery()
                .eq(Note::getUserId, targetUserId).eq(Note::getStatus, 1)
                .orderByDesc(Note::getId).last("LIMIT " + Math.min(Math.max(limit, 1), 50)));
        return build(notes, currentUserId);
    }

    @Transactional
    public ActionVO toggleLike(Long userId, Long noteId) {
        requireNote(noteId);
        NoteLike existing = likeMapper.selectOne(Wrappers.<NoteLike>lambdaQuery()
                .eq(NoteLike::getNoteId, noteId).eq(NoteLike::getUserId, userId));
        boolean liked;
        if (existing == null) {
            NoteLike like = new NoteLike();
            like.setId(idGenerator.nextId());
            like.setNoteId(noteId);
            like.setUserId(userId);
            likeMapper.insert(like);
            noteMapper.incrLike(noteId, 1);
            redisTemplate.opsForZSet().incrementScore(HOT_KEY, String.valueOf(noteId), 1);
            liked = true;
        } else {
            likeMapper.deleteById(existing.getId());
            noteMapper.incrLike(noteId, -1);
            redisTemplate.opsForZSet().incrementScore(HOT_KEY, String.valueOf(noteId), -1);
            liked = false;
        }
        Note note = noteMapper.selectById(noteId);
        return new ActionVO(liked, note.getLikeCount());
    }

    @Transactional
    public ActionVO toggleFavorite(Long userId, Long noteId) {
        requireNote(noteId);
        NoteFavorite existing = favoriteMapper.selectOne(Wrappers.<NoteFavorite>lambdaQuery()
                .eq(NoteFavorite::getNoteId, noteId).eq(NoteFavorite::getUserId, userId));
        boolean favorited;
        if (existing == null) {
            NoteFavorite favorite = new NoteFavorite();
            favorite.setId(idGenerator.nextId());
            favorite.setNoteId(noteId);
            favorite.setUserId(userId);
            favoriteMapper.insert(favorite);
            noteMapper.incrFavorite(noteId, 1);
            favorited = true;
        } else {
            favoriteMapper.deleteById(existing.getId());
            noteMapper.incrFavorite(noteId, -1);
            favorited = false;
        }
        Note note = noteMapper.selectById(noteId);
        return new ActionVO(favorited, note.getFavoriteCount());
    }

    @Transactional
    public CommentVO comment(Long userId, Long noteId, CommentRequest request) {
        requireNote(noteId);
        NoteComment comment = new NoteComment();
        comment.setId(idGenerator.nextId());
        comment.setNoteId(noteId);
        comment.setUserId(userId);
        comment.setContent(request.content().trim());
        commentMapper.insert(comment);
        noteMapper.incrComment(noteId);
        User user = userMapper.selectById(userId);
        return CommentVO.of(comment, user.getNickname(), user.getAvatar());
    }

    public List<CommentVO> comments(Long noteId) {
        requireNote(noteId);
        List<NoteComment> comments = commentMapper.selectList(Wrappers.<NoteComment>lambdaQuery()
                .eq(NoteComment::getNoteId, noteId).orderByAsc(NoteComment::getId).last("LIMIT 100"));
        if (comments.isEmpty()) {
            return List.of();
        }
        Map<Long, User> users = userMapper.selectBatchIds(
                        comments.stream().map(NoteComment::getUserId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        return comments.stream().map(c -> {
            User u = users.get(c.getUserId());
            return CommentVO.of(c, u == null ? "邻居" : u.getNickname(), u == null ? null : u.getAvatar());
        }).toList();
    }

    private Note requireNote(Long noteId) {
        Note note = noteMapper.selectById(noteId);
        if (note == null || note.getStatus() == null || note.getStatus() != 1) {
            throw new BizException(ResultCode.NOTE_NOT_FOUND);
        }
        return note;
    }

    private List<NoteVO> build(List<Note> notes, Long currentUserId) {
        if (notes.isEmpty()) {
            return List.of();
        }
        List<Long> noteIds = notes.stream().map(Note::getId).toList();
        Map<Long, User> users = userMapper.selectBatchIds(
                        notes.stream().map(Note::getUserId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));
        Set<Long> liked = likeMapper.selectList(Wrappers.<NoteLike>lambdaQuery()
                        .eq(NoteLike::getUserId, currentUserId).in(NoteLike::getNoteId, noteIds))
                .stream().map(NoteLike::getNoteId).collect(Collectors.toSet());
        Set<Long> favorited = favoriteMapper.selectList(Wrappers.<NoteFavorite>lambdaQuery()
                        .eq(NoteFavorite::getUserId, currentUserId).in(NoteFavorite::getNoteId, noteIds))
                .stream().map(NoteFavorite::getNoteId).collect(Collectors.toSet());
        return notes.stream().map(n -> {
            User u = users.get(n.getUserId());
            return NoteVO.of(n, u == null ? "邻居" : u.getNickname(), u == null ? null : u.getAvatar(),
                    liked.contains(n.getId()), favorited.contains(n.getId()));
        }).toList();
    }
}
