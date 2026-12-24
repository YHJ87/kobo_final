package com.kobo.kobo.service;

import com.kobo.kobo.dto.CreatorProfileDTO;
import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.dto.ProductDTO;
import com.kobo.kobo.mapper.FollowMapper;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

 //크리에이터 공개 프로필 + 팔로우
 //공개 프로필에는 닉네임·소개글·사진·헤더 색·가입일·팔로워 수·판매 중인 작품만 담음 (이메일·잔액 등은 제외)

@Service
@RequiredArgsConstructor
public class CreatorProfileService {

    private final MemberMapper memberMapper;
    private final ProductMapper productMapper;
    private final FollowMapper followMapper;

    // 크리에이터가 아니거나 없는 회원이면 null → 컨트롤러가 404 로 처리
    @Transactional(readOnly = true)
    public CreatorProfileDTO getProfile(Long creatorId) {
        MemberDTO m = memberMapper.findById(creatorId);
        if (m == null || !"ROLE_CREATOR".equals(m.getRole())) {
            return null;
        }
        CreatorProfileDTO p = new CreatorProfileDTO();
        p.setMemberId(m.getMemberId());
        p.setNickname(m.getNickname());
        p.setBio(m.getBio());
        p.setProfileImage(m.getProfileImage());
        p.setCoverColor(m.getCoverColor() == null ? "strawberry" : m.getCoverColor());
        p.setCreatedAt(m.getCreatedAt());
        p.setFollowerCount(followMapper.countFollowers(creatorId));
        return p;
    }

    @Transactional(readOnly = true)
    public List<ProductDTO> getProducts(Long creatorId) {
        return productMapper.findOnSaleBySellerId(creatorId);
    }

    @Transactional(readOnly = true)
    public boolean isFollowing(Long followerId, Long creatorId) {
        return followerId != null && followMapper.countFollowing(followerId, creatorId) > 0;
    }

    @Transactional
    public void follow(Long followerId, Long creatorId) {
        if (followerId.equals(creatorId)) {
            throw new IllegalArgumentException("fl.err.self");        // 나 자신은 팔로우할 수 없음
        }
        MemberDTO target = memberMapper.findById(creatorId);
        if (target == null || !"ROLE_CREATOR".equals(target.getRole())) {
            throw new IllegalArgumentException("fl.err.notCreator");  // 크리에이터만 팔로우할 수 있음
        }
        followMapper.insertFollow(followerId, creatorId);
    }

    @Transactional
    public void unfollow(Long followerId, Long creatorId) {
        followMapper.deleteFollow(followerId, creatorId);
    }
}
