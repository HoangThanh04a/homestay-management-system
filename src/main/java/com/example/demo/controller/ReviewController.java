package com.example.demo.controller;

import com.example.demo.model.Booking;
import com.example.demo.model.Homestay;
import com.example.demo.model.Review;
import com.example.demo.model.User;
import com.example.demo.repository.BookingRepository;
import com.example.demo.repository.HomestayRepository;
import com.example.demo.repository.ReviewRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class ReviewController {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.example.demo.service.FileUploadService fileUploadService;

    @PostMapping("/reviews/add")
    public String addReview(@RequestParam Long homestayId,
                            @RequestParam Long bookingId,
                            @RequestParam Integer rating,
                            @RequestParam String comment,
                            @RequestParam(value = "reviewImages", required = false) org.springframework.web.multipart.MultipartFile[] reviewImages,
                            Authentication auth,
                            RedirectAttributes redirectAttributes) {
        
        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Homestay homestay = homestayRepository.findById(homestayId)
                .orElseThrow(() -> new RuntimeException("Homestay not found"));

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new RuntimeException("Booking not found"));

        java.time.LocalDate today = java.time.LocalDate.now();
        if (today.isBefore(booking.getCheckOutDate()) && booking.getStatus() != Booking.BookingStatus.COMPLETED) {
            redirectAttributes.addFlashAttribute("error", "Bạn chỉ có thể đánh giá kể từ ngày trả phòng (" + booking.getCheckOutDate() + ")!");
            return "redirect:/user/bookings";
        }

        if (reviewRepository.existsByBookingId(bookingId)) {
            redirectAttributes.addFlashAttribute("error", "Bạn đã đánh giá cho lần đặt phòng này rồi!");
            return "redirect:/user/bookings";
        }

        // Validate booking belongs to user
        // We use email to check if the user matches the customer of the booking
        if (!booking.getCustomer().getEmail().equals(user.getEmail())) {
             redirectAttributes.addFlashAttribute("error", "Bạn không có quyền đánh giá đặt phòng này!");
             return "redirect:/user/bookings";
        }

        Review review = new Review();
        review.setHomestay(homestay);
        review.setUser(user);
        review.setBooking(booking);
        review.setRating(rating);
        review.setComment(comment);

        // Handle Image Uploads
        if (reviewImages != null && reviewImages.length > 0) {
            java.util.List<String> imageUrls = new java.util.ArrayList<>();
            for (org.springframework.web.multipart.MultipartFile file : reviewImages) {
                if (!file.isEmpty()) {
                    try {
                        imageUrls.add(fileUploadService.saveFile(file));
                    } catch (java.io.IOException e) {
                        // Log error but continue
                    }
                }
            }
            if (!imageUrls.isEmpty()) {
                review.setImages(String.join(",", imageUrls));
            }
        }
        
        reviewRepository.save(review);

        // Update Homestay Average Rating
        List<Review> reviews = reviewRepository.findByHomestay(homestay);
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        // Round to 1 decimal place
        avg = Math.round(avg * 10.0) / 10.0;
        
        homestay.setAverageRating(avg);
        homestay.setTotalReviews(reviews.size());
        homestayRepository.save(homestay);

        redirectAttributes.addFlashAttribute("message", "Đánh giá của bạn đã được gửi!");
        return "redirect:/user/bookings";
    }

    @PostMapping("/reviews/edit")
    public String editReview(@RequestParam Long reviewId,
                             @RequestParam Integer rating,
                             @RequestParam String comment,
                             @RequestParam(value = "reviewImages", required = false) org.springframework.web.multipart.MultipartFile[] reviewImages,
                             Authentication auth,
                             RedirectAttributes redirectAttributes) {
        
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("Review not found"));

        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!review.getUser().getId().equals(user.getId())) {
             redirectAttributes.addFlashAttribute("error", "Bạn không có quyền sửa đánh giá này!");
             return "redirect:/user/bookings";
        }

        review.setRating(rating);
        review.setComment(comment);

        if (reviewImages != null && reviewImages.length > 0 && !reviewImages[0].isEmpty()) {
            java.util.List<String> imageUrls = new java.util.ArrayList<>();
            for (org.springframework.web.multipart.MultipartFile file : reviewImages) {
                if (!file.isEmpty()) {
                    try {
                        imageUrls.add(fileUploadService.saveFile(file));
                    } catch (java.io.IOException e) { }
                }
            }
            if (!imageUrls.isEmpty()) {
                review.setImages(String.join(",", imageUrls));
            }
        }

        reviewRepository.save(review);
        updateHomestayRating(review.getHomestay());

        redirectAttributes.addFlashAttribute("message", "Đánh giá đã được cập nhật!");
        return "redirect:/user/bookings";
    }

    @PostMapping("/reviews/delete")
    public String deleteReview(@RequestParam Long reviewId,
                               Authentication auth,
                               RedirectAttributes redirectAttributes) {
        
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("Review not found"));

        User user = userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Homestay homestay = review.getHomestay();
        boolean isAuthor = review.getUser().getId().equals(user.getId());
        boolean isOwner = homestay.getHost().getId().equals(user.getId());
        boolean isAdmin = user.getRole() == User.Role.ADMIN;

        if (isAuthor || isOwner || isAdmin) {
            reviewRepository.delete(review);
            updateHomestayRating(homestay);
            redirectAttributes.addFlashAttribute("message", "Đã xóa đánh giá thành công!");
        } else {
            redirectAttributes.addFlashAttribute("error", "Bạn không có quyền xóa đánh giá này!");
        }

        // Redirect based on role or back to where they came from
        if (isOwner && !isAuthor) {
            return "redirect:/homestays/" + homestay.getId();
        }
        return "redirect:/user/bookings";
    }

    private void updateHomestayRating(Homestay homestay) {
        List<Review> reviews = reviewRepository.findByHomestay(homestay);
        if (reviews.isEmpty()) {
            homestay.setAverageRating(0.0);
            homestay.setTotalReviews(0);
        } else {
            double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
            avg = Math.round(avg * 10.0) / 10.0;
            homestay.setAverageRating(avg);
            homestay.setTotalReviews(reviews.size());
        }
        homestayRepository.save(homestay);
    }
}
