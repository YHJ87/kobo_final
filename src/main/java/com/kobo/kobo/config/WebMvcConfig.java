package com.kobo.kobo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import java.time.Duration;
import java.util.Locale;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    // application.properties 의 file.upload-dir (예: C:/kobo/uploads/)
    @Value("${file.upload-dir}")
    private String uploadDir;

    @Bean
    public LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver("KOBO_LANG");
        resolver.setDefaultLocale(Locale.KOREAN); // 기본 언어: 한국어
        resolver.setCookieMaxAge(Duration.ofDays(30));
        resolver.setCookiePath("/");
        return resolver;
    }

    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang"); // ?lang=ko 또는 ?lang=ja 감지
        return interceptor;
    }

    // 알림 수를 헤더에 보여주는 인터셉터 (정적 파일·오류 경로는 제외)
    private final NotificationInterceptor notificationInterceptor;

    private final AccountStatusInterceptor accountStatusInterceptor;   // 정지 회원 즉시 로그아웃
    private final NoticeInterceptor noticeInterceptor;                 // 공지 띠·새 공지 표시

    public WebMvcConfig(NotificationInterceptor notificationInterceptor, AccountStatusInterceptor accountStatusInterceptor,
                        NoticeInterceptor noticeInterceptor) {
        this.noticeInterceptor = noticeInterceptor;
        this.notificationInterceptor = notificationInterceptor;
        this.accountStatusInterceptor = accountStatusInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localeChangeInterceptor());
        registry.addInterceptor(accountStatusInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/css/**", "/js/**", "/images/**", "/uploads/**", "/error", "/auth/**");
        registry.addInterceptor(notificationInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/css/**", "/js/**", "/images/**", "/uploads/**", "/error");
        registry.addInterceptor(noticeInterceptor)   // 공지 띠·새 공지 표시
                .addPathPatterns("/**")
                .excludePathPatterns("/css/**", "/js/**", "/images/**", "/uploads/**", "/error");
    }

    // DB 에는 '/uploads/thumbnails/파일명' 으로 저장돼 있어서, 이 주소를 실제 업로드 폴더와 연결해 줘야 이미지가 보임
    //   ※ 판매용 원본 파일(/uploads/files/)은 일부러 연결하지 않음. 결제한 사람만 받아야 하는 파일이라서
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String base = uploadDir.endsWith("/") || uploadDir.endsWith("\\") ? uploadDir : uploadDir + "/";
        registry.addResourceHandler("/uploads/thumbnails/**")
                .addResourceLocations("file:" + base + "thumbnails/");

        // 프로필 사진도 같은 방식으로 연결. 파일명이 무작위(UUID)라 한 번 올린 파일은 바뀌지 않아서
        //   브라우저가 30일 동안 저장해 두게 했음 (페이지마다 다시 받지 않도록)
        // 미리보기 이미지도 공개 폴더로 연결 (파일명이 UUID 라 같은 방식으로 오래 저장해도 됨)
        registry.addResourceHandler("/uploads/previews/**")
                .addResourceLocations("file:" + base + "previews/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic());

        registry.addResourceHandler("/uploads/profiles/**")
                .addResourceLocations("file:" + base + "profiles/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic());
    }
}
