package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ru.ifmo.is.model.ImportOperation;

import java.util.List;

@ApplicationScoped
public class ImportOperationRepository {

    @PersistenceContext
    private EntityManager em;

    public List<ImportOperation> findAll() {
        return em.createQuery(
                        "SELECT o FROM ImportOperation o JOIN FETCH o.user ORDER BY o.id DESC",
                        ImportOperation.class)
                .getResultList();
    }

    public List<ImportOperation> findByUser(Long userId) {
        return em.createQuery(
                        "SELECT o FROM ImportOperation o JOIN FETCH o.user WHERE o.user.id = :uid ORDER BY o.id DESC",
                        ImportOperation.class)
                .setParameter("uid", userId)
                .getResultList();
    }

    public void persist(ImportOperation operation) {
        em.persist(operation);
    }
}
