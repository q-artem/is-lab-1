package ru.ifmo.is.web;

import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import ru.ifmo.is.cache.EhcacheManagerProvider;
import ru.ifmo.is.config.DbcpDataSourceProvider;
import ru.ifmo.is.storage.MinioStorageService;

import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class CacheStatsBean implements Serializable {

    @Inject
    private EhcacheManagerProvider cache;

    @Inject
    private DbcpDataSourceProvider dbcp;

    @Inject
    private MinioStorageService storage;

    public boolean isLoggingEnabled() {
        return cache.isLoggingEnabled();
    }

    public void setLoggingEnabled(boolean enabled) {
        cache.setLoggingEnabled(enabled);
    }

    public void toggleLogging() {
        boolean next = !cache.isLoggingEnabled();
        cache.setLoggingEnabled(next);
        Messages.info("Логирование статистики L2-кэша: " + (next ? "ВКЛЮЧЕНО" : "ВЫКЛЮЧЕНО"));
    }

    public void clearCache() {
        cache.clearAll();
        Messages.info("L2-кэш Ehcache очищен");
    }

    public EhcacheManagerProvider.Totals getTotals() {
        return cache.getTotals();
    }

    public List<EhcacheManagerProvider.CacheRow> getCacheRows() {
        return cache.getCacheRows();
    }

    public List<String> getRecentLogs() {
        return cache.getRecentLogs();
    }

    public DbcpDataSourceProvider.PoolStats getPoolStats() {
        return dbcp.getPoolStats();
    }

    public boolean isMinioAvailable() {
        return storage.isAvailable();
    }

    public String getMinioEndpoint() {
        return storage.getEndpoint();
    }

    public String getMinioBucket() {
        return storage.getBucket();
    }
}
