package com.kobo.kobo.controller;

import com.kobo.kobo.dto.CreatorApplicationDTO;
import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.dto.ProfileUpdateDTO;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.CreatorService;
import com.kobo.kobo.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/mypage")
@RequiredArgsConstructor
public class MypageController {

    private final MemberMapper memberMapper;
    private final CreatorService creatorService;
    private final ProfileService profileService;   // 프로필 저장
    private final com.kobo.kobo.service.WithdrawalService withdrawalService;   // 회원 탈퇴

    // 마이페이지 메인
    @GetMapping
    public String mypage(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        CreatorApplicationDTO application = creatorService.getLatestApplication(member.getMemberId());

        model.addAttribute("member", member);
        model.addAttribute("creatorApp", application);
        return "mypage/index";
    }

    // 회원 탈퇴: 비밀번호 확인 → 비식별화 → 로그아웃 → 로그인 화면(탈퇴 안내)
    @PostMapping("/withdraw")
    public String withdraw(@AuthenticationPrincipal CustomUserDetails userDetails,
                           @RequestParam(name = "password", defaultValue = "") String password,
                           jakarta.servlet.http.HttpServletRequest request,
                           jakarta.servlet.http.HttpServletResponse response,
                           RedirectAttributes ra) {
        try {
            withdrawalService.withdraw(userDetails.getMemberId(), password);
        } catch (com.kobo.kobo.exception.AdminOpException e) {
            ra.addFlashAttribute("errorKey", e.getMessageKey());
            return "redirect:/mypage";
        }
        new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler()
                .logout(request, response, org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
        return "redirect:/auth/login?withdrawn=true";
    }

    // 크리에이터 전환 신청 폼
    @GetMapping("/creator/apply")
    public String applyForm(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        CreatorApplicationDTO latest = creatorService.getLatestApplication(member.getMemberId());

        // 이미 크리에이터이거나 심사 대기(PENDING) 중이면 마이페이지로 리다이렉트
        if ("ROLE_CREATOR".equals(member.getRole()) || (latest != null && "PENDING".equals(latest.getStatus()))) {
            return "redirect:/mypage";
        }

        model.addAttribute("member", member);
        model.addAttribute("creatorApplicationDTO", new CreatorApplicationDTO());
        return "mypage/creator_apply";
    }

    // 크리에이터 전환 신청 처리 (PENDING 상태로 접수)
    @PostMapping("/creator/apply")
    public String applySubmit(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @ModelAttribute("creatorApplicationDTO") CreatorApplicationDTO dto,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());

        if (bindingResult.hasErrors()) {
            model.addAttribute("member", member);
            return "mypage/creator_apply";
        }

        try {
            dto.setMemberId(member.getMemberId());
            creatorService.applyCreator(dto);
            redirectAttributes.addFlashAttribute("msg", "크리에이터 전환 신청이 접수되었습니다. 승인 완료 후 판매 기능을 이용하실 수 있습니다.");
            return "redirect:/mypage";
        } catch (IllegalStateException e) {
            model.addAttribute("member", member);
            model.addAttribute("errorMsg", e.getMessage());
            return "mypage/creator_apply";
        }
    }

    // 프로필 수정 (소개글·사진·닉네임·헤더 색)
    // 프로필 수정 화면: 지금 저장된 값으로 폼을 채움
    @GetMapping("/profile")
    public String profileForm(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());

        ProfileUpdateDTO form = new ProfileUpdateDTO();
        form.setNickname(member.getNickname());
        form.setBio(member.getBio());
        form.setCoverColor(member.getCoverColor() == null ? "strawberry" : member.getCoverColor());

        model.addAttribute("member", member);
        model.addAttribute("profileForm", form);
        return "mypage/profile_edit";
    }

    // 프로필 저장 (사진 파일이 함께 올라오므로 multipart 폼)
    @PostMapping("/profile")
    public String profileSubmit(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @ModelAttribute("profileForm") ProfileUpdateDTO form,
            BindingResult bindingResult,
            @RequestParam(value = "profileImageFile", required = false) MultipartFile imageFile,
            Model model,
            RedirectAttributes redirectAttributes) {

        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());

        if (!bindingResult.hasErrors()) {
            try {
                MemberDTO saved = profileService.updateProfile(member.getMemberId(), form, imageFile);

                // 로그인 정보(세션)에 들어 있는 닉네임·사진도 같이 바꿈
                // 안 바꾸면 헤더의 '닉네임님' 이 다시 로그인할 때까지 예전 이름으로 보임
                userDetails.getMember().setNickname(saved.getNickname());
                userDetails.getMember().setProfileImage(saved.getProfileImage());

                redirectAttributes.addFlashAttribute("profileSaved", true);   // 문구는 화면에서 한/일로 보여줌
                return "redirect:/mypage";
            } catch (IllegalArgumentException e) {
                // 서비스가 던진 메시지는 화면 문구 키 (예: pf.err.nicknameTaken)
                model.addAttribute("errorKey", e.getMessage());
            }
        }

        model.addAttribute("member", member);
        return "mypage/profile_edit";
    }
}
