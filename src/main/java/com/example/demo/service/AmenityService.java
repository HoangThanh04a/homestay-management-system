package com.example.demo.service;

import com.example.demo.model.Amenity;
import java.util.List;
import java.util.Optional;

public interface AmenityService {
    List<Amenity> getAllAmenities();
    Optional<Amenity> getAmenityById(Long id);
    Amenity saveAmenity(Amenity amenity);
    void deleteAmenity(Long id);
    boolean existsByName(String name);
}
