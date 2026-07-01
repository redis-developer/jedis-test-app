package redis.clients.jedis.test.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Configuration
@ConfigurationProperties(prefix = "runner")
@PropertySource(value = "classpath:${runner.defaults:runner-config-defaults.yaml}", factory = YamlPropertySourceFactory.class)
@PropertySource(value = "file:${runner.config:runner-config.yaml}", factory = YamlPropertySourceFactory.class, ignoreResourceNotFound = true)
public class WorkloadRunnerConfig {

    private RedisConfig redis;

    private TestConfig test;

    private ClientOptionsConfig clientOptions;

    private ClusterClientOptionsConfig clusterClientOptions;

    private MultiDbConfigOptions multiDbConfig;

    private SslConfig ssl;

    public RedisConfig getRedis() {
        return redis;
    }

    public void setRedis(RedisConfig redis) {
        this.redis = redis;
    }

    public TestConfig getTest() {
        return test;
    }

    public void setTest(TestConfig test) {
        this.test = test;
    }

    public ClientOptionsConfig getClientOptions() {
        return clientOptions;
    }

    public void setClientOptions(ClientOptionsConfig clientOptions) {
        this.clientOptions = clientOptions;
    }

    public ClusterClientOptionsConfig getClusterClientOptions() {
        return clusterClientOptions;
    }

    public void setClusterClientOptions(ClusterClientOptionsConfig clusterClientOptions) {
        this.clusterClientOptions = clusterClientOptions;
    }

    public MultiDbConfigOptions getMultiDbConfig() {
        return multiDbConfig;
    }

    public void setMultiDbConfig(MultiDbConfigOptions multiDbConfig) {
        this.multiDbConfig = multiDbConfig;
    }

    public SslConfig getSsl() {
        return ssl;
    }

    public void setSsl(SslConfig ssl) {
        this.ssl = ssl;
    }

    @Override
    public String toString() {
        return "WorkloadRunnerConfig{" + "redis=" + redis + ", test=" + test + ", clientOptions=" + clientOptions
                + ", clusterClientOptions=" + clusterClientOptions + ", multiDbConfig=" + multiDbConfig + ", ssl=" + ssl + '}';
    }

    public static class RedisConfig {

        private String username;

        private String password;

        private boolean verifyPeer;

        private String clientName = "jedis-test-app";

        private List<String> endpoints;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public boolean isVerifyPeer() {
            return verifyPeer;
        }

        public void setVerifyPeer(boolean verifyPeer) {
            this.verifyPeer = verifyPeer;
        }

        public String getClientName() {
            return clientName;
        }

        public void setClientName(String clientName) {
            this.clientName = clientName;
        }

        public List<String> getEndpoints() {
            return endpoints;
        }

        public void setEndpoints(List<String> endpoints) {
            this.endpoints = endpoints;
        }

        @Override
        public String toString() {
            return "RedisConfig{username='" + username + '\'' + ", password='"
                    + Optional.ofNullable(password).map(p -> "*".repeat(p.length())).orElse("") + '\'' + ", verifyPeer="
                    + verifyPeer + ", clientName='" + clientName + '\'' + ", endpoints=" + endpoints + '}';
        }

    }

    public static class TestConfig {

        private String mode;

        private int clients;

        private int connectionsPerClient;

        private int threadsPerConnection;

        private WorkloadConfig workload;

        public String getMode() {
            return mode;
        }

        public void setMode(String mode) {
            this.mode = mode;
        }

        public int getClients() {
            return clients;
        }

        public void setClients(int clients) {
            this.clients = clients;
        }

        public int getConnectionsPerClient() {
            return connectionsPerClient;
        }

        public void setConnectionsPerClient(int connectionsPerClient) {
            this.connectionsPerClient = connectionsPerClient;
        }

        public int getThreadsPerConnection() {
            return threadsPerConnection;
        }

        public void setThreadsPerConnection(int threadsPerConnection) {
            this.threadsPerConnection = threadsPerConnection;
        }

        public WorkloadConfig getWorkload() {
            return workload;
        }

        public void setWorkload(WorkloadConfig workload) {
            this.workload = workload;
        }

        @Override
        public String toString() {
            return "TestConfig{" + "mode='" + mode + '\'' + ", clients=" + clients + ", connectionsPerClient="
                    + connectionsPerClient + ", workload=" + workload + '}';
        }

    }

