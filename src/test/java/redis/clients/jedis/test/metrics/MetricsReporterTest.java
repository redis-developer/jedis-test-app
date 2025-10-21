package redis.clients.jedis.test.metrics;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import redis.clients.jedis.test.config.TestRunProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Unit tests for MetricsReporter class, specifically focusing on the getJedisVersion() method.
 */
@ExtendWith(MockitoExtension.class)
class MetricsReporterTest {

    @Mock
    private TestRunProperties testRunProperties;

    private MetricsReporter metricsReporter;

    @BeforeEach
    void setUp() {
        // Use real SimpleMeterRegistry instances instead of mocks
        // to avoid NullPointerException when creating timers and counters
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        SimpleMeterRegistry simpleMeterRegistry = new SimpleMeterRegistry();
        metricsReporter = new MetricsReporter(meterRegistry, simpleMeterRegistry, testRunProperties);
    }

    @Test
    void getJedisVersion_shouldReturnActualVersion() {
        // When
        String version = metricsReporter.getJedisVersion();

        // Then
        assertThat(version).as("Version should be retrieved from pom.properties").isNotNull().isNotEmpty()
                .isNotEqualTo("unknown").matches("^\\d+\\.\\d+\\.\\d+.*$");
    }

    @Test
    void getJedisVersion_shouldReturnValidVersionFormat() {
        // When
        String version = metricsReporter.getJedisVersion();

        // Then
        // Version should be in format like "7.0.0" or "7.0.0-SNAPSHOT"
        assertThat(version).matches("^\\d+\\.\\d+\\.\\d+.*$|unknown");
    }

    @Test
    void getJedisVersion_shouldReturnConsistentValue() {
        // When
        String version1 = metricsReporter.getJedisVersion();
        String version2 = metricsReporter.getJedisVersion();

        // Then
        assertThat(version1).isEqualTo(version2);
    }

    @Test
    void getJedisVersion_shouldNotReturnNull() {
        // When
        String version = metricsReporter.getJedisVersion();

        // Then
        assertThat(version).isNotNull();
    }

    @Test
    void getJedisVersion_shouldNotReturnEmptyString() {
        // When
        String version = metricsReporter.getJedisVersion();

        // Then
        assertThat(version).isNotEmpty();
    }

    @Test
    void buildFinalResultJson_shouldIncludeClientMode() throws Exception {
        // Given
        when(testRunProperties.getAppName()).thenReturn("test-app");
        when(testRunProperties.getInstanceId()).thenReturn("test-instance");
        when(testRunProperties.getRunId()).thenReturn("test-run");
        ReflectionTestUtils.setField(metricsReporter, "testMode", "standalone");
        ReflectionTestUtils.setField(metricsReporter, "workloadType", "redis_commands");

        // When
        Object resultNode = ReflectionTestUtils.invokeMethod(metricsReporter, "buildFinalResultJson");

        // Then
        assertThat(resultNode).isNotNull();
        ObjectMapper mapper = new ObjectMapper();
        String jsonString = mapper.writeValueAsString(resultNode);
        JsonNode jsonNode = mapper.readTree(jsonString);

        assertThat(jsonNode.has("client_mode")).isTrue();
        assertThat(jsonNode.get("client_mode").asText()).isEqualTo("standalone");
    }

    @Test
    void buildFinalResultJson_shouldDefaultToUnknownWhenClientModeIsNull() throws Exception {
        // Given
        when(testRunProperties.getAppName()).thenReturn("test-app");
        when(testRunProperties.getInstanceId()).thenReturn("test-instance");
        when(testRunProperties.getRunId()).thenReturn("test-run");
        ReflectionTestUtils.setField(metricsReporter, "testMode", null);
        ReflectionTestUtils.setField(metricsReporter, "workloadType", "redis_commands");

        // When
        Object resultNode = ReflectionTestUtils.invokeMethod(metricsReporter, "buildFinalResultJson");

        // Then
        assertThat(resultNode).isNotNull();
        ObjectMapper mapper = new ObjectMapper();
        String jsonString = mapper.writeValueAsString(resultNode);
        JsonNode jsonNode = mapper.readTree(jsonString);

        assertThat(jsonNode.has("client_mode")).isTrue();
        assertThat(jsonNode.get("client_mode").asText()).isEqualTo("unknown");
    }

}
