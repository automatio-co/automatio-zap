/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Map;
import org.apache.commons.httpclient.URI;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.parosproxy.paros.network.HttpHeader;
import org.parosproxy.paros.network.HttpMessage;
import org.parosproxy.paros.network.HttpRequestHeader;
import org.parosproxy.paros.network.HttpSender;
import org.zaproxy.zap.network.HttpRequestConfig;

/** Starts a question at automatio.ai and reads its answer, with ZAP's own networking. */
class AutomatioClient {

    /** What came back. {@code detail} is an argument of the message of the key. */
    sealed interface Reply {

        record Running(String jobId) implements Reply {}

        record Done(String jobId, String answer, int credits) implements Reply {}

        record Failed(String messageKey, String detail) implements Reply {}

        /** Nothing is decided yet, the same call can be repeated. */
        record Later(String messageKey, String detail) implements Reply {}
    }

    private static final Logger LOGGER = LogManager.getLogger(AutomatioClient.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String URL = "https://automatio.ai/api/v1/agent";

    // The listeners are scripts, replacer rules and authentication headers, which are there for the
    // tested sites: they shall neither see nor replace the API key.
    private static final HttpRequestConfig CONFIG =
            HttpRequestConfig.builder()
                    .setNotifyListeners(false)
                    .setFollowRedirects(false)
                    .setSoTimeout(60_000)
                    .build();

    private final HttpSender sender;

    AutomatioClient() {
        sender = new HttpSender(HttpSender.MANUAL_REQUEST_INITIATOR);
        sender.setUseGlobalState(false);
        sender.setUseCookies(false);
    }

    /** The server answers a repeated id with the job it already started, so nothing runs twice. */
    Reply start(String key, String id, String goal) {
        try {
            String body = MAPPER.writeValueAsString(Map.of("goal", goal, "idempotencyKey", id));
            return send(HttpRequestHeader.POST, URL, key, body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    Reply read(String key, String jobId) {
        return send(HttpRequestHeader.GET, URL + "/" + jobId, key, "");
    }

    private Reply send(String method, String url, String key, String body) {
        try {
            HttpMessage message = new HttpMessage(new URI(url, true));
            HttpRequestHeader header = message.getRequestHeader();
            header.setMethod(method);
            header.setHeader(HttpHeader.AUTHORIZATION, "Bearer " + key);
            header.setHeader("Accept", "application/json");
            header.setHeader(HttpHeader.CONTENT_TYPE, "application/json; charset=utf-8");
            message.getRequestBody().setCharset("UTF-8");
            message.setRequestBody(body);
            header.setContentLength(message.getRequestBody().length());
            sender.sendAndReceive(message, CONFIG);
            message.getResponseBody().setCharset("UTF-8");
            return parse(
                    message.getResponseHeader().getStatusCode(),
                    message.getResponseBody().toString());
        } catch (IOException e) {
            LOGGER.debug("Failed to reach automatio.ai", e);
            return new Reply.Later("automatio.error.unreachable", "");
        }
    }

    static Reply parse(int status, String body) {
        switch (status) {
            case 401:
                return new Reply.Failed("automatio.error.key", "");
            case 402:
                return new Reply.Failed("automatio.error.credits", "");
            case 403:
                return new Reply.Failed("automatio.error.permission", "");
            case 429:
                return new Reply.Later("automatio.error.busy", "");
            default:
                break;
        }
        if (status >= 400 && status < 500) {
            return new Reply.Failed("automatio.error.refused", String.valueOf(status));
        }
        JsonNode job = status >= 200 && status < 300 ? toJson(body) : null;
        if (job == null || !job.path("jobId").isTextual()) {
            return new Reply.Later("automatio.error.server", String.valueOf(status));
        }
        String jobId = job.get("jobId").asText();
        String state = job.path("status").asText();
        switch (state) {
            case "running":
                return new Reply.Running(jobId);
            case "completed":
                JsonNode result = job.path("result");
                String answer =
                        result.isTextual()
                                ? result.asText()
                                : job.path("resultWithheld").asText("");
                return new Reply.Done(jobId, answer, job.path("creditsSpent").asInt());
            default:
                return new Reply.Failed("automatio.error.ended", job.path("error").asText(state));
        }
    }

    private static JsonNode toJson(String body) {
        try {
            return MAPPER.readTree(body);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