    public static class WorkloadConfig {

        private String type;

        private Duration maxDuration = Duration.ofSeconds(60);

        private Map<String, String> options;

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public Duration getMaxDuration() {
            return maxDuration;
        }

        public void setMaxDuration(Duration maxDuration) {
            this.maxDuration = maxDuration;
        }

        public Map<String, String> getOptions() {
            return options;
        }

        public void setOptions(Map<String, String> options) {
            this.options = options;
        }

        @Override
        public String toString() {
            return "WorkloadConfig{" + "type='" + type + '\'' + ", maxDuration=" + maxDuration + ", options=" + options + '}';
        }

    }

    public static class ClusterClientOptionsConfig {

        private ClusterTopologyRefreshOptionsConfig topologyRefreshOptions;

        private Boolean validateClusterNodeMembership;

        public ClusterTopologyRefreshOptionsConfig getTopologyRefreshOptions() {
            return topologyRefreshOptions;
        }

        public void setTopologyRefreshOptions(ClusterTopologyRefreshOptionsConfig topologyRefreshOptions) {
            this.topologyRefreshOptions = topologyRefreshOptions;
        }

        public Boolean isValidateClusterNodeMembership() {
            return validateClusterNodeMembership;
        }

        public void setValidateClusterNodeMembership(Boolean validateClusterNodeMembership) {
            this.validateClusterNodeMembership = validateClusterNodeMembership;
        }

        @Override
        public String toString() {
            return "ClusterClientOptionsConfig{" + "topologyRefreshOptions=" + topologyRefreshOptions + '}';
        }

        public static class ClusterTopologyRefreshOptionsConfig {

            private AdaptiveRefreshConfig adaptive;

            public AdaptiveRefreshConfig getAdaptive() {
                return adaptive;
            }

            public void setAdaptive(AdaptiveRefreshConfig adaptive) {
                this.adaptive = adaptive;
            }

            @Override
            public String toString() {
                return "ClusterTopologyRefreshOptionsConfig{" + "adaptive=" + adaptive + '}';
            }

            public static class AdaptiveRefreshConfig {

                private boolean enabled;

                private Set<String> refreshTriggers;

                private Duration triggersTimeout;

                public boolean isEnabled() {
                    return enabled;
                }

                public void setEnabled(boolean enabled) {
                    this.enabled = enabled;
                }

                public Set<String> getRefreshTriggers() {
                    return refreshTriggers;
                }

                public void setRefreshTriggers(Set<String> refreshTriggers) {
                    this.refreshTriggers = refreshTriggers;
                }

                public Duration getTriggersTimeout() {
                    return triggersTimeout;
                }

                public void setTriggersTimeout(Duration triggersTimeout) {
                    this.triggersTimeout = triggersTimeout;
                }

                @Override
                public String toString() {
                    return "AdaptiveRefreshConfig{" + "enabled=" + enabled + ", refreshTriggers='" + refreshTriggers + '\''
                            + ", triggersTimeout=" + triggersTimeout + '}';
                }

            }

        }

    }

    public static class ClientOptionsConfig {

        private Boolean autoReconnect;

        private MaintenanceNotificationsConfig maintenanceNotificationsConfig;

        private Boolean pingBeforeActivate;

        private Integer requestQueueSize;

        private TimeoutOptionsConfig timeoutOptions;

        private SocketOptionsConfig socketOptions;

        private String disconnectedBehavior;

        private ReconnectOptionsConfig reconnectOptions;

        private MetricsOptionsConfig metricsOptions;

        // Jedis: connection pool options
        private PoolOptionsConfig pool;

        public Boolean getAutoReconnect() {
            return autoReconnect;
        }

        public void setAutoReconnect(Boolean autoReconnect) {
            this.autoReconnect = autoReconnect;
        }

        public MaintenanceNotificationsConfig getMaintenanceNotificationsConfig() {
            return maintenanceNotificationsConfig;
        }

        public void setMaintenanceNotificationsConfig(MaintenanceNotificationsConfig maintenanceNotificationsConfig) {
            this.maintenanceNotificationsConfig = maintenanceNotificationsConfig;
        }

        public Boolean getPingBeforeActivate() {
            return pingBeforeActivate;
        }

