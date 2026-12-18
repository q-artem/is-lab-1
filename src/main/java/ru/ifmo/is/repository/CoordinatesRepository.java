package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ru.ifmo.is.model.Coordinates;

import java.util.List;

@ApplicationScoped
public class CoordinatesRepository {

    @PersistenceContext
    private EntityManager em;

    public List<Coordinates> findAll() {
        return em.createQuery("SELECT c FROM Coordinates c ORDER BY c.id", Coordinates.class).getResultList();
    }

    public Coordinates find(Long id) {
        return em.find(Coordinates.class, id);
    }

    public void persist(Coordinates coordinates) {
        em.persist(coordinates);
    }

    public Coordinates merge(Coordinates coordinates) {
        return em.merge(coordinates);
    }

    public void remove(Coordinates coordinates) {
        em.remove(em.contains(coordinates) ? coordinates : em.merge(coordinates));
    }

    public Coordinates findByXY(Float x, Long y, Long excludeId) {
        if (x == null || y == null) {
            return null;
        }
        String jpql = excludeId == null
                ? "SELECT c FROM Coordinates c WHERE c.x = :x AND c.y = :y ORDER BY c.id"
                : "SELECT c FROM Coordinates c WHERE c.x = :x AND c.y = :y AND c.id <> :id ORDER BY c.id";
        var query = em.createQuery(jpql, Coordinates.class)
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
