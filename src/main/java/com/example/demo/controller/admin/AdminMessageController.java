package com.example.demo.controller.admin;

import com.example.demo.model.Message;
import com.example.demo.model.User;
import com.example.demo.repository.MessageRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/admin/messages")
public class AdminMessageController {

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    // List all messages with filters
    @GetMapping
    public String listMessages(
            @RequestParam(required = false) Message.MessageType type,
            @RequestParam(required = false) Boolean isRead,
            @RequestParam(required = false) String search,
            Model model) {
        
        List<Message> messages = messageRepository.findAll();
        
        // Apply filters
        if (type != null) {
            messages = messages.stream()
                .filter(m -> m.getType() == type)
                .toList();
        }
        
        if (isRead != null) {
            messages = messages.stream()
                .filter(m -> m.getIsRead() == isRead)
                .toList();
        }
        
        if (search != null && !search.isEmpty()) {
            messages = messages.stream()
                .filter(m -> m.getContent().toLowerCase().contains(search.toLowerCase()) ||
                           (m.getSender() != null && m.getSender().getUsername().toLowerCase().contains(search.toLowerCase())) ||
                           (m.getReceiver() != null && m.getReceiver().getUsername().toLowerCase().contains(search.toLowerCase())))
                .toList();
        }
        
        model.addAttribute("messages", messages);
        model.addAttribute("messageTypes", Message.MessageType.values());
        model.addAttribute("selectedType", type);
        model.addAttribute("selectedIsRead", isRead);
        model.addAttribute("search", search);
        
        return "admin/messages/list";
    }

    // View message details
    @GetMapping("/view/{id}")
    public String viewMessage(@PathVariable Long id, Model model, RedirectAttributes redirectAttributes) {
        Message message = messageRepository.findById(id).orElse(null);
        if (message == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy tin nhắn!");
            return "redirect:/admin/messages";
        }
        
        model.addAttribute("message", message);
        return "admin/messages/view";
    }

    // View conversation between two users
    @GetMapping("/conversation")
    public String viewConversation(
            @RequestParam Long user1Id,
            @RequestParam Long user2Id,
            Model model,
            RedirectAttributes redirectAttributes) {
        
        User user1 = userRepository.findById(user1Id).orElse(null);
        User user2 = userRepository.findById(user2Id).orElse(null);
        
        if (user1 == null || user2 == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy người dùng!");
            return "redirect:/admin/messages";
        }
        
        List<Message> conversation = messageRepository.findConversation(user1, user2);
        
        model.addAttribute("user1", user1);
        model.addAttribute("user2", user2);
        model.addAttribute("messages", conversation);
        
        return "admin/messages/conversation";
    }

    // Send message as admin
    @GetMapping("/send")
    public String showSendMessageForm(
            @RequestParam(required = false) Long receiverId,
            Model model) {
        
        List<User> users = userRepository.findAll();
        model.addAttribute("users", users);
        model.addAttribute("message", new Message());
        
        if (receiverId != null) {
            User receiver = userRepository.findById(receiverId).orElse(null);
            model.addAttribute("selectedReceiver", receiver);
        }
        
        return "admin/messages/send";
    }

    @PostMapping("/send")
    public String sendMessage(
            @RequestParam Long receiverId,
            @RequestParam String content,
            @RequestParam(required = false) Long bookingId,
            @RequestParam(required = false) Long homestayId,
            RedirectAttributes redirectAttributes) {
        
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        User admin = userRepository.findByUsername(auth.getName()).orElse(null);
        User receiver = userRepository.findById(receiverId).orElse(null);
        
        if (admin == null || receiver == null) {
            redirectAttributes.addFlashAttribute("error", "Không thể gửi tin nhắn!");
            return "redirect:/admin/messages/send";
        }
        
        Message message = new Message();
        message.setSender(admin);
        message.setReceiver(receiver);
        message.setContent(content);
        message.setType(Message.MessageType.ADMIN_TO_USER);
        message.setIsRead(false);
        
        if (bookingId != null) {
            // Set booking if needed
        }
        
        if (homestayId != null) {
            // Set homestay if needed
        }
        
        messageRepository.save(message);
        redirectAttributes.addFlashAttribute("success", "Gửi tin nhắn thành công!");
        return "redirect:/admin/messages";
    }

    // Delete message
    @PostMapping("/delete/{id}")
    public String deleteMessage(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Message message = messageRepository.findById(id).orElse(null);
        if (message == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy tin nhắn!");
            return "redirect:/admin/messages";
        }
        
        try {
            messageRepository.deleteById(id);
            redirectAttributes.addFlashAttribute("success", "Xóa tin nhắn thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa tin nhắn!");
        }
        
        return "redirect:/admin/messages";
    }

    // Mark as read
    @PostMapping("/mark-read/{id}")
    public String markAsRead(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Message message = messageRepository.findById(id).orElse(null);
        if (message == null) {
            redirectAttributes.addFlashAttribute("error", "Không tìm thấy tin nhắn!");
            return "redirect:/admin/messages";
        }
        
        message.setIsRead(true);
        message.setReadAt(LocalDateTime.now());
        messageRepository.save(message);
        
        redirectAttributes.addFlashAttribute("success", "Đã đánh dấu tin nhắn là đã đọc!");
        return "redirect:/admin/messages/view/" + id;
    }

    // Bulk delete
    @PostMapping("/bulk-delete")
    public String bulkDelete(@RequestParam List<Long> messageIds, RedirectAttributes redirectAttributes) {
        try {
            messageRepository.deleteAllById(messageIds);
            redirectAttributes.addFlashAttribute("success", "Xóa " + messageIds.size() + " tin nhắn thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Không thể xóa tin nhắn!");
        }
        
        return "redirect:/admin/messages";
    }
}
