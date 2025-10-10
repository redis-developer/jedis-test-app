package redis.clients.jedis.test.metrics;

import redis.clients.jedis.test.config.TestRunProperties;
import redis.clients.jedis.test.workloads.BaseWorkload;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.ValueAtPercentile;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
public class MetricsReporter {

    private static final Logger log = LoggerFactory.getLogger("simple-metrics-reporter");

    public static final String REDIS_OPERATION_DURATION_TOTAL = "redis.operation.duration.total";

    public static final String REDIS_OPERATION_DURATION = "redis.operation.duration";

    public static final String REDIS_OPERATIONS_TOTAL = "redis.operations.total";

    public static final String REDIS_TEST_DURATION = "redis.test.duration";

    private final MeterRegistry meterRegistry;

    private final SimpleMeterRegistry simpleMeterRegistry;

    private final TestRunProperties testRunProperties;

    @Value("${runner.test.workload.type}")
    private String workloadType;

    @Value("${runner.test.mode:unknown}")
    private String testMode;

    @Value("${logging.file.path:logs}")
    private String logPath;

    private final Map<CommandKey, Timer> commandLatencyTimers = new ConcurrentHashMap<>();

    private final Timer commandLatencyTotalTimer;

    private final Map<String, Counter> commandErrorCounters = new ConcurrentHashMap<>();

    private final Map<CommandKey, Counter> commandTotalCounter = new ConcurrentHashMap<>();

    private final Counter commandErrorTotalCounter;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile Instant testRunStart;

    private volatile Instant testRunEnd;

    public MetricsReporter(MeterRegistry meterRegistry, SimpleMeterRegistry simpleMeterRegistry,
            TestRunProperties testRunProperties) {
        this.meterRegistry = meterRegistry;
        this.simpleMeterRegistry = simpleMeterRegistry;
        this.testRunProperties = testRunProperties;
        this.commandLatencyTotalTimer = createCommandLatencyTotalTimer();
        this.commandErrorTotalCounter = createCommandErrorTotalCounter();
    }

