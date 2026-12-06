package com.linkgather.community.dto;

public record UserProfileVO(Long id, String nickname, String avatar, String bio,
                            long noteCount, long followerCount, long followingCount,
                            boolean followed, boolean self) {
}