        public void setPingBeforeActivate(Boolean pingBeforeActivate) {
            this.pingBeforeActivate = pingBeforeActivate;
        }

        public Integer getRequestQueueSize() {
            return requestQueueSize;
        }

        public void setRequestQueueSize(Integer requestQueueSize) {
            this.requestQueueSize = requestQueueSize;
        }

        public TimeoutOptionsConfig getTimeoutOptions() {
            return timeoutOptions;
        }

        public void setTimeoutOptions(TimeoutOptionsConfig timeoutOptions) {
            this.timeoutOptions = timeoutOptions;
        }

        public SocketOptionsConfig getSocketOptions() {
            return socketOptions;
        }

        public void setSocketOptions(SocketOptionsConfig socketOptions) {
            this.socketOptions = socketOptions;
        }

        public String getDisconnectedBehavior() {
            return disconnectedBehavior;
        }

        public void setDisconnectedBehavior(String disconnectedBehavior) {
            this.disconnectedBehavior = disconnectedBehavior;
        }

        public ReconnectOptionsConfig getReconnectOptions() {
            return reconnectOptions;
        }

        public void setReconnectOptions(ReconnectOptionsConfig reconnectOptions) {
            this.reconnectOptions = reconnectOptions;
        }

        public MetricsOptionsConfig getMetricsOptions() {
            return metricsOptions;
        }

        public void setMetricsOptions(MetricsOptionsConfig metricsOptions) {
            this.metricsOptions = metricsOptions;
        }

        public PoolOptionsConfig getPool() {
            return pool;
        }

        public void setPool(PoolOptionsConfig pool) {
            this.pool = pool;
        }

        @Override
        public String toString() {
            return "ClientOptionsConfig{" + "autoReconnect=" + autoReconnect + ", maintenanceNotificationsConfig="
                    + maintenanceNotificationsConfig + ", pingBeforeActivate=" + pingBeforeActivate + ", requestQueueSize="
                    + requestQueueSize + ", timeoutOptions=" + timeoutOptions + ", socketOptions=" + socketOptions
                    + ", disconnectedBehavior='" + disconnectedBehavior + '\'' + ", reconnectOptions=" + reconnectOptions
                    + ", pool=" + pool + '}';
        }

        public static class PoolOptionsConfig {

            private Integer maxTotal;

            private Integer maxIdle;

            private Integer minIdle;

            private Duration maxWait;

            private Boolean blockWhenExhausted;

            private Boolean testWhileIdle;

            private Duration timeBetweenEvictionRuns;

            public Integer getMaxTotal() {
                return maxTotal;
            }

            public void setMaxTotal(Integer maxTotal) {
                this.maxTotal = maxTotal;
            }

            public Integer getMaxIdle() {
                return maxIdle;
            }

            public void setMaxIdle(Integer maxIdle) {
                this.maxIdle = maxIdle;
            }

            public Integer getMinIdle() {
                return minIdle;
            }

            public void setMinIdle(Integer minIdle) {
                this.minIdle = minIdle;
            }

            public Duration getMaxWait() {
                return maxWait;
            }

            public void setMaxWait(Duration maxWait) {
                this.maxWait = maxWait;
            }

            public Boolean getBlockWhenExhausted() {
                return blockWhenExhausted;
            }

            public void setBlockWhenExhausted(Boolean blockWhenExhausted) {
                this.blockWhenExhausted = blockWhenExhausted;
            }

            public Boolean getTestWhileIdle() {
                return testWhileIdle;
            }

            public void setTestWhileIdle(Boolean testWhileIdle) {
                this.testWhileIdle = testWhileIdle;
            }

            public Duration getTimeBetweenEvictionRuns() {
                return timeBetweenEvictionRuns;
            }

            public void setTimeBetweenEvictionRuns(Duration timeBetweenEvictionRuns) {
                this.timeBetweenEvictionRuns = timeBetweenEvictionRuns;
            }

            @Override
            public String toString() {
                return "PoolOptionsConfig{" + "maxTotal=" + maxTotal + ", maxIdle=" + maxIdle + ", minIdle=" + minIdle
                        + ", maxWait=" + maxWait + ", blockWhenExhausted=" + blockWhenExhausted + ", testWhileIdle="
                        + testWhileIdle + ", timeBetweenEvictionRuns=" + timeBetweenEvictionRuns + '}';
            }

        }

    }

