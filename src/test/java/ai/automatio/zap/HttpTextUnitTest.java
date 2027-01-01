/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HttpTextUnitTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "Cookie: a=1; theme=dark|Cookie: a=…; theme=…",
                "Set-Cookie: sid=abc; Path=/; HttpOnly|Set-Cookie: sid=…; Path=/; HttpOnly",
                "Authorization: Bearer abc|Authorization: Bearer …",
                "authorization: abc|authorization: …",
                "X-Api-Key: k1|X-Api-Key: …",
                "WWW-Authenticate: Basic realm=\"x\"|WWW-Authenticate: Basic realm=\"x\"",
                "Server: nginx/1.18.0 (Ubuntu)|Server: nginx/1.18.0 (Ubuntu)",
                "GET /a?id=7&q=x HTTP/1.1|GET /a?id=…&q=… HTTP/1.1",
                "mail to jo@shop.test now|mail to … now",
                "{\"password\": \"a\\\"b\", \"page\": 2}|{\"password\": \"…\", \"page\": 2}",
                "{\"accessToken\":123}|{\"accessToken\":\"…\"}",
                "/f/3f2504e04f8911d39a0c0305e82c3301/x|/f/…",
                "strict-origin-when-cross-origin|strict-origin-when-cross-origin",
            })
    void shouldHideOnlySecrets(String text, String expected) {
        assertEquals(expected, HttpText.hideSecrets(text));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "https://api.shop.co.uk/a www.shop.co.uk|www.shop.co.uk|https://target.example/a target.example",
                "shop.com notshop.com shop.community|shop.com|target.example notshop.com shop.community",
                "Host: 10.0.0.5:8080|10.0.0.5|Host: target.example:8080",
                "Host: LOCALHOST:80|localhost|Host: target.example:80",
                "no host here|''|no host here",
            })
    void shouldHideHost(String text, String host, String expected) {
        assertEquals(expected, HttpText.hideHost(text, host));
    }

    @Test
    void shouldKeepLines() {
        assertEquals("A: 1\n\nB: 2", HttpText.hideSecrets("A: 1\r\n\r\nB: 2"));
    }

    @Test
    void shouldReadLongTextsQuickly() {
        String text = "\"token\": \"" + "a\\\\".repeat(50_000) + "_".repeat(50_000);
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> HttpText.hideSecrets(text));
    }
}
