package com.example.demo.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "reviews")
@com.fasterxml.jackson.annotation.JsonIgnoreProperties({ "hibernateLazyInitializer", "handler" })
public class Review {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "homestay_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Homestay homestay;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user; // Người đánh giá

    @ManyToOne
    @JoinColumn(name = "booking_id")
    private Booking booking; // Đánh giá sau khi ở xong

    @Column(nullable = false)
    private Integer rating; // Điểm đánh giá (1-5 sao)

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String comment; // Bình luận

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String hostResponse; // Phản hồi từ chủ homestay

    private LocalDateTime hostResponseAt; // Thời gian phản hồi

    private Boolean isReported = false; // Bị báo cáo là đánh giá giả
    private String reportReason; // Lý do báo cáo

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String images; // URLs ảnh đánh giá (ngăn cách bởi dấu phẩy)

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Review() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Homestay getHomestay() {
        return homestay;
    }

    public void setHomestay(Homestay homestay) {
        this.homestay = homestay;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public String getHostResponse() {
        return hostResponse;
    }

    public void setHostResponse(String hostResponse) {
        this.hostResponse = hostResponse;
    }

    public LocalDateTime getHostResponseAt() {
        return hostResponseAt;
    }

    public void setHostResponseAt(LocalDateTime hostResponseAt) {
        this.hostResponseAt = hostResponseAt;
    }

    public Boolean getIsReported() {
        return isReported;
    }

    public void setIsReported(Boolean isReported) {
        this.isReported = isReported;
    }

    public String getReportReason() {
        return reportReason;
    }

    public void setReportReason(String reportReason) {
        this.reportReason = reportReason;
    }

    public String getImages() {
        return images;
    }

    public void setImages(String images) {
        this.images = images;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