    public static class MetricsOptionsConfig {

        private Boolean connectionMonitoring;

        private Boolean commandLatencyMonitoring;

        public Boolean getConnectionMonitoring() {
            return connectionMonitoring;
        }

        public void setConnectionMonitoring(Boolean connectionMonitoring) {
            this.connectionMonitoring = connectionMonitoring;
        }

        public Boolean getCommandLatencyMonitoring() {
            return commandLatencyMonitoring;
        }

        public void setCommandLatencyMonitoring(Boolean commandLatencyMonitoring) {
            this.commandLatencyMonitoring = commandLatencyMonitoring;
        }

    }

    public static class ReconnectOptionsConfig {

        private Duration fixedDelay;

        public Duration getFixedDelay() {
            return fixedDelay;
        }

        public void setFixedDelay(Duration fixedDelay) {
            this.fixedDelay = fixedDelay;
        }

        @Override
        public String toString() {
            return "ReconnectOptionsConfig{" + "fixedDelay=" + fixedDelay + '}';
        }

    }

    public static class TimeoutOptionsConfig {

        private Duration fixedTimeout; // Socket/read timeout

        private Duration blockingSocketTimeout; // Timeout for blocking operations

        private Duration timeoutsRelaxingDuringMaintenance;

        public Duration getFixedTimeout() {
            return fixedTimeout;
        }

        public void setFixedTimeout(Duration fixedTimeout) {
            this.fixedTimeout = fixedTimeout;
        }

        public Duration getBlockingSocketTimeout() {
            return blockingSocketTimeout;
        }

        public void setBlockingSocketTimeout(Duration blockingSocketTimeout) {
            this.blockingSocketTimeout = blockingSocketTimeout;
        }

        public Duration getTimeoutsRelaxingDuringMaintenance() {
            return timeoutsRelaxingDuringMaintenance;
        }

        public void setTimeoutsRelaxingDuringMaintenance(Duration timeoutsRelaxingDuringMaintenance) {
            this.timeoutsRelaxingDuringMaintenance = timeoutsRelaxingDuringMaintenance;
        }

        @Override
        public String toString() {
            return "TimeoutOptionsConfig{" + "fixedTimeout=" + fixedTimeout + ", blockingSocketTimeout=" + blockingSocketTimeout
                    + ", proactiveExpiryRelaxTime=" + timeoutsRelaxingDuringMaintenance + '}';
        }

    }

    public static class SocketOptionsConfig {

        private Duration connectTimeout;

        private TcpUserTimeoutOptionsConfig tcpUserTimeoutOptions;

        private KeepAliveOptionsConfig keepAliveOptions;

        public Duration getConnectTimeout() {
            return connectTimeout;
        }

        public void setConnectTimeout(Duration connectTimeout) {
            this.connectTimeout = connectTimeout;
        }

        public TcpUserTimeoutOptionsConfig getTcpUserTimeoutOptions() {
            return tcpUserTimeoutOptions;
        }

        public void setTcpUserTimeoutOptions(TcpUserTimeoutOptionsConfig tcpUserTimeoutOptions) {
            this.tcpUserTimeoutOptions = tcpUserTimeoutOptions;
        }

        public KeepAliveOptionsConfig getKeepAliveOptions() {
            return keepAliveOptions;
        }

        public void setKeepAliveOptions(KeepAliveOptionsConfig keepAliveOptions) {
            this.keepAliveOptions = keepAliveOptions;
        }

        @Override
        public String toString() {
            return "SocketOptionsConfig{" + "connectTimeout=" + connectTimeout + ", tcpUserTimeoutOptions="
                    + tcpUserTimeoutOptions + ", keepAliveOptions=" + keepAliveOptions + '}';
        }

    }

    public static class TcpUserTimeoutOptionsConfig {

        private Duration tcpUserTimeout;

        private Boolean enabled;

        public Duration getTcpUserTimeout() {
            return tcpUserTimeout;
        }

        public void setTcpUserTimeout(Duration tcpUserTimeout) {
            this.tcpUserTimeout = tcpUserTimeout;
        }

        public Boolean getEnabled() {
            return enabled;
        }

        public void setEnabled(Boolean enabled) {
            this.enabled = enabled;
        }

