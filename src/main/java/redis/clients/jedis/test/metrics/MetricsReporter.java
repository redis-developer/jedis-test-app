package redis.clients.jedis.test.metrics;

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

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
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

    @Value("${runner.test.workload.type}")
    private String workloadType;

    private final Map<CommandKey, Timer> commandLatencyTimers = new ConcurrentHashMap<>();

    private final Timer commandLatencyTotalTimer;

    private final Map<String, Counter> commandErrorCounters = new ConcurrentHashMap<>();

    private final Map<CommandKey, Counter> commandTotalCounter = new ConcurrentHashMap<>();

    private final Counter commandErrorTotalCounter;

    private volatile Instant testRunStart;

    private volatile Instant testRunEnd;

    public MetricsReporter(MeterRegistry meterRegistry, SimpleMeterRegistry simpleMeterRegistry) {
        this.meterRegistry = meterRegistry;
        this.simpleMeterRegistry = simpleMeterRegistry;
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

}
