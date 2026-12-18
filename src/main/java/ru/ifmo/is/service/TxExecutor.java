package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;

import java.sql.SQLException;
import java.util.function.Supplier;

@ApplicationScoped
public class TxExecutor {

    @PersistenceContext
    private EntityManager em;

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public <T> T inSerializableTx(Supplier<T> action) {
        em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
        T result = action.get();
        em.flush();
        return result;
    }

    public <T> T runSerializable(Supplier<T> action) {
        int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return inSerializableTx(action);
            } catch (RuntimeException e) {
                if (isOptimisticLock(e)) {
                    throw new IllegalStateException("Объект был изменён или удалён другим пользователем", e);
                }
                if (isSerializationFailure(e) && attempt < maxAttempts) {
                    continue;
                }
                if (isSerializationFailure(e)) {
                    throw new IllegalStateException(
                            "Конфликт параллельной транзакции (SERIALIZABLE), повторите операцию", e);
                }
                throw e;
            }
        }
        throw new IllegalStateException("Не удалось выполнить транзакцию");
    }

    public void runSerializableVoid(Runnable action) {
        runSerializable(() -> {
            action.run();
            return null;
        });
    }

    private static boolean isSerializationFailure(Throwable t) {
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth++ < 20) {
            if (cur instanceof SQLException sqlEx && "40001".equals(sqlEx.getSQLState())) {
                return true;
            }
            String msg = cur.getMessage();
            if (msg != null && (msg.contains("40001") || msg.contains("could not serialize access"))) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    private static boolean isOptimisticLock(Throwable t) {
        Throwable cur = t;
        int depth = 0;
        while (cur != null && depth++ < 20) {
            if (cur instanceof OptimisticLockException) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }
}
