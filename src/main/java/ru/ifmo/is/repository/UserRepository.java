package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import ru.ifmo.is.model.AppUser;

import java.util.List;

@ApplicationScoped
public class UserRepository {

    @PersistenceContext
    private EntityManager em;

    public AppUser find(Long id) {
        return em.find(AppUser.class, id);
    }

    public AppUser findByUsername(String username) {
        List<AppUser> list = em.createQuery(
                        "SELECT u FROM AppUser u WHERE u.username = :username", AppUser.class)
                .setParameter("username", username)
                .getResultList();
        return list.isEmpty() ? null : list.get(0);
    }

    public void persist(AppUser user) {
        em.persist(user);
    }
}
