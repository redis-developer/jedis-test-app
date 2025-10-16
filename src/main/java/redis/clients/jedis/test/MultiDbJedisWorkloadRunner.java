package redis.clients.jedis.test;

import redis.clients.jedis.test.config.WorkloadRunnerConfig;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.WorkloadConfig;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.MultiDbConfigOptions;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.MultiDbConfigOptions.DatabaseConfigOptions;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.MultiDbConfigOptions.CircuitBreakerConfigOptions;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.MultiDbConfigOptions.RetryConfigOptions;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.MultiDbConfigOptions.HealthCheckConfigOptions;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.ClientOptionsConfig.PoolOptionsConfig;
import redis.clients.jedis.test.metrics.MetricsReporter;
import redis.clients.jedis.test.workloads.BaseWorkload;
import redis.clients.jedis.test.workloads.JedisRedisCommandsWorkload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.*;
import redis.clients.jedis.mcf.LagAwareStrategy;
import redis.clients.jedis.util.JedisURIHelper;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;

import java.util.function.Supplier;

import javax.net.ssl.SSLParameters;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Multi-database Jedis workload runner with failover support
 */
public class MultiDbJedisWorkloadRunner implements JedisRunner {

    private static final Logger log = LoggerFactory.getLogger(MultiDbJedisWorkloadRunner.class);

    private final WorkloadRunnerConfig config;

    private final MetricsReporter metricsReporter;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    private final List<MultiDbClient> clients = new ArrayList<>();

    public MultiDbJedisWorkloadRunner(WorkloadRunnerConfig config, MetricsReporter metricsReporter) {
        this.config = Objects.requireNonNull(config);
        this.metricsReporter = Objects.requireNonNull(metricsReporter);
    }

    public void run() {
        for (int i = 0; i < config.getTest().getClients(); i++) {
            MultiDbClient client = createMultiDbClient(config);
            clients.add(client);
        }

        metricsReporter.recordStartTime();
        try {
            CompletableFuture<Void> all = executeWorkloads(clients);
            all.whenComplete((v, t) -> metricsReporter.recordEndTime())
                    .thenRun(() -> log.info("All MultiDb Jedis tasks completed. Exiting..."));
            // Wait for all workloads to complete
            all.join();
        } finally {
            executor.shutdown();
        }
    }

    private CompletableFuture<Void> executeWorkloads(List<MultiDbClient> clients) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        WorkloadConfig workloadConfig = config.getTest().getWorkload();

