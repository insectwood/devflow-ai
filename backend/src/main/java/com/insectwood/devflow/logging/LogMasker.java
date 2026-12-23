package com.insectwood.devflow.logging;

import java.util.List;
import java.util.regex.Pattern;

/** Replaces secret values with {@code ***}. Works on the finished log text, stack traces included. */
public final class LogMasker {

    private record Rule(Pattern pattern, String replacement) {
    }

    private static Rule rule(String regex, String replacement) {
        return new Rule(Pattern.compile(regex, Pattern.CASE_INSENSITIVE), replacement);
    }

    private static final List<Rule> RULES = List.of(
            // Anthropic API keys
            rule("sk-ant-[A-Za-z0-9_\\-]+", "***"),
            // Cookie and Set-Cookie headers: the rest of the line
            rule("\\b((?:set-)?cookie[\"']?\\s*[:=]\\s*)[^\\r\\n]+", "$1***"),
            // Authorization and x-api-key values, with or without a scheme
            rule("\\b((?:authorization|x-api-key)[\"']?\\s*[:=]\\s*\\[?[\"']?)(?:(?:bearer|basic)\\s+)?"
                    + "[^\\s\"',;\\]}]+", "$1***"),
            // The two cookies by name, also in the X-XSRF-TOKEN header
            rule("((?:devflow_token|XSRF-TOKEN)[\"']?\\s*[:=]\\s*[\"']?)[^\\s\"';,\\]}]+", "$1***"),
            // Anything shaped like a JWT
            rule("eyJ[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]*", "***"),
            // password, DB_PASSWORD, password_hash: quoted or bare value
            rule("(password(?:_?hash)?\\b[\"']?\\s*[:=]\\s*)"
                    + "(?:\"(?:\\\\.|[^\"\\\\\\r\\n])*\"|'[^'\\r\\n]*'|[^\\s,;&}\\])]+)", "$1***"));

    private LogMasker() {
    }

    public static String mask(String text) {
        String masked = text;
        for (Rule rule : RULES) {
            masked = rule.pattern().matcher(masked).replaceAll(rule.replacement());
        }
        return masked;
    }
}
