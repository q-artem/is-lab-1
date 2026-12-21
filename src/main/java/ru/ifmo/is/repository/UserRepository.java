package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.cache.EhcacheManagerProvider;
import ru.ifmo.is.cache.LogCacheStats;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.service.TxBoundary;

import java.util.List;

@ApplicationScoped
public class UserRepository {

    @Inject
    private TxBoundary tx;

    @Inject
    private EhcacheManagerProvider cache;

    @LogCacheStats
    public AppUser find(Long id) {
        if (id == null) {
            return null;
        }
        if (tx.isWriteTxActive()) {
            return tx.currentEm().find(AppUser.class, id);
        }
        return cache.getOrLoad(
                EhcacheManagerProvider.USERS,
                id,
                Long.class,
                AppUser.class,
                () -> tx.inReadTx(() -> tx.currentEm().find(AppUser.class, id))
        );
    }

    public AppUser findByUsername(String username) {
        List<AppUser> list = tx.inReadTx(() ->
                tx.currentEm().createQuery(
                                "SELECT u FROM AppUser u WHERE u.username = :username", AppUser.class)
                        .setParameter("username", username)
                        .getResultList());
        return list.isEmpty() ? null : list.get(0);
    }

    public void persist(AppUser user) {
        tx.currentEm().persist(user);
        tx.runAfterCommit(() -> {
            if (user.getId() != null) {
                cache.evict(EhcacheManagerProvider.USERS, user.getId(), Long.class, AppUser.class);
            }
        });
    }
}
