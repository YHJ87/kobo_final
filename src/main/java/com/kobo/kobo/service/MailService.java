package com.kobo.kobo.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

//메일 보내기

@Slf4j
@Service
public class MailService {

    private final ObjectProvider<JavaMailSender> mailSender;

    @Value("${app.mail.from:no-reply@kobo.local}")
    private String from;

    public MailService(ObjectProvider<JavaMailSender> mailSender) {
        this.mailSender = mailSender;
    }

    // 비밀번호 재설정 안내 메일 (한국어·일본어를 한 통에 같이 적음: 받는 사람의 언어를 서버가 모르기 때문)
    public void sendPasswordReset(String to, String link, int validMinutes) {
        String subject = "[Kobo] 비밀번호 재설정 / パスワード再設定";
        String body = "비밀번호를 다시 설정하려면 아래 링크를 열어 주세요. (" + validMinutes + "분 동안 유효해요)\n"
                + link + "\n\n"
                + "본인이 요청하지 않았다면 이 메일은 무시해 주세요.\n\n"
                + "----------\n\n"
                + "パスワードを再設定するには、下のリンクを開いてください。（" + validMinutes + "分間有効です）\n"
                + link + "\n\n"
                + "お心当たりがない場合は、このメールを破棄してください。\n";

        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("[개발용] 메일 서버가 설정되지 않아 메일을 보내지 않았어요. 받는 사람: {} / 재설정 링크: {}", to, link);
            return;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(from);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            sender.send(msg);
        } catch (RuntimeException e) {
            // 메일 실패를 화면에 드러내면 '가입된 이메일인지' 알려주는 셈이라, 로그에만 남김
            log.error("비밀번호 재설정 메일 발송 실패 - 받는 사람: {}", to, e);
        }
    }
}
