/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

/** Takes secrets and the name of the tested host out of a text before it leaves ZAP. */
final class HttpText {

    private static final String HIDDEN = "…";
    private static final String HOST = "target.example";
    private static final String SECRET =
            "auth|token|secret|session|csrf|xsrf|api-?key|apikey|passw|credential|signature|jwt";

    private static final Pattern HEADER = Pattern.compile("^([\\w-]+):[ \\t]*(.*)$");
    private static final Pattern SCHEME = Pattern.compile("^(\\S+ )\\S.*$");
    private static final Pattern SECRET_NAME = Pattern.compile(SECRET, Pattern.CASE_INSENSITIVE);
    private static final Pattern SECRET_FIELD =
            Pattern.compile(
                    "(\"[^\"]*(?:"
                            + SECRET
                            + ")[^\"]*\"\\s*:\\s*)(?:\"(?:[^\"\\\\]|\\\\.)*+\"|[^\\s,}\\]]+)",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern PARAMETER =
            Pattern.compile("([?&][^=&#\\s\"'<>]+)=[^&#\\s\"'<>]+");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");
    private static final Pattern LONG_ID =
            Pattern.compile(
                    "(?<![\\w-])(?=[A-Za-z_-]*\\d)(?=[\\d_-]*[A-Za-z])[A-Za-z0-9_-]{20,}"
                            + "(?:[.+/=][A-Za-z0-9_-]+)*");

    private HttpText() {}

    static String hideSecrets(String text) {
        String hidden =
                text.replace("\r\n", "\n")
                        .lines()
                        .map(HttpText::hideHeader)
                        .collect(Collectors.joining("\n"));
        hidden = SECRET_FIELD.matcher(hidden).replaceAll("$1\"" + HIDDEN + "\"");
        hidden = PARAMETER.matcher(hidden).replaceAll("$1=" + HIDDEN);
        hidden = EMAIL.matcher(hidden).replaceAll(HIDDEN);
        return LONG_ID.matcher(hidden).replaceAll(HIDDEN);
    }

    static String hideHost(String text, String host) {
        String site = siteOf(host);
        if (site.isEmpty()) {
            return text;
        }
        return Pattern.compile(
                        "(?<![\\w-])(?:[\\w-]+\\.)*" + Pattern.quote(site) + "(?![\\w-])",
                        Pattern.CASE_INSENSITIVE)
                .matcher(text)
                .replaceAll(HOST);
    }

    static String showHost(String text, String host) {
        return text.replace(HOST, host);
    }

    private static String siteOf(String host) {
        if (host.contains(":") || host.matches("[\\d.]+")) {
            return host;
        }
        String[] labels = host.toLowerCase(Locale.ROOT).split("\\.");
        int count = labels.length;
        int kept = count > 2 && labels[count - 2].length() < 4 ? 3 : 2;
        return String.join(".", Arrays.copyOfRange(labels, Math.max(0, count - kept), count));
    }

    private static String hideHeader(String line) {
        Matcher header = HEADER.matcher(line);
        if (!header.matches()) {
            return line;
        }
        String name = header.group(1);
        String value = header.group(2);
        switch (name.toLowerCase(Locale.ROOT)) {
            case "cookie":
                return name + ": " + value.replaceAll("(^|;\\s*)([^=;]+)=[^;]*", "$1$2=" + HIDDEN);
            case "set-cookie":
                return name + ": " + value.replaceFirst("^([^=;]*)=[^;]*", "$1=" + HIDDEN);
            case "authorization", "proxy-authorization":
                Matcher scheme = SCHEME.matcher(value);
                return name + ": " + (scheme.matches() ? scheme.group(1) : "") + HIDDEN;
            case "www-authenticate", "proxy-authenticate":
                return line;
            default:
                return SECRET_NAME.matcher(name).find() && StringUtils.isNotBlank(value)
                        ? name + ": " + HIDDEN
                        : line;
        }
    }
}
