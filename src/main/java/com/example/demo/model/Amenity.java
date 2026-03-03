package com.example.demo.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "amenities")
public class Amenity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Tên tiện ích không được để trống")
    @Size(min = 2, max = 50, message = "Tên tiện ích phải từ 2 đến 50 ký tự")
    @Column(nullable = false, unique = true)
    private String name;

    @NotBlank(message = "Icon không được để trống")
    @Column(nullable = false)
    private String icon; // Ví dụ: bi bi-wifi

    @Column(length = 50)
    private String type; // Ví dụ: Cơ bản, Giải trí...

    @Column(length = 200)
    private String description;

    public Amenity() {
    }

    public Amenity(Long id, String name, String icon, String type, String description) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.type = type;
        this.description = description;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
