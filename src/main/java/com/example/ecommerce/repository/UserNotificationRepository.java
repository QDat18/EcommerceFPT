package com.example.ecommerce.repository;

import com.example.ecommerce.entity.UserNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserNotificationRepository extends JpaRepository<UserNotification, Long> {
    Page<UserNotification> findByUserUsernameOrderByCreatedAtDescIdDesc(String username, Pageable pageable);
    long countByUserUsernameAndReadAtIsNull(String username);
    Optional<UserNotification> findByIdAndUserUsername(Long id, String username);
}