        for (MultiDbClient conn : clients) {
            for (int j = 0; j < config.getTest().getThreadsPerConnection(); j++) {
                BaseWorkload workload = createWorkload(conn, workloadConfig);
                workload.metricsReporter(metricsReporter);
                futures.add(submit(workload, workloadConfig));
            }
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    private BaseWorkload createWorkload(UnifiedJedis conn, WorkloadConfig config) {
        CommonWorkloadOptions options = DefaultWorkloadOptions.create(config.getOptions());
        return switch (config.getType()) {
            case "redis_commands" -> new JedisRedisCommandsWorkload(conn, options);
            default -> throw new IllegalArgumentException(
                    "Invalid workload specified for Jedis multidb mode: " + config.getType());
        };
    }

    private CompletableFuture<ContinuousWorkload> submit(BaseWorkload task, WorkloadConfig config) {
        ContinuousWorkload cw = new ContinuousWorkload(task, config);
        return CompletableFuture.runAsync(cw::run, executor).thenApply(v -> cw);
    }

    private MultiDbClient createMultiDbClient(WorkloadRunnerConfig c) {
        MultiDbConfigOptions multiDbConfigOptions = c.getMultiDbConfig();
        if (multiDbConfigOptions == null) {
            throw new IllegalArgumentException("runner.multiDbConfig must be provided for multidb mode");
        }

        if (multiDbConfigOptions.getDatabases() == null || multiDbConfigOptions.getDatabases().isEmpty()) {
            throw new IllegalArgumentException("runner.multiDbConfig.databases must be provided and non-empty");
        }

        log.info("Creating MultiDbClient with {} database(s)", multiDbConfigOptions.getDatabases().size());

        // Build MultiDbConfig
        MultiDbConfig.Builder multiConfigBuilder = MultiDbConfig.builder();

        // Add databases
        for (DatabaseConfigOptions dbOpts : multiDbConfigOptions.getDatabases()) {
            MultiDbConfig.DatabaseConfig dbConfig = buildDatabaseConfig(dbOpts, c);
            multiConfigBuilder.database(dbConfig);
            log.info("Added database: {} with weight {}", dbOpts.getEndpoint(), dbOpts.getWeight());
        }

        // Configure circuit breaker (failure detector)
        if (multiDbConfigOptions.getFailureDetector() != null) {
            CircuitBreakerConfigOptions cbOpts = multiDbConfigOptions.getFailureDetector();
            MultiDbConfig.CircuitBreakerConfig.Builder cbBuilder = MultiDbConfig.CircuitBreakerConfig.builder();

            if (cbOpts.getSlidingWindowSize() != null) {
                cbBuilder.slidingWindowSize(cbOpts.getSlidingWindowSize());
            }
            if (cbOpts.getThresholdMinNumberOfFailures() != null) {
                cbBuilder.minNumOfFailures(cbOpts.getThresholdMinNumberOfFailures());
            }
            if (cbOpts.getFailureRateThreshold() != null) {
                cbBuilder.failureRateThreshold(cbOpts.getFailureRateThreshold());
            }

            multiConfigBuilder.failureDetector(cbBuilder.build());
            log.info("Configured circuit breaker: slidingWindowSize={}, minFailures={}, failureRateThreshold={}",
                    cbOpts.getSlidingWindowSize(), cbOpts.getThresholdMinNumberOfFailures(), cbOpts.getFailureRateThreshold());
        }

        // Configure retry
        if (multiDbConfigOptions.getCommandRetry() != null) {
            RetryConfigOptions retryOpts = multiDbConfigOptions.getCommandRetry();
            MultiDbConfig.RetryConfig.Builder retryBuilder = MultiDbConfig.RetryConfig.builder();

            if (retryOpts.getMaxAttempts() != null) {
                retryBuilder.maxAttempts(retryOpts.getMaxAttempts());
            }
            if (retryOpts.getWaitDuration() != null) {
                retryBuilder.waitDuration(retryOpts.getWaitDuration());
            }
            if (retryOpts.getExponentialBackoffMultiplier() != null) {
                retryBuilder.exponentialBackoffMultiplier(retryOpts.getExponentialBackoffMultiplier());
            }

            multiConfigBuilder.commandRetry(retryBuilder.build());
            log.info("Configured retry: maxAttempts={}, waitDuration={}, backoffMultiplier={}", retryOpts.getMaxAttempts(),
                    retryOpts.getWaitDuration(), retryOpts.getExponentialBackoffMultiplier());
        }

        // Configure failback
        if (multiDbConfigOptions.getFailbackSupported() != null) {
            multiConfigBuilder.failbackSupported(multiDbConfigOptions.getFailbackSupported());
        }
        if (multiDbConfigOptions.getFailbackCheckInterval() != null) {
            multiConfigBuilder.failbackCheckInterval(multiDbConfigOptions.getFailbackCheckInterval());
        }
        if (multiDbConfigOptions.getGracePeriod() != null) {
            multiConfigBuilder.gracePeriod(multiDbConfigOptions.getGracePeriod());
        }
        if (multiDbConfigOptions.getFastFailover() != null) {
            multiConfigBuilder.fastFailover(multiDbConfigOptions.getFastFailover());
        }
        if (multiDbConfigOptions.getRetryOnFailover() != null) {
            multiConfigBuilder.retryOnFailover(multiDbConfigOptions.getRetryOnFailover());
        }

        // Build and create client
        MultiDbConfig multiConfig = multiConfigBuilder.build();
        MultiDbClient client = MultiDbClient.builder().multiDbConfig(multiConfig)
                .databaseSwitchListener(
                        event -> log.info("Database switched to: {} (reason: {})", event.getEndpoint(), event.getReason()))
                .build();

        log.info("MultiDbClient created successfully");
        return client;
    }

    private MultiDbConfig.DatabaseConfig buildDatabaseConfig(DatabaseConfigOptions dbOpts, WorkloadRunnerConfig c) {
        if (dbOpts.getEndpoint() == null || dbOpts.getEndpoint().isBlank()) {
            throw new IllegalArgumentException("Database endpoint must be provided");
        }

        URI endpointUri = URI.create(dbOpts.getEndpoint());
        HostAndPort hostAndPort = JedisURIHelper.getHostAndPort(endpointUri);

        // Build JedisClientConfig
        boolean sslEnabled = JedisURIHelper.isRedisSSLScheme(endpointUri);
        DefaultJedisClientConfig.Builder cfg = DefaultJedisClientConfig.builder().user(JedisURIHelper.getUser(endpointUri))
                .password(JedisURIHelper.getPassword(endpointUri)).database(JedisURIHelper.getDBIndex(endpointUri))
                .protocol(JedisURIHelper.getRedisProtocol(endpointUri)).ssl(sslEnabled);

        // Username/password from config take precedence
        WorkloadRunnerConfig.RedisConfig rc = c.getRedis();
        if (rc != null) {
            if (rc.getUsername() != null) {
                cfg.user(rc.getUsername());
            }
            if (rc.getPassword() != null) {
                cfg.password(rc.getPassword());
            }
        }

        // Timeouts from clientOptions
        WorkloadRunnerConfig.ClientOptionsConfig co = c.getClientOptions();
        Duration socketTimeout = null;
        Duration blockingSocketTimeout = null;
        Duration connectTimeout = null;
        if (co != null) {
            if (co.getTimeoutOptions() != null) {
                socketTimeout = co.getTimeoutOptions().getFixedTimeout();
                blockingSocketTimeout = co.getTimeoutOptions().getBlockingSocketTimeout();
            }
            if (co.getSocketOptions() != null) {
                connectTimeout = co.getSocketOptions().getConnectTimeout();
            }
        }

        // Fallbacks
        if (socketTimeout == null) {
            socketTimeout = Duration.ofMillis(2000);
        }
        if (connectTimeout == null) {
            connectTimeout = Duration.ofMillis(2000);
        }

        if (socketTimeout != null) {
            cfg.socketTimeoutMillis(Math.toIntExact(socketTimeout.toMillis()));
        }
        if (blockingSocketTimeout != null) {
            cfg.blockingSocketTimeoutMillis(Math.toIntExact(blockingSocketTimeout.toMillis()));
        }
        if (connectTimeout != null) {
            cfg.connectionTimeoutMillis(Math.toIntExact(connectTimeout.toMillis()));
        }

        // SSL peer verification
        if (sslEnabled && rc != null) {
            SSLParameters sslParams = new SSLParameters();
            sslParams.setEndpointIdentificationAlgorithm(rc.isVerifyPeer() ? "HTTPS" : null);
            cfg.sslParameters(sslParams);
        }

        JedisClientConfig clientCfg = cfg.build();

        // Build DatabaseConfig
        MultiDbConfig.DatabaseConfig.Builder dbBuilder = MultiDbConfig.DatabaseConfig.builder(hostAndPort, clientCfg);

        // Weight
        if (dbOpts.getWeight() != null) {
            dbBuilder.weight(dbOpts.getWeight());
        }

        // Connection pool config - use global clientOptions pool configuration
        if (co != null && co.getPool() != null) {
            GenericObjectPoolConfig<Connection> poolCfg = buildPoolConfig(co.getPool(), c);
            dbBuilder.connectionPoolConfig(poolCfg);
        }

        // Health check enabled/disabled
        if (dbOpts.getHealthCheckEnabled() != null) {
            dbBuilder.healthCheckEnabled(dbOpts.getHealthCheckEnabled());
        }

        // Health check strategy (ping or lagaware)
        String healthCheckType = dbOpts.getHealthCheckType();
        if ("lagaware".equalsIgnoreCase(healthCheckType)) {
            log.info("Configuring LagAware health check strategy for {}", dbOpts.getEndpoint());
            MultiDbConfig.StrategySupplier lagAwareStrategy = createLagAwareStrategy(dbOpts, hostAndPort);
            if (lagAwareStrategy != null) {
                dbBuilder.healthCheckStrategySupplier(lagAwareStrategy);
                log.info("LagAware health check strategy configured successfully");
            } else {
                log.warn("Failed to configure LagAware strategy, falling back to default ping strategy");
            }
        } else if ("ping".equalsIgnoreCase(healthCheckType)) {
            log.info("Using default ping health check strategy for {}", dbOpts.getEndpoint());
            // Default ping strategy is used automatically, no need to configure
        } else if (healthCheckType != null) {
            log.warn("Unknown health check type '{}', using default ping strategy", healthCheckType);
        }

        return dbBuilder.build();
    }

    /**
     * Create LagAware health check strategy for Redis Enterprise Active-Active deployments.
     *
     * This strategy uses the Redis Enterprise REST API to monitor replication lag and determine database health based on lag
     * thresholds.
     */
    private MultiDbConfig.StrategySupplier createLagAwareStrategy(DatabaseConfigOptions dbOpts, HostAndPort dbHostPort) {
        try {
            // Get lagaware configuration from database options or health check config
            HealthCheckConfigOptions healthCheckConfig = dbOpts.getHealthCheckConfig();

            String restEndpoint = null;
            String restUsername = null;
            String restPassword = null;

            if (healthCheckConfig != null) {
                if (healthCheckConfig.getRestEndpoint() != null) {
                    restEndpoint = healthCheckConfig.getRestEndpoint();
                }
                if (healthCheckConfig.getRestUsername() != null) {
                    restUsername = healthCheckConfig.getRestUsername();
                }
                if (healthCheckConfig.getRestPassword() != null) {
                    restPassword = healthCheckConfig.getRestPassword();
                }
            }

            // Validate required configuration
            if (restEndpoint == null || restEndpoint.isBlank()) {
                log.error("LagAware strategy requires restEndpoint to be configured");
                return null;
            }

            if (restUsername == null || restPassword == null) {
                log.warn("LagAware strategy: REST API credentials not provided, authentication may fail");
            }

            // Parse REST endpoint to get host and port
            URI restUri = URI.create(restEndpoint);
            HostAndPort restHostPort = new HostAndPort(restUri.getHost(), restUri.getPort() > 0 ? restUri.getPort() : 9443);

            log.info("LagAware strategy configuration: restEndpoint={}", restEndpoint);

            // Create credentials supplier
            final String finalUsername = restUsername;
            final String finalPassword = restPassword;
            Supplier<RedisCredentials> credentialsSupplier = () -> new DefaultRedisCredentials(finalUsername, finalPassword);

            // Build LagAware configuration
            var lagConfigBuilder = LagAwareStrategy.Config.builder(restHostPort, credentialsSupplier);

            // Apply health check configuration options
            if (healthCheckConfig.getInterval() != null) {
                lagConfigBuilder.interval(Math.toIntExact(healthCheckConfig.getInterval().toMillis()));
                log.debug("LagAware: interval={}", healthCheckConfig.getInterval());
            }
            if (healthCheckConfig.getTimeout() != null) {
                lagConfigBuilder.timeout(Math.toIntExact(healthCheckConfig.getTimeout().toMillis()));
                log.debug("LagAware: timeout={}", healthCheckConfig.getTimeout());
            }
            if (healthCheckConfig.getNumProbes() != null) {
                lagConfigBuilder.numProbes(healthCheckConfig.getNumProbes());
                log.debug("LagAware: numProbes={}", healthCheckConfig.getNumProbes());
            }
            if (healthCheckConfig.getDelayInBetweenProbes() != null) {
                lagConfigBuilder.delayInBetweenProbes(Math.toIntExact(healthCheckConfig.getDelayInBetweenProbes().toMillis()));
                log.debug("LagAware: delayInBetweenProbes={}", healthCheckConfig.getDelayInBetweenProbes());

            }

            // Configure SSL options for REST API calls
            // Note: JVM-wide truststore is configured by SslConfigurationInitializer at application startup
            lagConfigBuilder.sslOptions(SslOptions.builder().sslVerifyMode(SslVerifyMode.CA).build());

            LagAwareStrategy.Config lagConfig = lagConfigBuilder.build();

            // Return strategy supplier
            return (hostAndPort, jedisClientConfig) -> new LagAwareStrategy(lagConfig);

        } catch (Exception e) {
            log.error("Failed to create LagAware health check strategy", e);
            return null;
        }
    }

    private GenericObjectPoolConfig<Connection> buildPoolConfig(PoolOptionsConfig pc, WorkloadRunnerConfig c) {
        GenericObjectPoolConfig<Connection> poolCfg = new GenericObjectPoolConfig<>();

        WorkloadRunnerConfig.TestConfig tc = c.getTest();
        int poolSize = Math.max(1, tc.getConnectionsPerClient());

        poolCfg.setMaxTotal(pc.getMaxTotal() != null ? pc.getMaxTotal() : poolSize);
        poolCfg.setMaxIdle(pc.getMaxIdle() != null ? pc.getMaxIdle() : poolSize);
        poolCfg.setMinIdle(pc.getMinIdle() != null ? pc.getMinIdle() : Math.min(1, poolSize));
        poolCfg.setBlockWhenExhausted(pc.getBlockWhenExhausted() != null ? pc.getBlockWhenExhausted() : true);
        poolCfg.setMaxWait(pc.getMaxWait() != null ? pc.getMaxWait() : Duration.ofSeconds(1));
        poolCfg.setTestWhileIdle(pc.getTestWhileIdle() != null ? pc.getTestWhileIdle() : true);
        poolCfg.setTimeBetweenEvictionRuns(
                pc.getTimeBetweenEvictionRuns() != null ? pc.getTimeBetweenEvictionRuns() : Duration.ofSeconds(1));

        return poolCfg;
    }

    @Override
    public void close() {
        log.info("MultiDbJedisWorkloadRunner stopping...");
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
        }
        for (MultiDbClient c : clients) {
            try {
                c.close();
            } catch (Exception ignore) {
            }
        }
        log.info("MultiDbJedisWorkloadRunner stopped.");
    }

}
