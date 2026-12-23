package com.insectwood.devflow.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import com.insectwood.devflow.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;

/** TC-039: secrets are masked in what the application writes to its log (NFR-001). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.auth.jwt-secret=kkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkkk")
@ExtendWith(OutputCaptureExtension.class)
class LogMaskingTests {

    private static final Logger log = LoggerFactory.getLogger(LogMaskingTests.class);

    /** Assembled from parts so that secret scanners do not mistake the samples for real values. */
    private static final String SECRET = "s3cr3t" + "Value";
    private static final String API_KEY = "sk-" + "ant-" + SECRET;
    private static final String JWT = "eyJ" + "hbGciOiJIUzI1NiJ9." + "eyJzdWIiOiIxIn0." + SECRET;

    static Stream<Arguments> samples() {
        return Stream.of(
                Arguments.of("key " + API_KEY + " end", "key *** end"),
                Arguments.of("Authorization: Bearer " + SECRET, "Authorization: ***"),
                Arguments.of("authorization=" + SECRET, "authorization=***"),
                Arguments.of("{x-api-key=" + SECRET + ", a=1}", "{x-api-key=***, a=1}"),
                Arguments.of("Cookie: JSESSIONID=" + SECRET + "; theme=" + SECRET, "Cookie: ***"),
                Arguments.of("Set-Cookie: id=" + SECRET + "; HttpOnly", "Set-Cookie: ***"),
                Arguments.of("devflow_token=" + SECRET + "; Path=/", "devflow_token=***; Path=/"),
                Arguments.of("X-XSRF-TOKEN: " + SECRET, "X-XSRF-TOKEN: ***"),
                Arguments.of("token " + JWT + " end", "token *** end"),
                Arguments.of("{\"password\":\"" + SECRET + " with space\"}", "{\"password\":***}"),
                Arguments.of("LoginRequest[password=" + SECRET + "]", "LoginRequest[password=***]"),
                Arguments.of("passwordHash=" + SECRET + ", id=1", "passwordHash=***, id=1"),
                Arguments.of("DB_PASSWORD=" + SECRET, "DB_PASSWORD=***"));
    }

    @ParameterizedTest(name = "TC-039 {1}")
    @MethodSource("samples")
    void masksSecretValues(String text, String expected) {
        assertThat(LogMasker.mask(text)).isEqualTo(expected);
    }

    @Test
    void tc039_masksLogMessagesArgumentsAndExceptions(CapturedOutput output) {
        log.info("message {} and {}", API_KEY, "password=" + SECRET);
        log.error("request failed", new IllegalStateException("Authorization: Bearer " + SECRET,
                new IllegalArgumentException("cause " + JWT)));

        assertThat(output.getOut())
                .contains("message *** and password=***")
                .contains("IllegalStateException: Authorization: ***")
                .contains("IllegalArgumentException: cause ***")
                .doesNotContain(SECRET);
    }
}
