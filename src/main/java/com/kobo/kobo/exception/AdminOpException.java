package com.kobo.kobo.exception;

/*
 화면에 그대로 보여줄 수 있는 '업무 규칙 위반' 예외
 메시지에 한국어 문장 대신 문구 키(예: ad.err.notRefundable)를 담아서, 화면이 한/일로 번역
 */

public class AdminOpException extends RuntimeException {
    private final String messageKey;

    public AdminOpException(String messageKey) {
        super(messageKey);
        this.messageKey = messageKey;
    }

    public String getMessageKey() {
        return messageKey;
    }
}
