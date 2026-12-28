package com.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.StringUtils;

import java.net.IDN;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RedirectUrlValidator implements ConstraintValidator<RedirectUrl, String> {
    private static final Pattern FORBIDDEN_CHARACTERS = Pattern.compile("[\\s\\p{Cc}\\p{Z}\\\\]");
    private static final Pattern HTTPS_URL = Pattern.compile(
            "(?i:https)://(?<host>\\[[0-9A-Fa-f:.]+]|[\\p{L}\\p{M}\\p{N}._-]+)(?::\\d{1,5})?(?:[/?#].*)?");

    private final String ownHost;

    public RedirectUrlValidator(@Value("${app.base-url}") String baseUrl) {
        this.ownHost = normalize(URI.create(baseUrl).getHost()).orElseThrow();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (!StringUtils.hasText(value)) {
            return true;
        }
        Matcher url = HTTPS_URL.matcher(value);
        if (FORBIDDEN_CHARACTERS.matcher(value).find() || !url.matches()) {
            return false;
        }
        return normalize(url.group("host"))
                .filter(host -> !host.equals(ownHost))
                .isPresent();
    }

    private static Optional<String> normalize(String host) {
        try {
            String asciiHost = IDN.toASCII(host, IDN.ALLOW_UNASSIGNED).toLowerCase(Locale.ROOT);
            return Optional.of(StringUtils.trimTrailingCharacter(asciiHost, '.'));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
