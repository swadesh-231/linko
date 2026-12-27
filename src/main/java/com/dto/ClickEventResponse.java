package com.dto;

import java.time.Instant;

public record ClickEventResponse(

    Instant timestamp,
    String userAgent,
    String referrer,
    String country,
    String city

) {}