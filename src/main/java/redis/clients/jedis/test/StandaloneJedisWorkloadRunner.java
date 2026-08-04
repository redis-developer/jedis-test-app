package redis.clients.jedis.test;

import redis.clients.jedis.test.config.WorkloadRunnerConfig;
import redis.clients.jedis.test.config.WorkloadRunnerConfig.WorkloadConfig;
import redis.clients.jedis.test.metrics.MetricsReporter;
import redis.clients.jedis.test.workloads.BaseWorkload;
import redis.clients.jedis.test.workloads.JedisRedisCommandsWorkload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.MaintenanceNotificationsConfig;
import redis.clients.jedis.UnifiedJedis;
import redis.clients.jedis.JedisClientConfig;
import redis.clients.jedis.RedisClient;
import redis.clients.jedis.Connection;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import redis.clients.jedis.util.JedisURIHelper;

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
 * Standalone Jedis workload runner that mirrors the scheduling/execution behavior of the Lettuce runner.
 */
public class StandaloneJedisWorkloadRunner implements JedisRunner {

    private static final Logger log = LoggerFactory.getLogger(StandaloneJedisWorkloadRunner.class);

    private final WorkloadRunnerConfig config;

    private final MetricsReporter metricsReporter;

    private final ExecutorService executor = Executors.newCachedThreadPool();

    private final List<URI> configuredEndpoints = new ArrayList<>();

    private final List<UnifiedJedis> clients = new ArrayList<>();

    public StandaloneJedisWorkloadRunner(WorkloadRunnerConfig config, MetricsReporter metricsReporter) {
        this.config = Objects.requireNonNull(config);
        this.metricsReporter = Objects.requireNonNull(metricsReporter);
        // Pre-parse endpoints from configuration if provided
        WorkloadRunnerConfig.RedisConfig rcInit = this.config.getRedis();
        if (rcInit.getEndpoints() != null && !rcInit.getEndpoints().isEmpty()) {
            for (String ep : rcInit.getEndpoints()) {
                if (ep == null || ep.isBlank())
                    continue;
                try {
                    configuredEndpoints.add(URI.create(ep));
                } catch (Exception e) {
                    log.warn("Invalid endpoint URI '{}'. Skipping.", ep, e);
                }
            }
            if (configuredEndpoints.isEmpty()) {
                log.warn("No valid endpoints parsed from configuration; will fallback to host/port.");
            } else {
                log.info("Parsed {} endpoint(s) from configuration: {}", configuredEndpoints.size(), configuredEndpoints);
            }
        }

    }

    public void run() {
        for (int i = 0; i < config.getTest().getClients(); i++) {
            UnifiedJedis uj = createClient(config);
            clients.add(uj);
        }

        metricsReporter.recordStartTime();
        try {
            CompletableFuture<Void> all = executeWorkloads(clients);
            all.whenComplete((v, t) -> metricsReporter.recordEndTime())
                    .thenRun(() -> log.info("All Jedis tasks completed. Exiting..."));
            // Wait for all workloads to complete
            all.join();
        } finally {
            executor.shutdown();
        }
    }