        @Override
        public String toString() {
            return "TcpUserTimeoutOptionsConfig{" + "tcpUserTimeout=" + tcpUserTimeout + ", enabled=" + enabled + '}';
        }

    }

    public static class KeepAliveOptionsConfig {

        private Duration interval;

        private Duration idle;

        private Integer count;

        public Duration getInterval() {
            return interval;
        }

        public void setInterval(Duration interval) {
            this.interval = interval;
        }

        public Duration getIdle() {
            return idle;
        }

        public void setIdle(Duration idle) {
            this.idle = idle;
        }

        public Integer getCount() {
            return count;
        }

        public void setCount(Integer count) {
            this.count = count;
        }

        @Override
        public String toString() {
            return "KeepAliveOptionsConfig{" + "interval=" + interval + ", idle=" + idle + ", count=" + count + '}';
        }

    }

    public static class MaintenanceNotificationsConfig {

        /** Maintenance notifications mode: matches {@code MaintenanceNotificationsConfig.Mode} (ENABLED, DISABLED, AUTO). */
        private String mode;

        /** MOVING endpoint address type: matches {@code MaintenanceNotificationsConfig.EndpointType}. */
        private String endpointType;

        /** Upper bound on the relaxed-timeout window; null keeps the client default. */
        private Duration relaxedWindowMaxDuration;

        /** Per-command socket timeout (ms) during a relaxation window; null keeps the client default. */
        private Integer relaxedSocketTimeoutMillis;

        /** Blocking-command timeout (ms) during a relaxation window; null keeps the client default. */
        private Integer relaxedBlockingSocketTimeoutMillis;

        public String getMode() {
            return mode;
        }

        public void setMode(String mode) {
            this.mode = mode;
        }

        public String getEndpointType() {
            return endpointType;
        }

        public void setEndpointType(String endpointType) {
            this.endpointType = endpointType;
        }

        public Duration getRelaxedWindowMaxDuration() {
            return relaxedWindowMaxDuration;
        }

        public void setRelaxedWindowMaxDuration(Duration relaxedWindowMaxDuration) {
            this.relaxedWindowMaxDuration = relaxedWindowMaxDuration;
        }

        public Integer getRelaxedSocketTimeoutMillis() {
            return relaxedSocketTimeoutMillis;
        }

        public void setRelaxedSocketTimeoutMillis(Integer relaxedSocketTimeoutMillis) {
            this.relaxedSocketTimeoutMillis = relaxedSocketTimeoutMillis;
        }

        public Integer getRelaxedBlockingSocketTimeoutMillis() {
            return relaxedBlockingSocketTimeoutMillis;
        }

        public void setRelaxedBlockingSocketTimeoutMillis(Integer relaxedBlockingSocketTimeoutMillis) {
            this.relaxedBlockingSocketTimeoutMillis = relaxedBlockingSocketTimeoutMillis;
        }

        @Override
        public String toString() {
            return "MaintenanceNotificationsConfig{mode=" + mode + ", endpointType=" + endpointType
                    + ", relaxedWindowMaxDuration=" + relaxedWindowMaxDuration + ", relaxedSocketTimeoutMillis="
                    + relaxedSocketTimeoutMillis + ", relaxedBlockingSocketTimeoutMillis=" + relaxedBlockingSocketTimeoutMillis
                    + '}';
        }

    }

    /**
     * Configuration for multi-database failover support
     */
    public static class MultiDbConfigOptions {

        private List<DatabaseConfigOptions> databases;

        private CircuitBreakerConfigOptions failureDetector;

        private RetryConfigOptions commandRetry;

        private Boolean failbackSupported;

        private Integer failbackCheckInterval;

        private Integer gracePeriod;

        private Boolean fastFailover;

        private Boolean retryOnFailover;

        public List<DatabaseConfigOptions> getDatabases() {
            return databases;
        }

        public void setDatabases(List<DatabaseConfigOptions> databases) {
            this.databases = databases;
        }

        public CircuitBreakerConfigOptions getFailureDetector() {
            return failureDetector;
        }

        public void setFailureDetector(CircuitBreakerConfigOptions failureDetector) {
            this.failureDetector = failureDetector;
        }

        public RetryConfigOptions getCommandRetry() {
            return commandRetry;
        }

