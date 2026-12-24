package com.kobo.kobo.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// 크리에이터 팔로우
@Mapper
public interface FollowMapper {
    void insertFollow(@Param("followerId") Long followerId, @Param("creatorId") Long creatorId);   // 이미 팔로우 중이면 무시
    int deleteFollow(@Param("followerId") Long followerId, @Param("creatorId") Long creatorId);
    int countFollowing(@Param("followerId") Long followerId, @Param("creatorId") Long creatorId); // 1 이면 팔로우 중
    int countFollowers(@Param("creatorId") Long creatorId);
}
