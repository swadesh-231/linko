package com.repository;

import com.entity.UrlData;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

public interface UrlRepository extends JpaRepository<UrlData, Long> {
    boolean existsByShortCode(String shortCode);

    Optional<UrlData> findByShortCodeAndActiveTrue(String shortCode);

    Optional<UrlData> findByShortCodeAndCreatedBy(String shortCode, String createdBy);

    @Transactional
    @Modifying
    @Query("update UrlData u set u.clickCount = u.clickCount + 1 where u.shortCode = :shortCode")
    void incrementClickCount(String shortCode);

    @Transactional
    @Modifying
    @Query("update UrlData u set u.active = false where u.shortCode = :shortCode and u.createdBy = :createdBy")
    int deactivate(String shortCode, String createdBy);

    @Transactional
    @Modifying
    @Query("update UrlData u set u.active = false where u.active = true and u.expiresAt <= :moment")
    int deactivateExpired(Instant moment);
}
