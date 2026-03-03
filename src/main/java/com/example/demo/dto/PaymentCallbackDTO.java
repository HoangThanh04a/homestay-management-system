package com.example.demo.dto;

import com.example.demo.model.Booking;

import java.math.BigDecimal;

public class PaymentCallbackDTO {
    private boolean success;
    private Booking booking;
    private BigDecimal amount;
    private String message;

    public PaymentCallbackDTO() {
    }

    public PaymentCallbackDTO(boolean success, Booking booking, BigDecimal amount, String message) {
        this.success = success;
        this.booking = booking;
        this.amount = amount;
        this.message = message;
    }

    public static Builder builder() {
        return new Builder();
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public static class Builder {
        private boolean success;
        private Booking booking;
        private BigDecimal amount;
        private String message;

        public Builder success(boolean success) {
            this.success = success;
            return this;
        }

        public Builder booking(Booking booking) {
            this.booking = booking;
            return this;
        }

        public Builder amount(BigDecimal amount) {
            this.amount = amount;
            return this;
        }

        public Builder message(String message) {
            this.message = message;
            return this;
        }

        public PaymentCallbackDTO build() {
            return new PaymentCallbackDTO(success, booking, amount, message);
        }
    }
}
