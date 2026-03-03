package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.*;

@Controller
@RequestMapping("/user/messages")
public class UserMessageController {

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private BookingRepository bookingRepository;

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName()).orElseThrow();
    }

    @GetMapping("/chat/host/{hostId}")
    public String chatWithHost(@PathVariable Long hostId, Model model, RedirectAttributes redirectAttributes) {
        User user = getCurrentUser();

        // Find if user has a valid booking with this host
        List<Customer> customers = customerRepository.findByEmail(user.getEmail());
        if (customers.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Bạn chưa có thông tin khách hàng!");
            return "redirect:/user/bookings";
        }

        Customer customer = customers.get(0);
        List<Booking> bookings = bookingRepository.findByCustomer(customer);

        boolean canChat = bookings.stream()
                .anyMatch(b -> b.getHomestay() != null && b.getHomestay().getHost() != null &&
                        java.util.Objects.equals(b.getHomestay().getHost().getId(), hostId)
                        && b.getStatus() != Booking.BookingStatus.CANCELLED);

        if (!canChat) {
            // Also allow chat with admin
            User host = userRepository.findById(hostId).orElse(null);
            if (host == null || host.getRole() != User.Role.ADMIN) {
                redirectAttributes.addFlashAttribute("error",
                        "Bạn chỉ có thể nhắn tin với chủ homestay mà bạn đã có lịch đặt phòng (không bị hủy)!");
                return "redirect:/user/bookings";
            }
        }

        return "redirect:/user/messages/chat/" + hostId;
    }

    @GetMapping("/chat/{partnerId}")
    public String viewChat(@PathVariable Long partnerId, Model model) {
        if (partnerId == null)
            return "redirect:/user/bookings";
        User user = getCurrentUser();
        User partner = userRepository.findById(partnerId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        List<Message> messages = messageRepository.findConversation(user, partner);
        // Mark as read
        for (Message m : messages) {
            if (m.getReceiver().getId().equals(user.getId()) && !m.getIsRead()) {
                m.setIsRead(true);
                m.setReadAt(LocalDateTime.now());
                messageRepository.save(m);
            }
        }

        Collections.reverse(messages);

        model.addAttribute("partner", partner);
        model.addAttribute("messages", messages);
        model.addAttribute("currentUser", user);
        return "user/messages/chat";
    }

    @PostMapping("/send")
    public String sendMessage(@RequestParam Long receiverId, @RequestParam String content) {
        if (receiverId == null)
            return "redirect:/user/bookings";
        User user = getCurrentUser();
        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        Message message = new Message();
        message.setSender(user);
        message.setReceiver(receiver);
        message.setContent(content);
        message.setIsRead(false);

        if (receiver.getRole() == User.Role.ADMIN) {
            message.setType(Message.MessageType.USER_TO_ADMIN);
        } else if (receiver.getRole() == User.Role.HOMESTAY) {
            message.setType(Message.MessageType.USER_TO_HOST);
        } else {
            message.setType(Message.MessageType.USER_TO_USER);
        }

        messageRepository.save(message);
        return "redirect:/user/messages/chat/" + receiverId;
    }
}
