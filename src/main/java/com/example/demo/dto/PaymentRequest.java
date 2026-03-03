package com.example.demo.dto;

public class PaymentRequest {
    private Long bookingId;
    private String amount;
    private String orderInfo;

    public PaymentRequest() {
    }

    public PaymentRequest(Long bookingId, String amount, String orderInfo) {
        this.bookingId = bookingId;
        this.amount = amount;
        this.orderInfo = orderInfo;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }

    public String getOrderInfo() {
        return orderInfo;
    }

    public void setOrderInfo(String orderInfo) {
        this.orderInfo = orderInfo;
    }
}
