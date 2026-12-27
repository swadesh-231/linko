package com.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class ShortCodeGenerator {
    private static final String BASE_62_CHARS =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private final SecureRandom random = new SecureRandom();
    private final int length;

    public ShortCodeGenerator(@Value("${app.short-code.length}") int length) {
        this.length = length;
    }

    public String generate() {
        StringBuilder code = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            code.append(BASE_62_CHARS.charAt(random.nextInt(BASE_62_CHARS.length())));
        }
        return code.toString();
    }
}
