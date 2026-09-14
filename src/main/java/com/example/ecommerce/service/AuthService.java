package com.example.ecommerce.service;

import com.example.ecommerce.dto.request.user.LoginRequest;
import com.example.ecommerce.dto.request.user.RegisterRequest;
import com.example.ecommerce.dto.response.AuthResponse;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.DuplicateResourceException;
import com.example.ecommerce.repository.UserRepository;
import com.example.ecommerce.config.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;

    // dang ky nguoi dung moi
    public String register(RegisterRequest request){
        if(userRepository.existsByUsername(request.getUsername())){
            throw new DuplicateResourceException("Username nay da duoc dang ky trong he thong" + request.getUsername());
        }

        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .build();
        userRepository.save(user);
        return "Dang ky tai khoan thanh cong";
    }

    // dang nhap, nhan jwt Token
    public AuthResponse login(LoginRequest request){
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtTokenProvider.generateToken(authentication);
        User user = userRepository.findByUsername(request.getUsername()).orElseThrow(() -> new RuntimeException("User khong ton tai trong he thong"));
        return new AuthResponse(jwt, user.getUsername(), user.getRole().name());
    }

    // dang xuat
    public String logout(){
        SecurityContextHolder.clearContext();
        return "Dang xuat thanh cong";
    }
}
