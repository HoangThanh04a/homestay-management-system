package com.example.demo;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class PasswordGenerator {
    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        
        System.out.println("ADMIN password hash: " + encoder.encode("ADMIN"));
        System.out.println("USER password hash: " + encoder.encode("USER"));
        System.out.println("HOMESTAY password hash: " + encoder.encode("HOMESTAY"));
    }
}
