package com.kobo.kobo.payment;

public interface PaymentGateway {
    String getProviderCode(); // "TOSS" 또는 "STRIPE"
    void cancelPayment(String transactionKey, String cancelReason);
}