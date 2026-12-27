package com.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(
        name = "click_events",
        indexes = {
                @Index(name = "idx_click_events_short_code", columnList = "shortCode")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClickEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String shortCode;

    @Column(name = "clicked_at", nullable = false)
    private Instant timestamp;

    private String ipAddress;

    @Column(length = 512)
    private String userAgent;

    @Column(length = 2048)
    private String referrer;

    private String country;

    private String city;
}
