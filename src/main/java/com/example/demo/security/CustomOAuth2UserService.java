package com.example.demo.security;

import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    @Autowired
    private UserRepository userRepository;

    @SuppressWarnings("null")
    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User oauth2User = super.loadUser(userRequest);
        Map<String, Object> attributes = oauth2User.getAttributes();

        String email = (String) attributes.get("email");
        String name = (String) attributes.get("name");
        String picture = (String) attributes.get("picture");

        Optional<User> userOptional = userRepository.findByEmail(email);
        User user;
        if (userOptional.isPresent()) {
            user = userOptional.get();
            // Cập nhật thông tin mới nhất từ Google mỗi khi đăng nhập
            if (picture != null)
                user.setAvatar(picture);
            if (name != null && (user.getFullName() == null || user.getFullName().isEmpty())) {
                user.setFullName(name);
            }
            userRepository.save(user);
        } else {
            // Create new user if email not found
            user = new User();
            user.setEmail(email);
            user.setFullName(name);
            user.setUsername(email); // Use email as username for Google users
            user.setAvatar(picture);
            user.setRole(User.Role.USER);
            user.setActive(true);
            user.setPassword("OAUTH2_USER_" + java.util.UUID.randomUUID().toString()); // Dummy password for oauth2
            user.setCreatedAt(LocalDateTime.now());
            userRepository.save(user);
        }

        return new DefaultOAuth2User(
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())),
                attributes,
                "email" // Principal name will be email
        );
    }
}
