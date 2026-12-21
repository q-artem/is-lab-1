package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.cache.EhcacheManagerProvider;
import ru.ifmo.is.cache.LogCacheStats;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;
import ru.ifmo.is.service.TxBoundary;

import java.util.List;

@ApplicationScoped
@SuppressWarnings("unchecked")
public class VehicleRepository {

    @Inject
    private TxBoundary tx;

    @Inject
    private EhcacheManagerProvider cache;

    @LogCacheStats
    public List<Vehicle> findAll() {
        List<Vehicle> list = tx.inReadTx(() ->
                tx.currentEm().createQuery("SELECT v FROM Vehicle v ORDER BY v.id DESC", Vehicle.class)
                        .getResultList());
        if (!tx.isWriteTxActive()) {
            for (Vehicle v : list) {
                cache.put(EhcacheManagerProvider.VEHICLES, v.getId(), v, Integer.class, Vehicle.class);
            }
        }
        return list;
    }

    @LogCacheStats
    public Vehicle find(Integer id) {
        if (id == null) {
            return null;
        }
        if (tx.isWriteTxActive()) {
            return tx.currentEm().find(Vehicle.class, id);
        }
        return cache.getOrLoad(
                EhcacheManagerProvider.VEHICLES,
                id,
                Integer.class,
                Vehicle.class,
                () -> tx.inReadTx(() -> tx.currentEm().find(Vehicle.class, id))
        );
    }

    public void persist(Vehicle vehicle) {
        tx.currentEm().persist(vehicle);
        tx.runAfterCommit(() -> {
            if (vehicle.getId() != null) {
                cache.evict(EhcacheManagerProvider.VEHICLES, vehicle.getId(), Integer.class, Vehicle.class);
            }
        });
    }

    public Vehicle merge(Vehicle vehicle) {
        Vehicle merged = tx.currentEm().merge(vehicle);
        tx.runAfterCommit(() ->
                cache.evict(EhcacheManagerProvider.VEHICLES, merged.getId(), Integer.class, Vehicle.class));
        return merged;
    }

    public void remove(Vehicle vehicle) {
        Integer id = vehicle.getId();
        var em = tx.currentEm();
        em.remove(em.contains(vehicle) ? vehicle : em.merge(vehicle));
        tx.runAfterCommit(() ->
                cache.evict(EhcacheManagerProvider.VEHICLES, id, Integer.class, Vehicle.class));
    }

    public boolean existsByNameIgnoreCase(String name, Integer excludeId) {
        if (name == null) {
            return false;
        }
        String normalized = name.trim().toLowerCase();
        String jpql = excludeId == null
                ? "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(TRIM(v.name)) = :name"
                : "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(TRIM(v.name)) = :name AND v.id <> :id";
        var query = tx.currentEm().createQuery(jpql, Long.class).setParameter("name", normalized);
        if (excludeId != null) {
            query.setParameter("id", excludeId);
        }
        return query.getSingleResult() > 0;
    }

    public long countByCoordinates(Long coordinatesId) {
        return tx.currentEm().createQuery("SELECT COUNT(v) FROM Vehicle v WHERE v.coordinates.id = :id", Long.class)
                .setParameter("id", coordinatesId)
                .getSingleResult();
    }

    public int deleteByFuelConsumption(long value) {
        Object result = tx.currentEm().createNativeQuery("SELECT delete_vehicles_by_fuel_consumption(?1)")
                .setParameter(1, value)
                .getSingleResult();
        int deleted = ((Number) result).intValue();
        if (deleted > 0) {
            tx.runAfterCommit(() -> cache.clear(EhcacheManagerProvider.VEHICLES));
        }
        return deleted;
    }

    public long countFuelConsumptionGreaterThan(long value) {
        return tx.inReadTx(() -> {
            Object result = tx.currentEm().createNativeQuery("SELECT count_vehicles_fuel_consumption_gt(?1)")
                    .setParameter(1, value)
                    .getSingleResult();
            return ((Number) result).longValue();
        });
    }

    public List<Vehicle> findFuelConsumptionGreaterThan(long value) {
        return tx.inReadTx(() ->
                tx.currentEm().createNativeQuery("SELECT * FROM find_vehicles_fuel_consumption_gt(?1)", Vehicle.class)
                        .setParameter(1, value)
                        .getResultList());
    }

    public List<Vehicle> findByType(VehicleType type) {
        return tx.inReadTx(() ->
                tx.currentEm().createNativeQuery("SELECT * FROM find_vehicles_by_type(?1)", Vehicle.class)
                        .setParameter(1, type.name())
                        .getResultList());
    }

    public List<Vehicle> findByWheelsBetween(long min, long max) {
        return tx.inReadTx(() ->
                tx.currentEm().createNativeQuery("SELECT * FROM find_vehicles_by_wheels_range(?1, ?2)", Vehicle.class)
                        .setParameter(1, min)
                        .setParameter(2, max)
                        .getResultList());
    }
}
