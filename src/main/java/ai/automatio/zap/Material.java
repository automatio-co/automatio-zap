/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.httpclient.URI;
import org.apache.commons.httpclient.URIException;
import org.apache.commons.lang3.StringUtils;
import org.parosproxy.paros.core.scanner.Alert;
import org.parosproxy.paros.network.HttpMessage;

/**
 * What a question is about: a text taken from ZAP, the host it belongs to and, when the answer can
 * be written to one, the alert.
 */
record Material(String text, String host, Alert alert) {

    private static final int MAX_FIELD = 1500;

    static final Material NONE = new Material("", "", null);

    static Material of(HttpMessage message) {
        StringBuilder text = new StringBuilder(message.getRequestHeader().toString().strip());
        if (!message.getResponseHeader().isEmpty()) {
            text.append("\n\n").append(message.getResponseHeader().toString().strip());
        }
        return new Material(
                text.toString(), hostOf(message.getRequestHeader().getURI().toString()), null);
    }

    static Material of(Alert alert) {
        List<String> lines =
                List.of(
                        line("Alert", alert.getName()),
                        line("Risk", Alert.MSG_RISK[alert.getRisk()]),
                        line("Confidence", Alert.MSG_CONFIDENCE[alert.getConfidence()]),
                        line("CWE", alert.getCweId() > 0 ? String.valueOf(alert.getCweId()) : ""),
                        line("URL", alert.getUri()),
                        line("Parameter", alert.getParam()),
                        block("Attack", alert.getAttack()),
                        block("Evidence", alert.getEvidence()),
                        block("Description", alert.getDescription()),
                        block("Other info", alert.getOtherInfo()),
                        block("Reference", alert.getReference()));
        String text =
                lines.stream().filter(StringUtils::isNotEmpty).collect(Collectors.joining("\n"));
        return new Material(text, hostOf(alert.getUri()), alert);
    }

    String describe(boolean hideHost) {
        return HttpText.hideSecrets(hideHost ? HttpText.hideHost(text, host) : text).strip();
    }

    private static String line(String label, String value) {
        return StringUtils.isBlank(value) ? "" : label + ": " + cut(value);
    }

    /** The value starts on a line of its own, so that a header in it is seen as a header. */
    private static String block(String label, String value) {
        return StringUtils.isBlank(value) ? "" : label + ":\n" + cut(value);
    }

    private static String cut(String value) {
        return StringUtils.abbreviate(value.strip(), MAX_FIELD);
    }

    private static String hostOf(String uri) {
        try {
            return StringUtils.defaultString(new URI(uri, true).getHost());
        } catch (URIException e) {
            return "";
        }
    }
}
