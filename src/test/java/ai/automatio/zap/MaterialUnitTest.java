/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;
import org.parosproxy.paros.core.scanner.Alert;
import org.parosproxy.paros.network.HttpMessage;

class MaterialUnitTest {

    @Test
    void shouldTakeTheHeadersOfAMessage() throws Exception {
        HttpMessage message =
                new HttpMessage(
                        "GET https://www.shop.test/a?id=7 HTTP/1.1\r\nHost: www.shop.test\r\nCookie: s=1\r\n\r\n",
                        new byte[0],
                        "HTTP/1.1 200 OK\r\nServer: nginx/1.18.0\r\nSet-Cookie: s=2\r\n\r\n",
                        "private body".getBytes());
        assertEquals(
                """
                GET https://target.example/a?id=… HTTP/1.1
                host: target.example
                cookie: s=…

                HTTP/1.1 200 OK
                Server: nginx/1.18.0
                Set-Cookie: s=…"""
                        .toLowerCase(),
                Material.of(message).describe(true).toLowerCase());
    }

    @Test
    void shouldHideASecretInTheEvidenceOfAnAlert() {
        Alert alert =
                new Alert(
                        10010, Alert.RISK_LOW, Alert.CONFIDENCE_MEDIUM, "Cookie No HttpOnly Flag");
        alert.setUri("https://www.shop.test/");
        alert.setEvidence("Set-Cookie: sid=abc");
        alert.setCweId(1004);
        Material material = Material.of(alert);
        assertSame(alert, material.alert());
        assertEquals(
                """
                Alert: Cookie No HttpOnly Flag
                Risk: Low
                Confidence: Medium
                CWE: 1004
                URL: https://target.example/
                Evidence:
                Set-Cookie: sid=…""",
                material.describe(true));
        assertFalse(material.describe(false).contains("sid=abc"));
    }

    @Test
    void shouldCutLongFields() {
        Alert alert = new Alert(1);
        alert.setUri("not a uri");
        alert.setOtherInfo("x ".repeat(10_000));
        assertEquals("", Material.of(alert).host());
        assertEquals(true, Material.of(alert).text().length() < 2000);
    }
}
