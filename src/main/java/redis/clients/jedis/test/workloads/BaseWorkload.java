package redis.clients.jedis.test.workloads;

import redis.clients.jedis.test.DefaultWorkloadOptions;
import redis.clients.jedis.test.CommonWorkloadOptions;
import redis.clients.jedis.test.generator.KeyGenerator;
import redis.clients.jedis.test.generator.RandomKeyGenerator;
import redis.clients.jedis.test.generator.SequentialKeyGenerator;
import redis.clients.jedis.test.metrics.MetricsReporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

import static redis.clients.jedis.test.DefaultWorkloadOptions.WorkloadOptionsConstants.DEFAULT_KEY_GENERATION_STRATEGY;
import static redis.clients.jedis.test.DefaultWorkloadOptions.WorkloadOptionsConstants.DEFAULT_KEY_PATTERN;
import static redis.clients.jedis.test.DefaultWorkloadOptions.WorkloadOptionsConstants.DEFAULT_KEY_RANGE_MAX;
import static redis.clients.jedis.test.DefaultWorkloadOptions.WorkloadOptionsConstants.DEFAULT_KEY_RANGE_MIN;

public abstract class BaseWorkload {

    public enum Status {
        SUCCESSFUL, COMPLETED_WITH_ERRORS
    }

    private static final Logger log = LoggerFactory.getLogger(BaseWorkload.class);

    protected MetricsReporter metricsReporter;

    protected final CommonWorkloadOptions options;

    protected final KeyGenerator keyGenerator;

    public BaseWorkload() {
        options = DefaultWorkloadOptions.DEFAULT;
        keyGenerator = createKeyGenerator(options);
    }

    public BaseWorkload(CommonWorkloadOptions options) {

        this.options = options;
        this.keyGenerator = createKeyGenerator(options);
    }

    public abstract void run();

    public void metricsReporter(MetricsReporter metricsReporter) {
        this.metricsReporter = metricsReporter;
    }

    public CommonWorkloadOptions options() {
        return options;
    }

    protected void delay(Duration delay) {
        if (Duration.ZERO.equals(delay)) {
            return;
        }

        try {
            Thread.sleep(delay.toMillis());
        } catch (InterruptedException e) {
            log.error("Delay interrupted", e);
        }
    }

    protected KeyGenerator keyGenerator() {
        return keyGenerator;
    }

    private KeyGenerator createKeyGenerator(CommonWorkloadOptions options) {

        String keyGenerationStrategy = options.getString("keyGenerationStrategy", DEFAULT_KEY_GENERATION_STRATEGY);
        String pattern = options.getString("keyPattern", DEFAULT_KEY_PATTERN);
        Integer rangeMin = options.getInteger("keyRangeMin", DEFAULT_KEY_RANGE_MIN);
        Integer rangeMax = options.getInteger("keyRangeMax", DEFAULT_KEY_RANGE_MAX);

        switch (keyGenerationStrategy.toUpperCase()) {
            case "SEQUENTIAL":
                return new SequentialKeyGenerator(pattern, rangeMin, rangeMax);
            case "RANDOM":
                return new RandomKeyGenerator(pattern, rangeMin, rangeMax);
            default:
                throw new IllegalArgumentException("Unknown key generation strategy: " + keyGenerationStrategy);
        }
    }

}
