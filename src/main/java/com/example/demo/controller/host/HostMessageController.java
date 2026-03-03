package com.example.demo.controller.host;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/homestay/messages")
public class HostMessageController {

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private HomestayRepository homestayRepository;

    @Autowired
    private BookingRepository bookingRepository;

    private User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName()).orElseThrow();
    }

    @GetMapping
    public String listConversations(Model model) {
        User host = getCurrentUser();

        // Find all partners
        Long hostId = host.getId();
        List<User> partners = new ArrayList<>();
        if (hostId != null) {
            List<Long> partnerIds = messageRepository.findConversationPartnerIds(hostId);
            partners = partnerIds.stream()
                    .map(id -> userRepository.findById(id).orElse(null))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        }

        // Map to store latest message for each partner
        Map<Long, Message> latestMessages = new HashMap<>();
        for (User partner : partners) {
            List<Message> convo = messageRepository.findConversation(host, partner);
            if (!convo.isEmpty()) {
                latestMessages.put(partner.getId(), convo.get(0)); // findConversation returns DESC
            }
        }

        // Potential contacts: customers who booked my homestays + admins
        List<Homestay> myHomestays = homestayRepository.findByHost(host);
        List<Booking> myBookings = bookingRepository.findAll().stream()
                .filter(b -> b.getHomestay() != null && myHomestays.contains(b.getHomestay()))
                .collect(Collectors.toList());

        Set<User> potentialContacts = new HashSet<>();
        for (Booking b : myBookings) {
            if (b.getCustomer() != null && b.getCustomer().getEmail() != null) {
                String email = b.getCustomer().getEmail();
                if (email != null) {
                    userRepository.findByEmail(email).ifPresent(potentialContacts::add);
                }
            }
        }

        // Add admins
        userRepository.findAll().stream()
                .filter(u -> u.getRole() == User.Role.ADMIN)
                .forEach(potentialContacts::add);

        potentialContacts.remove(host);

        model.addAttribute("partners", partners);
        model.addAttribute("latestMessages", latestMessages);
        model.addAttribute("potentialContacts", potentialContacts);
        model.addAttribute("currentUser", host);
        return "host/messages/list";
    }

    @GetMapping("/chat/{userId}")
    public String chat(@PathVariable Long userId, Model model) {
        User host = getCurrentUser();
        User partner = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        List<Message> messages = messageRepository.findConversation(host, partner);
        // Mark as read
        for (Message m : messages) {
            if (m.getReceiver().getId().equals(host.getId()) && !m.getIsRead()) {
                m.setIsRead(true);
                m.setReadAt(LocalDateTime.now());
                messageRepository.save(m);
            }
        }

        Collections.reverse(messages); // Oldest first for display

        model.addAttribute("partner", partner);
        model.addAttribute("messages", messages);
        model.addAttribute("currentUser", host);
        return "host/messages/chat";
    }

    @PostMapping("/send")
    public String sendMessage(@RequestParam Long receiverId, @RequestParam String content) {
        if (receiverId == null)
            return "redirect:/homestay/messages";
        User host = getCurrentUser();
        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng"));

        Message message = new Message();
        message.setSender(host);
        message.setReceiver(receiver);
        message.setContent(content);
        message.setIsRead(false);

        if (receiver.getRole() == User.Role.ADMIN) {
            message.setType(Message.MessageType.USER_TO_ADMIN);
        } else {
            message.setType(Message.MessageType.HOST_TO_USER);
        }

        messageRepository.save(message);
        return "redirect:/homestay/messages/chat/" + receiverId;
    }
}
