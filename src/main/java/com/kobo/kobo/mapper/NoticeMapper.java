package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.NoticeDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 공지사항
@Mapper
public interface NoticeMapper {

    // ---- 관리자 ----
    void insert(NoticeDTO notice);                     // noticeId 가 채워짐
    int update(NoticeDTO notice);
    int delete(@Param("noticeId") Long noticeId);
    NoticeDTO findById(@Param("noticeId") Long noticeId);
    int setPublished(@Param("noticeId") Long noticeId, @Param("published") boolean published);

    // 관리자 목록: audience = ANY | ALL | USER | CREATOR, pattern = '%검색어%' 또는 null (제목)
    List<NoticeDTO> searchAdmin(@Param("audience") String audience, @Param("pattern") String pattern,
                                @Param("limit") int limit, @Param("offset") int offset);
    int countAdmin(@Param("audience") String audience, @Param("pattern") String pattern);

    // ---- 공개 (audiences = 이 사람이 볼 수 있는 대상 목록) ----
    List<NoticeDTO> listPublic(@Param("audiences") List<String> audiences, @Param("memberId") Long memberId,
                               @Param("limit") int limit, @Param("offset") int offset);
    int countPublic(@Param("audiences") List<String> audiences);
    NoticeDTO findPublic(@Param("noticeId") Long noticeId, @Param("audiences") List<String> audiences);

    /** 지금 상단 띠로 보여줄 공지 (최대 2건) */
    List<NoticeDTO> activeBanners(@Param("audiences") List<String> audiences);

    // ---- 새 공지 표시 ----
    int countUnread(@Param("memberId") Long memberId, @Param("audiences") List<String> audiences);
    void touchChecked(@Param("memberId") Long memberId);                 // '모두 읽음' (중요 공지는 제외하고 읽음 처리)
    void markRead(@Param("memberId") Long memberId, @Param("noticeId") Long noticeId);   // 공지를 열어 봄
}
