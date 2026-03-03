package com.example.demo.repository;

import com.example.demo.model.Message;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

       // Find messages between two users
       @Query("SELECT m FROM Message m WHERE " +
                     "(m.sender = :user1 AND m.receiver = :user2) OR " +
                     "(m.sender = :user2 AND m.receiver = :user1) " +
                     "ORDER BY m.createdAt DESC")
       List<Message> findConversation(@Param("user1") User user1, @Param("user2") User user2);

       // Find all messages sent by a user
       List<Message> findBySenderOrderByCreatedAtDesc(User sender);

       // Find all messages received by a user
       List<Message> findByReceiverOrderByCreatedAtDesc(User receiver);

       // Find unread messages for a user
       List<Message> findByReceiverAndIsReadFalseOrderByCreatedAtDesc(User receiver);

       // Count unread messages for a user
       long countByReceiverAndIsReadFalse(User receiver);

       // Find messages by type
       List<Message> findByTypeOrderByCreatedAtDesc(Message.MessageType type);

       // Find messages related to a booking
       List<Message> findByBookingIdOrderByCreatedAtDesc(Long bookingId);

       // Find messages related to a homestay
       List<Message> findByHomestayIdOrderByCreatedAtDesc(Long homestayId);

       // Get all conversations for a user (distinct users they've chatted with)
       @Query(value = "SELECT sender_id FROM messages WHERE receiver_id = :userId UNION SELECT receiver_id FROM messages WHERE sender_id = :userId", nativeQuery = true)
       List<Long> findConversationPartnerIds(@Param("userId") Long userId);

       @org.springframework.data.jpa.repository.Modifying
       @org.springframework.transaction.annotation.Transactional
       @Query(value = "DELETE FROM messages WHERE booking_id = :bookingId", nativeQuery = true)
       void hardDeleteByBookingId(@Param("bookingId") Long bookingId);
}