        public void setCommandRetry(RetryConfigOptions commandRetry) {
            this.commandRetry = commandRetry;
        }

        public Boolean getFailbackSupported() {
            return failbackSupported;
        }

        public void setFailbackSupported(Boolean failbackSupported) {
            this.failbackSupported = failbackSupported;
        }

        public Integer getFailbackCheckInterval() {
            return failbackCheckInterval;
        }

        public void setFailbackCheckInterval(Integer failbackCheckInterval) {
            this.failbackCheckInterval = failbackCheckInterval;
        }

        public Integer getGracePeriod() {
            return gracePeriod;
        }

        public void setGracePeriod(Integer gracePeriod) {
            this.gracePeriod = gracePeriod;
        }

        public Boolean getFastFailover() {
            return fastFailover;
        }

        public void setFastFailover(Boolean fastFailover) {
            this.fastFailover = fastFailover;
        }

        public Boolean getRetryOnFailover() {
            return retryOnFailover;
        }

        public void setRetryOnFailover(Boolean retryOnFailover) {
            this.retryOnFailover = retryOnFailover;
        }

        @Override
        public String toString() {
            return "MultiDbConfigOptions{" + "databases=" + databases + ", failureDetector=" + failureDetector
                    + ", commandRetry=" + commandRetry + ", failbackSupported=" + failbackSupported + ", failbackCheckInterval="
                    + failbackCheckInterval + ", gracePeriod=" + gracePeriod + ", fastFailover=" + fastFailover
                    + ", retryOnFailover=" + retryOnFailover + '}';
        }

        public static class DatabaseConfigOptions {

            private String endpoint;

            private Float weight;

            private String healthCheckType; // "ping" or "lagaware"

            private HealthCheckConfigOptions healthCheckConfig;

            private Boolean healthCheckEnabled;

            public String getEndpoint() {
                return endpoint;
            }

            public void setEndpoint(String endpoint) {
                this.endpoint = endpoint;
            }

            public Float getWeight() {
                return weight;
            }

            public void setWeight(Float weight) {
                this.weight = weight;
            }

            public String getHealthCheckType() {
                return healthCheckType;
            }

            public void setHealthCheckType(String healthCheckType) {
                this.healthCheckType = healthCheckType;
            }

            public HealthCheckConfigOptions getHealthCheckConfig() {
                return healthCheckConfig;
            }

            public void setHealthCheckConfig(HealthCheckConfigOptions healthCheckConfig) {
                this.healthCheckConfig = healthCheckConfig;
            }

            public Boolean getHealthCheckEnabled() {
                return healthCheckEnabled;
            }

            public void setHealthCheckEnabled(Boolean healthCheckEnabled) {
                this.healthCheckEnabled = healthCheckEnabled;
            }

            @Override
            public String toString() {
                return "DatabaseConfigOptions{" + "endpoint='" + endpoint + '\'' + ", weight=" + weight + ", healthCheckType='"
                        + healthCheckType + '\'' + ", healthCheckConfig=" + healthCheckConfig + ", healthCheckEnabled="
                        + healthCheckEnabled + '}';
            }

        }

        public static class CircuitBreakerConfigOptions {

            private Integer slidingWindowSize;

            private Integer thresholdMinNumberOfFailures;

            private Float failureRateThreshold;

            public Integer getSlidingWindowSize() {
                return slidingWindowSize;
            }

            public void setSlidingWindowSize(Integer slidingWindowSize) {
                this.slidingWindowSize = slidingWindowSize;
            }

            public Integer getThresholdMinNumberOfFailures() {
                return thresholdMinNumberOfFailures;
            }

            public void setThresholdMinNumberOfFailures(Integer thresholdMinNumberOfFailures) {
                this.thresholdMinNumberOfFailures = thresholdMinNumberOfFailures;
            }

            public Float getFailureRateThreshold() {
                return failureRateThreshold;
            }

            public void setFailureRateThreshold(Float failureRateThreshold) {
                this.failureRateThreshold = failureRateThreshold;
            }

            @Override
            public String toString() {
                return "CircuitBreakerConfigOptions{" + "slidingWindowSize=" + slidingWindowSize
                        + ", thresholdMinNumberOfFailures=" + thresholdMinNumberOfFailures + ", failureRateThreshold="
                        + failureRateThreshold + '}';
            }

        }

