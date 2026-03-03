package com.example.demo.repository;

import com.example.demo.model.Room;
import com.example.demo.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    List<Room> findByHomestayId(Long homestayId);
    
    @Query("SELECT r FROM Room r WHERE r.homestay.host = :host")
    List<Room> findByHost(@Param("host") User host);

    boolean existsByRoomNumberAndHomestayIdAndIdNot(String roomNumber, Long homestayId, Long id);
    boolean existsByRoomNumberAndHomestayId(String roomNumber, Long homestayId);
}
