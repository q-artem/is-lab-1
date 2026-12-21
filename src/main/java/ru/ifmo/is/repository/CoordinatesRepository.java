package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.cache.EhcacheManagerProvider;
import ru.ifmo.is.cache.LogCacheStats;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.service.TxBoundary;

import java.util.List;

@ApplicationScoped
public class CoordinatesRepository {

    @Inject
    private TxBoundary tx;

    @Inject
    private EhcacheManagerProvider cache;

    @LogCacheStats
    public List<Coordinates> findAll() {
        List<Coordinates> list = tx.inReadTx(() ->
                tx.currentEm().createQuery("SELECT c FROM Coordinates c ORDER BY c.id", Coordinates.class)
                        .getResultList());
        if (!tx.isWriteTxActive()) {
            for (Coordinates c : list) {
                cache.put(EhcacheManagerProvider.COORDINATES, c.getId(), c, Long.class, Coordinates.class);
            }
        }
        return list;
    }

    @LogCacheStats
    public Coordinates find(Long id) {
        if (id == null) {
            return null;
        }
        if (tx.isWriteTxActive()) {
            return tx.currentEm().find(Coordinates.class, id);
        }
        return cache.getOrLoad(
                EhcacheManagerProvider.COORDINATES,
                id,
                Long.class,
                Coordinates.class,
                () -> tx.inReadTx(() -> tx.currentEm().find(Coordinates.class, id))
        );
    }

    public void persist(Coordinates coordinates) {
        tx.currentEm().persist(coordinates);
        tx.runAfterCommit(() -> {
            if (coordinates.getId() != null) {
                cache.evict(EhcacheManagerProvider.COORDINATES, coordinates.getId(), Long.class, Coordinates.class);
            }
        });
    }

    public Coordinates merge(Coordinates coordinates) {
        Coordinates merged = tx.currentEm().merge(coordinates);
        tx.runAfterCommit(() -> {
            cache.evict(EhcacheManagerProvider.COORDINATES, merged.getId(), Long.class, Coordinates.class);
            cache.clear(EhcacheManagerProvider.VEHICLES);
        });
        return merged;
    }

    public void remove(Coordinates coordinates) {
        Long id = coordinates.getId();
        var em = tx.currentEm();
        em.remove(em.contains(coordinates) ? coordinates : em.merge(coordinates));
        tx.runAfterCommit(() ->
                cache.evict(EhcacheManagerProvider.COORDINATES, id, Long.class, Coordinates.class));
    }

    public Coordinates findByXY(Float x, Long y, Long excludeId) {
        if (x == null || y == null) {
            return null;
        }
        String jpql = excludeId == null
                ? "SELECT c FROM Coordinates c WHERE c.x = :x AND c.y = :y ORDER BY c.id"
                : "SELECT c FROM Coordinates c WHERE c.x = :x AND c.y = :y AND c.id <> :id ORDER BY c.id";
        var query = tx.currentEm().createQuery(jpql, Coordinates.class)
                .setParameter("x", x)
                .setParameter("y", y)
                .setMaxResults(1);
        if (excludeId != null) {
            query.setParameter("id", excludeId);
        }
        List<Coordinates> list = query.getResultList();
        return list.isEmpty() ? null : list.get(0);
    }
}
