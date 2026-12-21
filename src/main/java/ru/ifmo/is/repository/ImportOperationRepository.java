package ru.ifmo.is.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.cache.EhcacheManagerProvider;
import ru.ifmo.is.cache.LogCacheStats;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.service.TxBoundary;

import java.util.List;

@ApplicationScoped
public class ImportOperationRepository {

    @Inject
    private TxBoundary tx;

    @Inject
    private EhcacheManagerProvider cache;

    @LogCacheStats
    public List<ImportOperation> findAll() {
        List<ImportOperation> list = tx.inReadTx(() ->
                tx.currentEm().createQuery(
                                "SELECT o FROM ImportOperation o JOIN FETCH o.user ORDER BY o.id DESC",
                                ImportOperation.class)
                        .getResultList());
        if (!tx.isWriteTxActive()) {
            for (ImportOperation op : list) {
                cache.put(EhcacheManagerProvider.IMPORTS, op.getId(), op, Long.class, ImportOperation.class);
            }
        }
        return list;
    }

    @LogCacheStats
    public List<ImportOperation> findByUser(Long userId) {
        return tx.inReadTx(() ->
                tx.currentEm().createQuery(
                                "SELECT o FROM ImportOperation o JOIN FETCH o.user WHERE o.user.id = :uid ORDER BY o.id DESC",
                                ImportOperation.class)
                        .setParameter("uid", userId)
                        .getResultList());
    }

    @LogCacheStats
    public ImportOperation find(Long id) {
        if (id == null) {
            return null;
        }
        if (tx.isWriteTxActive()) {
            return tx.currentEm().find(ImportOperation.class, id);
        }
        return cache.getOrLoad(
                EhcacheManagerProvider.IMPORTS,
                id,
                Long.class,
                ImportOperation.class,
                () -> tx.inReadTx(() -> tx.currentEm().find(ImportOperation.class, id))
        );
    }

    public void persist(ImportOperation operation) {
        tx.currentEm().persist(operation);
        tx.runAfterCommit(() -> {
            if (operation.getId() != null) {
                cache.evict(EhcacheManagerProvider.IMPORTS, operation.getId(), Long.class, ImportOperation.class);
            }
        });
    }
}
