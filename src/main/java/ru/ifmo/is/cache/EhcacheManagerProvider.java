package ru.ifmo.is.cache;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import org.ehcache.Cache;
import org.ehcache.CacheManager;
import org.ehcache.config.builders.CacheManagerBuilder;
import org.ehcache.core.spi.service.StatisticsService;
import org.ehcache.core.statistics.CacheStatistics;
import org.ehcache.core.internal.statistics.DefaultStatisticsService;
import org.ehcache.xml.XmlConfiguration;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.URL;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.logging.Logger;

@ApplicationScoped
public class EhcacheManagerProvider {

    public static final String VEHICLES = "vehicleCache";
    public static final String COORDINATES = "coordinatesCache";
    public static final String USERS = "userCache";
    public static final String IMPORTS = "importOperationCache";

    private static final List<String> ALL_CACHES = List.of(VEHICLES, COORDINATES, USERS, IMPORTS);
    private static final Logger LOG = Logger.getLogger(EhcacheManagerProvider.class.getName());
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final int MAX_LOG_LINES = 50;

    private CacheManager cacheManager;
    private StatisticsService statisticsService;
    private final java.util.Map<String, Cache<?, ?>> cacheMap = new java.util.concurrent.ConcurrentHashMap<>();
    private final AtomicBoolean loggingEnabled = new AtomicBoolean(true);
    private final Deque<String> recentLogs = new ConcurrentLinkedDeque<>();

    @PostConstruct
    void init() {
        URL xmlUrl = getClass().getResource("/ehcache.xml");
        if (xmlUrl == null) {
            throw new IllegalStateException("ehcache.xml not found on classpath");
        }
        XmlConfiguration xml = new XmlConfiguration(xmlUrl);
        statisticsService = new DefaultStatisticsService();
        CacheManagerBuilder<CacheManager> builder = CacheManagerBuilder.newCacheManagerBuilder()
                .using(statisticsService);
        for (var entry : xml.getCacheConfigurations().entrySet()) {
            builder = builder.withCache(entry.getKey(), entry.getValue());
        }
        cacheManager = builder.build(true);
        for (var entry : xml.getCacheConfigurations().entrySet()) {
            var cfg = entry.getValue();
            Cache<?, ?> c = cacheManager.getCache(entry.getKey(), cfg.getKeyType(), cfg.getValueType());
            if (c != null) {
                cacheMap.put(entry.getKey(), c);
            }
        }
        for (String name : ALL_CACHES) {
            if (!cacheMap.containsKey(name)) {
                throw new IllegalStateException("Cache not loaded from ehcache.xml: " + name);
            }
        }
        LOG.info("Ehcache 3 L2 cache initialized from ehcache.xml: " + ALL_CACHES);
    }

    public <K, V extends Serializable> V getOrLoad(
            String cacheName, K key, Class<K> kType, Class<V> vType, Supplier<V> loader) {
        if (key == null) {
            return null;
        }
        Cache<K, V> cache = cacheManager.getCache(cacheName, kType, vType);
        V cached = cache.get(key);
        if (cached != null) {
            return copy(cached);
        }
        V loaded = loader.get();
        if (loaded != null) {
            cache.put(key, copy(loaded));
            return copy(loaded);
        }
        return null;
    }

    public <K, V extends Serializable> void put(String cacheName, K key, V value, Class<K> kType, Class<V> vType) {
        if (key != null && value != null) {
            cacheManager.getCache(cacheName, kType, vType).put(key, copy(value));
        }
    }

    public <K, V> void evict(String cacheName, K key, Class<K> kType, Class<V> vType) {
        if (key != null) {
            cacheManager.getCache(cacheName, kType, vType).remove(key);
        }
    }

    public void clear(String cacheName) {
        Cache<?, ?> cache = cacheMap.get(cacheName);
        if (cache != null) {
            cache.clear();
        }
    }

    public void clearAll() {
        for (String name : ALL_CACHES) {
            Cache<?, ?> c = cacheMap.get(name);
            if (c != null) {
                c.clear();
            }
        }
        addLogEntry("Кэш L2 полностью очищен");
    }

    public boolean isLoggingEnabled() {
        return loggingEnabled.get();
    }

    public void setLoggingEnabled(boolean enabled) {
        loggingEnabled.set(enabled);
        LOG.info("L2 cache stats logging " + (enabled ? "ENABLED" : "DISABLED"));
    }

    public void addLogEntry(String message) {
        String entry = "[" + LocalTime.now().format(TIME_FMT) + "] " + message;
        recentLogs.addFirst(entry);
        while (recentLogs.size() > MAX_LOG_LINES) {
            recentLogs.pollLast();
        }
    }

    public List<String> getRecentLogs() {
        return new ArrayList<>(recentLogs);
    }

    public Totals getTotals() {
        long hits = 0;
        long misses = 0;
        long puts = 0;
        long removals = 0;
        long evictions = 0;
        for (String name : ALL_CACHES) {
            CacheStatistics s = statisticsService.getCacheStatistics(name);
            hits += s.getCacheHits();
            misses += s.getCacheMisses();
            puts += s.getCachePuts();
            removals += s.getCacheRemovals();
            evictions += s.getCacheEvictions();
        }
        return new Totals(hits, misses, puts, removals, evictions);
    }

    public List<CacheRow> getCacheRows() {
        List<CacheRow> rows = new ArrayList<>();
        for (String name : ALL_CACHES) {
            CacheStatistics s = statisticsService.getCacheStatistics(name);
            rows.add(new CacheRow(
                    name,
                    s.getCacheHits(),
                    s.getCacheMisses(),
                    s.getCachePuts(),
                    s.getCacheRemovals(),
                    s.getCacheEvictions(),
                    s.getCacheHitPercentage()
            ));
        }
        return rows;
    }

    @PreDestroy
    void close() {
        if (cacheManager != null) {
            cacheManager.close();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Serializable> T copy(T src) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
                oos.writeObject(src);
            }
            try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) {
                return (T) ois.readObject();
            }
        } catch (Exception e) {
            return src;
        }
    }

    public record Totals(long hits, long misses, long puts, long removals, long evictions) {
        public double hitRatio() {
            long total = hits + misses;
            return total == 0 ? 0.0 : (hits * 100.0) / total;
        }
    }

    public record CacheRow(
            String name, long hits, long misses, long puts, long removals, long evictions, float hitPercent) {
    }
}
