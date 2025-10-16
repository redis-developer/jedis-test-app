package redis.clients.jedis.test;

import redis.clients.jedis.test.config.WorkloadRunnerConfig;
import redis.clients.jedis.test.metrics.MetricsReporter;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;

@Component
public class JedisWorkloadRunner {

    private static final Logger log = LoggerFactory.getLogger(JedisWorkloadRunner.class);

    private final MetricsReporter metricsReporter;

    private final WorkloadRunnerConfig config;

    private JedisRunner runner;

    public JedisWorkloadRunner(MetricsReporter metricsReporter, WorkloadRunnerConfig config) {
        this.metricsReporter = metricsReporter;
        this.config = config;

        // Initialize SSL configuration at startup
        initializeSslConfiguration();
    }

    /**
     * Initialize SSL/TLS configuration for the application.
     *
     * This method configures JVM-wide SSL truststore properties based on the runner configuration. The truststore is used for
     * all SSL/TLS connections made by the application, including: - Redis connections over SSL/TLS - LagAware health check REST
     * API calls - Any other HTTPS connections
     */
    private void initializeSslConfiguration() {
        WorkloadRunnerConfig.SslConfig sslConfig = config.getSsl();

        if (sslConfig == null || sslConfig.getTruststorePath() == null) {
            log.debug("No SSL truststore configuration provided, using JVM defaults");
            return;
        }

        String truststorePath = sslConfig.getTruststorePath();
        String truststorePassword = sslConfig.getTruststorePassword();
        String truststoreType = sslConfig.getTruststoreType() != null ? sslConfig.getTruststoreType() : "JKS";

        File truststoreFile = new File(truststorePath);
        if (!truststoreFile.exists()) {
            log.warn("SSL truststore file not found at: {}", truststoreFile.getAbsolutePath());
            log.warn("SSL connections may fail if server certificates cannot be verified");
            return;
        }

        if (!truststoreFile.canRead()) {
            log.warn("SSL truststore file is not readable at: {}", truststoreFile.getAbsolutePath());
            log.warn("SSL connections may fail if server certificates cannot be verified");
            return;
        }

        log.info("Configuring JVM-wide SSL truststore");
        log.info("  Truststore path: {}", truststoreFile.getAbsolutePath());
        log.info("  Truststore type: {}", truststoreType);

        // Set JVM-wide SSL truststore properties
        // These properties are used by:
        // - HttpsURLConnection (used by LagAware REST API calls)
        // - SSLContext.getDefault() (used by various SSL/TLS clients)
        System.setProperty("javax.net.ssl.trustStore", truststoreFile.getAbsolutePath());
        if (truststorePassword != null) {
            System.setProperty("javax.net.ssl.trustStorePassword", truststorePassword);
        }
        System.setProperty("javax.net.ssl.trustStoreType", truststoreType);

        log.info("JVM-wide SSL truststore configured successfully");
    }

    public void run() {
        switch (config.getTest().getMode().toUpperCase()) {
            case "STANDALONE" -> {
                runner = new StandaloneJedisWorkloadRunner(config, metricsReporter);
                log.info("Running standalone workload (Jedis/UnifiedJedis)");
            }
            case "MULTIDB" -> {
                runner = new MultiDbJedisWorkloadRunner(config, metricsReporter);
                log.info("Running multi-database workload with failover support (MultiDbClient)");
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported mode for Jedis app: " + config.getTest().getMode() + ". Supported modes: STANDALONE, MULTIDB");
        }
        runner.run();
    }

    @PreDestroy
    private void shutdown() {
        log.info("Shutting down (Jedis app)...");
        if (runner != null) {
            try {
                runner.close();
            } catch (Exception e) {
                log.warn("Error closing Jedis runner", e);
            }
        }
    }

}
