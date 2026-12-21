package ru.ifmo.is.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import org.apache.commons.dbcp2.BasicDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.logging.Logger;

@ApplicationScoped
public class DbcpDataSourceProvider {

    private static final Logger LOG = Logger.getLogger(DbcpDataSourceProvider.class.getName());

    private BasicDataSource dataSource;

    @PostConstruct
    void init() {
        String host = AppConfig.get("db.host", "PG_HOST", "pg");
        String port = AppConfig.get("db.port", "PG_PORT", "5432");
        String dbName = AppConfig.get("db.name", "PG_DB", "studs");
        String user = AppConfig.get("db.user", "PG_USER", "s467205");
        String pass = AppConfig.get("db.password", "PG_PASS", "");

        BasicDataSource ds = new BasicDataSource();
        ds.setDriverClassName("org.postgresql.Driver");
        ds.setUrl("jdbc:postgresql://" + host + ":" + port + "/" + dbName);
        ds.setUsername(user);
        ds.setPassword(pass);

        ds.setInitialSize(AppConfig.getInt("dbcp.initialSize", "DBCP_INITIAL_SIZE", 5));
        ds.setMaxTotal(AppConfig.getInt("dbcp.maxTotal", "DBCP_MAX_TOTAL", 20));
        ds.setMaxIdle(AppConfig.getInt("dbcp.maxIdle", "DBCP_MAX_IDLE", 10));
        ds.setMinIdle(AppConfig.getInt("dbcp.minIdle", "DBCP_MIN_IDLE", 2));
        ds.setMaxWait(Duration.ofMillis(AppConfig.getLong("dbcp.maxWaitMs", "DBCP_MAX_WAIT_MS", 10000)));
        ds.setValidationQuery(AppConfig.get("dbcp.validationQuery", "DBCP_VALIDATION_QUERY", "SELECT 1"));
        ds.setTestOnBorrow(AppConfig.getBool("dbcp.testOnBorrow", "DBCP_TEST_ON_BORROW", true));
        ds.setTestWhileIdle(AppConfig.getBool("dbcp.testWhileIdle", "DBCP_TEST_WHILE_IDLE", true));
        ds.setDurationBetweenEvictionRuns(
                Duration.ofMillis(AppConfig.getLong("dbcp.timeBetweenEvictionRunsMs", "DBCP_EVICTION_RUNS_MS", 30000)));
        ds.setMinEvictableIdle(
                Duration.ofMillis(AppConfig.getLong("dbcp.minEvictableIdleTimeMs", "DBCP_MIN_EVICTABLE_IDLE_MS", 300000)));
        ds.setRemoveAbandonedOnBorrow(
                AppConfig.getBool("dbcp.removeAbandonedOnBorrow", "DBCP_REMOVE_ABANDONED", true));
        ds.setRemoveAbandonedTimeout(
                Duration.ofSeconds(AppConfig.getLong("dbcp.removeAbandonedTimeoutSec", "DBCP_ABANDONED_TIMEOUT_SEC", 60)));
        ds.setPoolPreparedStatements(
                AppConfig.getBool("dbcp.poolPreparedStatements", "DBCP_POOL_PS", true));
        ds.setMaxOpenPreparedStatements(
                AppConfig.getInt("dbcp.maxOpenPreparedStatements", "DBCP_MAX_OPEN_PS", 50));
        ds.setDefaultAutoCommit(true);
        ds.setEnableAutoCommitOnReturn(true);
        ds.setRollbackOnReturn(true);
        ds.setDefaultTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);

        this.dataSource = ds;
        LOG.info("Apache Commons DBCP2 pool initialized: " + ds.getUrl()
                + " (initialSize=" + ds.getInitialSize() + ", maxTotal=" + ds.getMaxTotal() + ")");
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public PoolStats getPoolStats() {
        return new PoolStats(
                dataSource.getNumActive(),
                dataSource.getNumIdle(),
                dataSource.getMaxTotal(),
                dataSource.getMaxIdle(),
                dataSource.getMinIdle(),
                dataSource.getInitialSize()
        );
    }

    @PreDestroy
    void close() {
        if (dataSource != null) {
            try {
                dataSource.close();
                LOG.info("Apache Commons DBCP2 pool closed");
            } catch (SQLException ignored) {
            }
        }
    }

    public record PoolStats(int active, int idle, int maxTotal, int maxIdle, int minIdle, int initialSize) {
    }
}
