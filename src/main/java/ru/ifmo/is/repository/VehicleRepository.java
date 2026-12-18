package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;

import java.util.List;

@ApplicationScoped
@SuppressWarnings("unchecked")
public class VehicleRepository {

    @PersistenceContext
    private EntityManager em;

    public List<Vehicle> findAll() {
        return em.createQuery("SELECT v FROM Vehicle v ORDER BY v.id DESC", Vehicle.class).getResultList();
    }

    public Vehicle find(Integer id) {
        return em.find(Vehicle.class, id);
    }

    public void persist(Vehicle vehicle) {
        em.persist(vehicle);
    }

    public Vehicle merge(Vehicle vehicle) {
        return em.merge(vehicle);
    }

    public void remove(Vehicle vehicle) {
        em.remove(em.contains(vehicle) ? vehicle : em.merge(vehicle));
    }

    public boolean existsByNameIgnoreCase(String name, Integer excludeId) {
        if (name == null) {
            return false;
        }
        String normalized = name.trim().toLowerCase();
        String jpql = excludeId == null
                ? "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(TRIM(v.name)) = :name"
                : "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(TRIM(v.name)) = :name AND v.id <> :id";
        var query = em.createQuery(jpql, Long.class).setParameter("name", normalized);
        if (excludeId != null) {
            query.setParameter("id", excludeId);
        }
        return query.getSingleResult() > 0;
    }

    public long countByCoordinates(Long coordinatesId) {
        return em.createQuery("SELECT COUNT(v) FROM Vehicle v WHERE v.coordinates.id = :id", Long.class)
                .setParameter("id", coordinatesId)
                .getSingleResult();
    }

    public int deleteByFuelConsumption(long value) {
        Object result = em.createNativeQuery("SELECT delete_vehicles_by_fuel_consumption(?1)")
                .setParameter(1, value)
                .getSingleResult();
        return ((Number) result).intValue();
    }

    public long countFuelConsumptionGreaterThan(long value) {
        Object result = em.createNativeQuery("SELECT count_vehicles_fuel_consumption_gt(?1)")
                .setParameter(1, value)
                .getSingleResult();
        return ((Number) result).longValue();
    }

    public List<Vehicle> findFuelConsumptionGreaterThan(long value) {
        return em.createNativeQuery("SELECT * FROM find_vehicles_fuel_consumption_gt(?1)", Vehicle.class)
                .setParameter(1, value)
                .getResultList();
    }

    public List<Vehicle> findByType(VehicleType type) {
        return em.createNativeQuery("SELECT * FROM find_vehicles_by_type(?1)", Vehicle.class)
                .setParameter(1, type.name())
                .getResultList();
    }

    public List<Vehicle> findByWheelsBetween(long min, long max) {
        return em.createNativeQuery("SELECT * FROM find_vehicles_by_wheels_range(?1, ?2)", Vehicle.class)
                .setParameter(1, min)
                .setParameter(2, max)
                .getResultList();
    }
}
