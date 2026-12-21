package ru.ifmo.is.cache;

import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import java.util.logging.Logger;

@Interceptor
@LogCacheStats
@Priority(Interceptor.Priority.APPLICATION)
public class CacheStatsInterceptor {

    private static final Logger LOG = Logger.getLogger(CacheStatsInterceptor.class.getName());

    @Inject
    private EhcacheManagerProvider cacheProvider;

    @AroundInvoke
    public Object logStats(InvocationContext ctx) throws Exception {
        if (!cacheProvider.isLoggingEnabled()) {
            return ctx.proceed();
        }
        EhcacheManagerProvider.Totals before = cacheProvider.getTotals();
        try {
            return ctx.proceed();
        } finally {
            EhcacheManagerProvider.Totals after = cacheProvider.getTotals();
            long dHits = after.hits() - before.hits();
            long dMisses = after.misses() - before.misses();
            if (dHits != 0 || dMisses != 0) {
                String method = ctx.getMethod().getDeclaringClass().getSimpleName()
                        + "." + ctx.getMethod().getName() + "()";
                String msg = String.format(
                        "L2 Cache [%s] +%d hit, +%d miss | total hits=%d, misses=%d (%.1f%%)",
                        method, dHits, dMisses, after.hits(), after.misses(), after.hitRatio());
                LOG.info(msg);
                cacheProvider.addLogEntry(msg);
            }
        }
    }
}
