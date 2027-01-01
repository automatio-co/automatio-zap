/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ai.automatio.zap.AutomatioClient.Reply;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class AutomatioClientUnitTest {

    static Stream<Arguments> replies() {
        return Stream.of(
                Arguments.of(
                        202, "{\"jobId\":\"j\",\"status\":\"running\"}", new Reply.Running("j")),
                Arguments.of(
                        200,
                        "{\"jobId\":\"j\",\"status\":\"completed\",\"result\":\"# A\",\"creditsSpent\":14}",
                        new Reply.Done("j", "# A", 14)),
                Arguments.of(
                        200,
                        "{\"jobId\":\"j\",\"status\":\"completed\",\"result\":null,\"resultWithheld\":\"why\"}",
                        new Reply.Done("j", "why", 0)),
                Arguments.of(
                        200,
                        "{\"jobId\":\"j\",\"status\":\"failed\",\"error\":\"broke\"}",
                        new Reply.Failed("automatio.error.ended", "broke")),
                Arguments.of(
                        200,
                        "{\"jobId\":\"j\",\"status\":\"cancelled\"}",
                        new Reply.Failed("automatio.error.ended", "cancelled")),
                Arguments.of(401, "{}", new Reply.Failed("automatio.error.key", "")),
                Arguments.of(402, "{}", new Reply.Failed("automatio.error.credits", "")),
                Arguments.of(403, "{}", new Reply.Failed("automatio.error.permission", "")),
                Arguments.of(429, "{}", new Reply.Later("automatio.error.busy", "")),
                Arguments.of(400, "{}", new Reply.Failed("automatio.error.refused", "400")),
                Arguments.of(503, "<html>", new Reply.Later("automatio.error.server", "503")),
                Arguments.of(302, "", new Reply.Later("automatio.error.server", "302")),
                Arguments.of(200, "<html>", new Reply.Later("automatio.error.server", "200")));
    }

    @ParameterizedTest
    @MethodSource("replies")
    void shouldReadReply(int status, String body, Reply expected) {
        assertEquals(expected, AutomatioClient.parse(status, body));
    }
}