    public MeterRegistry getMeterRegistry() {
        return meterRegistry;
    }

    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }

    public Timer.Sample startCommandTimer() {
        return Timer.start(meterRegistry);
    }

    public void recordStartTime() {
        this.testRunStart = Instant.now();
    }

    public void recordEndTime() {
        this.testRunEnd = Instant.now();
        Timer.builder(REDIS_TEST_DURATION).description("Measures the duration of the test run").register(meterRegistry)
                .record(Duration.between(testRunStart, testRunEnd));
        dumpFinalSummary();
        dumpFinalResult();
    }

    public record CommandKey(String commandName, OperationStatus status) {
    }

    public void recordCommandLatency(CommandKey commandKey, Timer.Sample sample) {
        Timer timer = commandLatencyTimers.computeIfAbsent(commandKey, this::createCommandLatencyTimer);
        long timeNs = sample.stop(timer);
        commandLatencyTotalTimer.record(Duration.ofNanos(timeNs));
        Counter counter = commandTotalCounter.computeIfAbsent(commandKey, this::createCommandTotalCounter);
        counter.increment();
    }

    public void incrementCommandError(String commandName) {
        commandErrorCounters.computeIfAbsent(commandName, this::createCommandErrorCounter).increment();
        commandErrorTotalCounter.increment();
    }

    public void recordWorkloadExecutionDuration(Timer.Sample sample, String workloadName, BaseWorkload.Status status) {
        Timer workloadDuration = Timer.builder("redis.workload.execution.duration")
                .description("Time taken to complete a workload").tag("workload", workloadName)
                .tag("status", status.name().toLowerCase()).register(meterRegistry);
        sample.stop(workloadDuration);
    }

    private Timer createCommandLatencyTimer(CommandKey commandKey) {
        return Timer.builder(REDIS_OPERATION_DURATION).description(
                "Measures the execution time of Redis commands from API invocation until command completion per command")
                .tag("command", commandKey.commandName).tag("status", commandKey.status.name().toLowerCase())
                .publishPercentileHistogram(true).publishPercentiles(0.5, 0.95, 0.99).register(meterRegistry);
    }

    private Timer createCommandLatencyTotalTimer() {
        return Timer.builder(REDIS_OPERATION_DURATION_TOTAL)
                .description("Measures the execution time of Redis commands from API invocation until command completion")
                .publishPercentileHistogram(true).publishPercentiles(0.5, 0.95, 0.99).register(meterRegistry);
    }

    private Counter createCommandErrorCounter(String commandName) {
        return Counter.builder("redis.command.errors")
                .description("Counts the number of failed Redis command API calls that completed with an exception per command")
                .tag("command", commandName).register(meterRegistry);
    }

    private Counter createCommandTotalCounter(CommandKey commandKey) {
        return Counter.builder(REDIS_OPERATIONS_TOTAL)
                .description("Counts the number of total Redis command API calls completed successfully or with an error")
                .tag("command", commandKey.commandName).tag("status", commandKey.status.name().toLowerCase())
                .register(meterRegistry);
    }

    private Counter createCommandErrorTotalCounter() {
        return Counter.builder("redis.command.total.errors")
                .description("Counts the number of failed Redis command API calls that completed with an exception")
                .register(meterRegistry);
    }

    public static CommandKey cmdKeyOk(String commandName) {
        return new CommandKey(commandName, OperationStatus.SUCCESS);
    }

    public static CommandKey cmdKeyError(String commandName, Throwable throwable) {
        return new CommandKey(commandName, OperationStatus.ERROR);
    }

    private void dumpFinalSummary() {
        try {
            Timer durationTotalTimer = simpleMeterRegistry != null
                    ? simpleMeterRegistry.find(REDIS_OPERATION_DURATION_TOTAL).timer()
                    : null;
            if (durationTotalTimer == null) {
                return;
            }
            HistogramSnapshot snapshot = durationTotalTimer.takeSnapshot();
            double median = -1, p95 = -1, p99 = -1;
            for (ValueAtPercentile p : snapshot.percentileValues()) {
                if (p.percentile() == 0.5)
                    median = p.value(TimeUnit.MILLISECONDS);
                else if (p.percentile() == 0.95)
                    p95 = p.value(TimeUnit.MILLISECONDS);
                else if (p.percentile() == 0.99)
                    p99 = p.value(TimeUnit.MILLISECONDS);
            }
            log.info("=== FINAL TEST SUMMARY (workload={}) ===", workloadType);
            log.info("latency_ms: min=0, max={}, median={}, p95={}, p99={}", snapshot.max(TimeUnit.MILLISECONDS), median, p95,
                    p99);
        } catch (Exception e) {
            log.warn("Failed to dump final summary", e);
        }
    }

    public void dumpFinalResult() {
        try {
            ObjectNode result = buildFinalResultJson();
            String jsonResult = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(result);

            // Log to console
            log.info("=== FINAL TEST RESULTS ===");
            log.info(jsonResult);
            log.info("=== END FINAL TEST RESULTS ===");

            // Write to file
            writeResultsToFile(jsonResult);

        } catch (Exception e) {
            log.error("Error generating final result", e);
        }
    }

    private void writeResultsToFile(String jsonResult) {
        try {
            // Create logs directory if it doesn't exist
            Path logDir = Paths.get(logPath);
            if (!Files.exists(logDir)) {
                Files.createDirectories(logDir);
                log.info("Created log directory: {}", logDir.toAbsolutePath());
            }

            // Write to test-run-summary.json
            Path summaryFile = logDir.resolve("test-run-summary.json");
            Files.write(summaryFile, jsonResult.getBytes());
            log.info("Final test results written to: {}", summaryFile.toAbsolutePath());

        } catch (IOException e) {
            log.error("Failed to write final results to file", e);
        }
    }

    private ObjectNode buildFinalResultJson() {
        ObjectNode result = objectMapper.createObjectNode();

        // Basic run information
        result.put("app_name", testRunProperties.getAppName());
        result.put("instance_id", testRunProperties.getInstanceId());
        result.put("run_id", testRunProperties.getRunId());
        result.put("version", getJedisVersion());
        result.put("client_mode", testMode != null ? testMode : "unknown");

        // Test duration
        result.put("workload_name", workloadType != null ? workloadType : "unknown");

        // Command counts and success rate
        RedisOperationsStatsSummary redisOperationsStatsSummary = getRedisOperationsStatsSummary();
        result.put("total_commands_count", redisOperationsStatsSummary.totalCommands);
        result.put("successful_commands_count", redisOperationsStatsSummary.successfulCommands);
        result.put("failed_commands_count", redisOperationsStatsSummary.failedCommands);
        result.put("success_rate",
                String.format("%.2f%%", redisOperationsStatsSummary.totalCommands > 0
                        ? (redisOperationsStatsSummary.successfulCommands * 100.0 / redisOperationsStatsSummary.totalCommands)
                        : 0.0));

        // Run timestamps (as epoch seconds)
        result.put("run_start", testRunStart != null ? testRunStart.getEpochSecond() : -1);
        result.put("run_end", testRunEnd != null ? testRunEnd.getEpochSecond() : -1);

        // Latency statistics
        LatencyStats latencyStats = getLatencyStats();
        result.put("min_latency_ms", latencyStats.min());
        result.put("max_latency_ms", latencyStats.max());
        result.put("median_latency_ms", latencyStats.median());
        result.put("p95_latency_ms", latencyStats.p95());
        result.put("p99_latency_ms", latencyStats.p99());

        return result;
    }

    record RedisOperationsStatsSummary(long totalCommands, long successfulCommands, long failedCommands) {
    }

    private RedisOperationsStatsSummary getRedisOperationsStatsSummary() {
        if (simpleMeterRegistry == null) {
            return new RedisOperationsStatsSummary(0, 0, 0);
        }

        // Command counts and success rate
        long totalCommands = 0;
        long successfulCommands = 0;
        long failedCommands = 0;
        Collection<Timer> operationDurationTimers = simpleMeterRegistry.find(REDIS_OPERATION_DURATION).timers();
        for (Timer m : operationDurationTimers) {
            String status = m.getId().getTag("status");
            if (status == null) {
                totalCommands += m.count();
            } else {
                switch (status) {
                    case "success":
                        totalCommands += m.count();
                        successfulCommands += m.count();
                        break;
                    case "error":
                        totalCommands += m.count();
                        failedCommands += m.count();
                        break;
                    default:
                        totalCommands += m.count();
                        break;
                }
            }
        }

        return new RedisOperationsStatsSummary(totalCommands, successfulCommands, failedCommands);
    }

    record LatencyStats(double min, double max, double median, double p95, double p99) {
    }

    private LatencyStats getLatencyStats() {
        if (simpleMeterRegistry == null) {
            return new LatencyStats(-1, -1, -1, -1, -1);
        }

        Timer durationTotalTimer = simpleMeterRegistry.find(REDIS_OPERATION_DURATION_TOTAL).timer();
        if (durationTotalTimer == null) {
            return new LatencyStats(-1, -1, -1, -1, -1);
        }
        HistogramSnapshot snapshot = durationTotalTimer.takeSnapshot();
        ValueAtPercentile[] percentiles = snapshot.percentileValues();
        double median = -1;
        double p95 = -1;
        double p99 = -1;
        for (ValueAtPercentile p : percentiles) {
            if (p.percentile() == 0.5) {
                median = p.value(TimeUnit.MILLISECONDS);
            } else if (p.percentile() == 0.95) {
                p95 = p.value(TimeUnit.MILLISECONDS);
            } else if (p.percentile() == 0.99) {
                p99 = p.value(TimeUnit.MILLISECONDS);
            }
        }

        return new LatencyStats(0, snapshot.max(TimeUnit.MILLISECONDS), median, p95, p99);
    }

    String getJedisVersion() {
        // Read version from application's jedis-version.properties
        // This file is filtered by Maven during build to inject the jedis.version property from pom.xml
        try {
            Properties props = new Properties();
            try (InputStream is = getClass().getClassLoader().getResourceAsStream("jedis-version.properties")) {
                if (is != null) {
                    props.load(is);
                    String version = props.getProperty("jedis.version");
                    if (version != null && !version.isEmpty()) {
                        return version;
                    }
                }
            }
        } catch (Exception e) {
            log.error("Could not read Jedis version from jedis-version.properties", e);
        }

        return "unknown";
    }

}