    private CompletableFuture<Void> executeWorkloads(List<UnifiedJedis> clients) {
        List<CompletableFuture<?>> futures = new ArrayList<>();
        WorkloadConfig workloadConfig = config.getTest().getWorkload();

        for (UnifiedJedis client : clients) {
            for (int j = 0; j < config.getTest().getThreadsPerConnection(); j++) {
                BaseWorkload workload = createWorkload(client, workloadConfig);
                workload.metricsReporter(metricsReporter);
                futures.add(submit(workload, workloadConfig));
            }
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    private BaseWorkload createWorkload(UnifiedJedis client, WorkloadConfig config) {
        CommonWorkloadOptions options = DefaultWorkloadOptions.create(config.getOptions());
        return switch (config.getType()) {
            case "redis_commands" -> new JedisRedisCommandsWorkload(client, options);
            default -> throw new IllegalArgumentException(
                    "Invalid workload specified for Jedis standalone mode: " + config.getType());
        };
    }

    // no-op helper retained for compatibility

    private CompletableFuture<ContinuousWorkload> submit(BaseWorkload task, WorkloadConfig config) {
        ContinuousWorkload cw = new ContinuousWorkload(task, config);
        return CompletableFuture.runAsync(cw::run, executor).thenApply(v -> cw);
    }

    private UnifiedJedis createClient(WorkloadRunnerConfig c) {
        WorkloadRunnerConfig.RedisConfig rc = c.getRedis();

        if (configuredEndpoints.isEmpty()) {
            throw new IllegalArgumentException(
                    "runner.redis.endpoints must be provided and non-empty. Example: endpoints: [redis://host1:6379, redis://host2:6379]");
        }

        URI target = configuredEndpoints.get(0);
        log.info("Creating Jedis client for endpoint {} ", target);

        boolean sslEnabled = JedisURIHelper.isRedisSSLScheme(target);
        DefaultJedisClientConfig.Builder cfg = DefaultJedisClientConfig.builder().user(JedisURIHelper.getUser(target))
                .password(JedisURIHelper.getPassword(target)).database(JedisURIHelper.getDBIndex(target))
                .protocol(JedisURIHelper.getRedisProtocol(target)).ssl(sslEnabled);

        // Username/password from config take precedence over those in the endpoint URI
        if (rc.getUsername() != null) {
            cfg.user(rc.getUsername());
        }
        if (rc.getPassword() != null) {
            cfg.password(rc.getPassword());
        }

        WorkloadRunnerConfig.ClientOptionsConfig co = c.getClientOptions();

        // Timeouts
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
        if (sslEnabled) {
            SSLParameters sslParams = new SSLParameters();
            sslParams.setEndpointIdentificationAlgorithm(rc.isVerifyPeer() ? "HTTPS" : null);
            cfg.sslParameters(sslParams);
        }

        JedisClientConfig clientCfg = cfg.build();

        // Pool configuration (defaults based on connectionsPerClient, can be overridden via clientOptions.pool)
        WorkloadRunnerConfig.TestConfig tc = c.getTest();
        int poolSize = Math.max(1, tc.getConnectionsPerClient());
        GenericObjectPoolConfig<Connection> poolCfg = new GenericObjectPoolConfig<>();

        WorkloadRunnerConfig.ClientOptionsConfig.PoolOptionsConfig pc = co != null ? co.getPool() : null;
        if (pc != null) {
            poolCfg.setMaxTotal(poolSize);
            poolCfg.setMaxIdle(pc.getMaxIdle() != null ? pc.getMaxIdle() : poolSize);
            poolCfg.setMinIdle(pc.getMinIdle() != null ? pc.getMinIdle() : Math.min(1, poolSize));
            poolCfg.setBlockWhenExhausted(pc.getBlockWhenExhausted() != null ? pc.getBlockWhenExhausted() : true);
            poolCfg.setMaxWait(pc.getMaxWait() != null ? pc.getMaxWait() : Duration.ofSeconds(1));
            poolCfg.setTestWhileIdle(pc.getTestWhileIdle() != null ? pc.getTestWhileIdle() : true);
            poolCfg.setTimeBetweenEvictionRuns(
                    pc.getTimeBetweenEvictionRuns() != null ? pc.getTimeBetweenEvictionRuns() : Duration.ofSeconds(1));
        } else {
            poolCfg.setMaxTotal(poolSize);
            poolCfg.setMaxIdle(poolSize);
            poolCfg.setMinIdle(Math.min(1, poolSize));
            poolCfg.setBlockWhenExhausted(true);
            poolCfg.setMaxWait(Duration.ofSeconds(3));
            poolCfg.setTestWhileIdle(true);
            poolCfg.setTimeBetweenEvictionRuns(Duration.ofSeconds(10));
        }

        // Use the JedisPooled builder pattern
        RedisClient.Builder clientBuilder = RedisClient.builder();

        clientBuilder.hostAndPort(JedisURIHelper.getHostAndPort(target)).clientConfig(clientCfg).poolConfig(poolCfg);

        if (co != null && co.getMaintenanceNotificationsConfig() != null) {
            clientBuilder.maintenanceNotifications(toMaintenanceNotificationsConfig(co.getMaintenanceNotificationsConfig()));
        }

        RedisClient client = clientBuilder.build();
        try {
            client.getPool().preparePool();
        } catch (Exception e) {
            throw new RuntimeException("Failed to prepare pool", e);
        }
        return client;
    }

    /**
     * Converts the runner's YAML-backed maintenance settings into the Jedis client configuration. The {@code mode} and
     * {@code endpointType} strings must match {@link MaintenanceNotificationsConfig.Mode} and
     * {@link MaintenanceNotificationsConfig.EndpointType} constant names; unset values keep the builder defaults.
     */
    private static MaintenanceNotificationsConfig toMaintenanceNotificationsConfig(
            WorkloadRunnerConfig.MaintenanceNotificationsConfig src) {
        MaintenanceNotificationsConfig.Builder builder = MaintenanceNotificationsConfig.builder();
        if (src.getMode() != null) {
            builder.mode(MaintenanceNotificationsConfig.Mode.valueOf(src.getMode()));
        }
        if (src.getEndpointType() != null) {
            builder.endpointType(MaintenanceNotificationsConfig.EndpointType.valueOf(src.getEndpointType()));
        }
        if (src.getRelaxedWindowMaxDuration() != null) {
            builder.relaxedWindowMaxDuration(src.getRelaxedWindowMaxDuration());
        }
        if (src.getRelaxedSocketTimeoutMillis() != null) {
            builder.relaxedTimeout(src.getRelaxedSocketTimeoutMillis());
        }
        if (src.getRelaxedBlockingSocketTimeoutMillis() != null) {
            builder.relaxedBlockingTimeout(src.getRelaxedBlockingSocketTimeoutMillis());
        }
        return builder.build();
    }

    @Override
    public void close() {
        log.info("JedisWorkloadRunner stopping...");
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
        }
        for (UnifiedJedis c : clients) {
            try {
                c.close();
            } catch (Exception ignore) {
            }
        }
        log.info("JedisWorkloadRunner stopped.");
    }

}
