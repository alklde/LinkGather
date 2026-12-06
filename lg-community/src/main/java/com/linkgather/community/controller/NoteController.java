package com.linkgather.community.controller;

import com.linkgather.common.api.Result;
import com.linkgather.common.auth.UserContext;
import com.linkgather.community.dto.*;
import com.linkgather.community.service.NoteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
@RequiredArgsConstructor
public class NoteController {

    private final NoteService noteService;

    @PostMapping
    public Result<NoteVO> publish(@RequestBody @Valid NotePublishRequest request) {
        return Result.ok(noteService.publish(UserContext.require(), request));
    }

    @GetMapping("/feed")
    public Result<List<NoteVO>> feed(@RequestParam(required = false) Long lastId,
                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(noteService.feed(UserContext.require(), lastId, size));
    }

    @GetMapping("/hot")
    public Result<List<NoteVO>> hot(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(noteService.hot(UserContext.require(), limit));
    }

    @GetMapping("/user/{userId}")
    public Result<List<NoteVO>> userNotes(@PathVariable Long userId,
                                          @RequestParam(defaultValue = "20") int limit) {
        return Result.ok(noteService.userNotes(UserContext.require(), userId, limit));
    }

    @GetMapping("/{id}")
    public Result<NoteVO> detail(@PathVariable Long id) {
        return Result.ok(noteService.detail(UserContext.require(), id));
    }

    @PostMapping("/{id}/like")
    public Result<ActionVO> like(@PathVariable Long id) {
        return Result.ok(noteService.toggleLike(UserContext.require(), id));
    }

    @PostMapping("/{id}/favorite")
    public Result<ActionVO> favorite(@PathVariable Long id) {
        return Result.ok(noteService.toggleFavorite(UserContext.require(), id));
    }

    @PostMapping("/{id}/comments")
    public Result<CommentVO> comment(@PathVariable Long id, @RequestBody @Valid CommentRequest request) {
        return Result.ok(noteService.comment(UserContext.require(), id, request));
    }

    @GetMapping("/{id}/comments")
    public Result<List<CommentVO>> comments(@PathVariable Long id) {
        return Result.ok(noteService.comments(id));
    }
}
