package com.example.demo.test;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Test class to verify UserRepository can be imported and used
 */
@Component
public class UserRepositoryTest {
    
    @Autowired
    private UserRepository userRepository;
    
    public void testMethod() {
        // This is just to test if UserRepository can be autowired
        System.out.println("UserRepository is accessible: " + (userRepository != null));
    }
}
