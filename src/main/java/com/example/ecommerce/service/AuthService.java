package com.example.ecommerce.service;

import com.example.ecommerce.config.JwtTokenProvider;
import com.example.ecommerce.dto.request.user.LoginRequest;
import com.example.ecommerce.dto.request.user.RefreshTokenRequest;
import com.example.ecommerce.dto.request.user.RegisterRequest;
import com.example.ecommerce.dto.response.AuthResponse;
import com.example.ecommerce.entity.Customer;
import com.example.ecommerce.entity.User;
import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.DuplicateResourceException;
import com.example.ecommerce.exception.TokenRefreshException;
import com.example.ecommerce.repository.CustomerRepository;
import com.example.ecommerce.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public String register(RegisterRequest request) {
        String email = StringUtils.hasText(request.getEmail())
                ? request.getEmail().trim()
                : request.getUsername().toLowerCase() + "@ecommerce.local";
        java.util.Map<String, String> conflicts = new java.util.LinkedHashMap<>();
        if (userRepository.existsByUsername(request.getUsername())) {
            conflicts.put("username", "Tên đăng nhập đã tồn tại");
        }
        if (customerRepository.existsByEmail(email)) {
            conflicts.put("email", "Email đã tồn tại");
        }
        if (!conflicts.isEmpty()) {
            String code = conflicts.size() > 1 ? "DUPLICATE_RESOURCE"
                    : conflicts.containsKey("email") ? "EMAIL_ALREADY_EXISTS" : "USERNAME_ALREADY_EXISTS";
            throw new DuplicateResourceException(code, conflicts);
        }

        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.USER)
                .build();
        User savedUser = userRepository.save(user);

        // Tao Customer profile gan voi User
        String fullName = StringUtils.hasText(request.getFullName()) ? request.getFullName().trim() : savedUser.getUsername();
        Customer customer = Customer.builder()
                .name(fullName)
                .email(email)
                .phone(StringUtils.hasText(request.getPhone()) ? request.getPhone().trim() : null)
                .status("ACTIVE")
                .user(savedUser)
                .build();
        customerRepository.save(customer);

        return "Dang ky tai khoan thanh cong";
    }

    // Dang nhap, nhan Access Token (15 phut) & Refresh Token (7 ngay)
    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsername(),
                        request.getPassword()
                )
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("User khong ton tai trong he thong"));

        String accessToken = jwtTokenProvider.generateAccessToken(authentication);
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getUsername());

        // Luu Refresh Token vao Redis (TTL = 7 ngay)
        refreshTokenService.saveRefreshToken(user.getUsername(), refreshToken, jwtTokenProvider.getRefreshTokenExpirationInMs());

        // Lay thong tin Customer Profile gan voi User
        Customer customer = customerRepository.findByUserId(user.getId()).orElse(null);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole().name())
                .customerId(customer != null ? customer.getId() : null)
                .fullName(customer != null ? customer.getName() : user.getUsername())
                .email(customer != null ? customer.getEmail() : null)
                .phone(customer != null ? customer.getPhone() : null)
                .status(customer != null ? customer.getStatus() : "ACTIVE")
                .build();
    }

    // Lam moi Access Token bang Refresh Token
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String reqRefreshToken = request.getRefreshToken();

        // 1. Kiem tra tinh hop le cua chu ky & han dung Refresh Token
        if (!jwtTokenProvider.validateRefreshToken(reqRefreshToken)) {
            throw new TokenRefreshException("Refresh token khong hop le hoac da het han!");
        }

        // 2. Kiem tra xem Refresh Token co bi blacklist khong
        if (tokenBlacklistService.isBlacklisted(reqRefreshToken)) {
            throw new TokenRefreshException("Refresh token nay da bi thu hoi!");
        }

        // 3. Kiem tra su ton tai cua Refresh Token trong Redis
        String username = refreshTokenService.getUsernameFromRefreshToken(reqRefreshToken);
        if (username == null) {
            throw new TokenRefreshException("Refresh token khong ton tai hoac da het han trong Redis!");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new TokenRefreshException("Khong tim thay nguoi dung tuong ung voi refresh token: " + username));

        // Kiem tra trang thai tai khoan: Neu INACTIVE, lap tuc huy Refresh Token va chan cap token moi
        if ("INACTIVE".equalsIgnoreCase(user.getStatus())) {
            refreshTokenService.deleteByUsername(username);
            throw new TokenRefreshException("Tai khoan cua ban da bi vo hieu hoa (INACTIVE). Vui long lien he quan tri vien.");
        }

        // 4. Tao Access Token moi (15 phut) kem role claim
        String role = "ROLE_" + user.getRole().name();
        String newAccessToken = jwtTokenProvider.generateAccessToken(username, role);

        // 5. Tao Refresh Token moi va xoay vong (Rotate Refresh Token)
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(username);
        refreshTokenService.saveRefreshToken(username, newRefreshToken, jwtTokenProvider.getRefreshTokenExpirationInMs());

        Customer customer = customerRepository.findByUserId(user.getId()).orElse(null);

        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .tokenType("Bearer")
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole().name())
                .customerId(customer != null ? customer.getId() : null)
                .fullName(customer != null ? customer.getName() : user.getUsername())
                .email(customer != null ? customer.getEmail() : null)
                .phone(customer != null ? customer.getPhone() : null)
                .status(user.getStatus())
                .build();
    }

    // Dang xuat: Dua Access Token vao Redis Blacklist & xoa Refresh Token trong Redis
    public String logout(HttpServletRequest request) {
        String token = getJwtFromRequest(request);
        if (StringUtils.hasText(token)) {
            long remainingMs = jwtTokenProvider.getRemainingExpirationInMs(token);
            if (remainingMs > 0) {
                // Dua Access Token vao Blacklist tren Redis voi TTL = thoi gian song con lai
                tokenBlacklistService.blacklistToken(token, remainingMs);
            }

            try {
                String username = jwtTokenProvider.getUsernameFromJWT(token);
                // Xoa Refresh Token cua user trong Redis
                refreshTokenService.deleteByUsername(username);
            } catch (Exception e) {
                log.warn("Khong the trich xuat username tu token khi logout: {}", e.getMessage());
            }
        }

        SecurityContextHolder.clearContext();
        return "Dang xuat thanh cong";
    }

    private String getJwtFromRequest(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}
