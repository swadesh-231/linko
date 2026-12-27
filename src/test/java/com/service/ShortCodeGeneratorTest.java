package com.service;

import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShortCodeGeneratorTest {

    private final ShortCodeGenerator generator = new ShortCodeGenerator(6);

    @Test
    void generatesBase62CodesOfTheConfiguredLength() {
        Stream.generate(generator::generate)
                .limit(100)
                .forEach(code -> assertTrue(code.matches("[0-9a-zA-Z]{6}"), code));
    }

    @Test
    void generatesDifferentCodes() {
        assertEquals(100, Stream.generate(generator::generate).limit(100).distinct().count());
    }
}