        public static class RetryConfigOptions {

            private Integer maxAttempts;

            private Integer waitDuration;

            private Integer exponentialBackoffMultiplier;

            public Integer getMaxAttempts() {
                return maxAttempts;
            }

            public void setMaxAttempts(Integer maxAttempts) {
                this.maxAttempts = maxAttempts;
            }

            public Integer getWaitDuration() {
                return waitDuration;
            }

            public void setWaitDuration(Integer waitDuration) {
                this.waitDuration = waitDuration;
            }

            public Integer getExponentialBackoffMultiplier() {
                return exponentialBackoffMultiplier;
            }

            public void setExponentialBackoffMultiplier(Integer exponentialBackoffMultiplier) {
                this.exponentialBackoffMultiplier = exponentialBackoffMultiplier;
            }

            @Override
            public String toString() {
                return "RetryConfigOptions{" + "maxAttempts=" + maxAttempts + ", waitDuration=" + waitDuration
                        + ", exponentialBackoffMultiplier=" + exponentialBackoffMultiplier + '}';
            }

        }

        public static class HealthCheckConfigOptions {

            private Duration interval;

            private Duration timeout;

            private Integer numProbes;

            private String policy;

            private Duration delayInBetweenProbes;

            // LagAware specific options
            private Long maxLag;

            private String restEndpoint;

            private String restUsername;

            private String restPassword;

            public Duration getInterval() {
                return interval;
            }

            public void setInterval(Duration interval) {
                this.interval = interval;
            }

            public Duration getTimeout() {
                return timeout;
            }

            public void setTimeout(Duration timeout) {
                this.timeout = timeout;
            }

            public Integer getNumProbes() {
                return numProbes;
            }

            public void setNumProbes(Integer numProbes) {
                this.numProbes = numProbes;
            }

            public String getPolicy() {
                return policy;
            }

            public void setPolicy(String policy) {
                this.policy = policy;
            }

            public Duration getDelayInBetweenProbes() {
                return delayInBetweenProbes;
            }

            public void setDelayInBetweenProbes(Duration delayInBetweenProbes) {
                this.delayInBetweenProbes = delayInBetweenProbes;
            }

            public Long getMaxLag() {
                return maxLag;
            }

            public void setMaxLag(Long maxLag) {
                this.maxLag = maxLag;
            }

            public String getRestEndpoint() {
                return restEndpoint;
            }

            public void setRestEndpoint(String restEndpoint) {
                this.restEndpoint = restEndpoint;
            }

            public String getRestUsername() {
                return restUsername;
            }

            public void setRestUsername(String restUsername) {
                this.restUsername = restUsername;
            }

            public String getRestPassword() {
                return restPassword;
            }

            public void setRestPassword(String restPassword) {
                this.restPassword = restPassword;
            }

            @Override
            public String toString() {
                return "HealthCheckConfigOptions{" + "interval=" + interval + ", timeout=" + timeout + ", numProbes="
                        + numProbes + ", policy='" + policy + '\'' + ", delayInBetweenProbes=" + delayInBetweenProbes
                        + ", maxLag=" + maxLag + ", restEndpoint='" + restEndpoint + '\'' + ", restUsername='" + restUsername
                        + '\'' + '}';
            }

        }

    }

    /**
     * SSL/TLS configuration for secure connections
     */
    public static class SslConfig {

        private String truststorePath;

        private String truststorePassword;

        private String truststoreType = "JKS";

        public String getTruststorePath() {
            return truststorePath;
        }

        public void setTruststorePath(String truststorePath) {
            this.truststorePath = truststorePath;
        }

        public String getTruststorePassword() {
            return truststorePassword;
        }

        public void setTruststorePassword(String truststorePassword) {
            this.truststorePassword = truststorePassword;
        }

        public String getTruststoreType() {
            return truststoreType;
        }

        public void setTruststoreType(String truststoreType) {
            this.truststoreType = truststoreType;
        }

        @Override
        public String toString() {
            return "SslConfig{" + "truststorePath='" + truststorePath + '\'' + ", truststorePassword='"
                    + Optional.ofNullable(truststorePassword).map(p -> "*".repeat(p.length())).orElse("") + '\''
                    + ", truststoreType='" + truststoreType + '\'' + '}';
        }

    }

}
