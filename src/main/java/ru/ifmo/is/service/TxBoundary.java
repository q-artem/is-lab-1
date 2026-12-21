package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import ru.ifmo.is.config.JpaProducer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@ApplicationScoped
public class TxBoundary {

    @Inject
    private JpaProducer jpa;

    @Inject
    private Event<DataChanged> eventBus;

    private final ThreadLocal<EntityManager> currentEm = new ThreadLocal<>();
    private final ThreadLocal<Boolean> writeTx = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private final ThreadLocal<List<DataChanged>> pendingEvents = new ThreadLocal<>();
    private final ThreadLocal<List<Runnable>> afterCommitCallbacks = new ThreadLocal<>();

    public EntityManager currentEm() {
        EntityManager em = currentEm.get();
        if (em == null) {
            throw new IllegalStateException("No active EntityManager bound to current thread");
        }
        return em;
    }

    public boolean isWriteTxActive() {
        return Boolean.TRUE.equals(writeTx.get());
    }

    public void fireAfterCommit(DataChanged event) {
        List<DataChanged> list = pendingEvents.get();
        if (list != null) {
            list.add(event);
        } else {
            eventBus.fire(event);
        }
    }

    public void runAfterCommit(Runnable callback) {
        List<Runnable> list = afterCommitCallbacks.get();
        if (list != null) {
            list.add(callback);
        } else {
            callback.run();
        }
    }

    public <T> T inSerializableTx(Supplier<T> action) {
        return executeIsolated(action, true);
    }

    public <T> T inNewTx(Supplier<T> action) {
        return executeIsolated(action, false);
    }

    public <T> T inReadTx(Supplier<T> action) {
        if (currentEm.get() != null) {
            return action.get();
        }
        EntityManager em = jpa.getEntityManagerFactory().createEntityManager();
        currentEm.set(em);
        writeTx.set(Boolean.FALSE);
        try {
            return action.get();
        } finally {
            currentEm.remove();
            writeTx.remove();
            if (em.isOpen()) {
                em.close();
            }
        }
    }

    public PreparedDbTx openPreparedSerializable() {
        EntityManager em = jpa.getEntityManagerFactory().createEntityManager();
        em.getTransaction().begin();
        em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
        return new PreparedDbTx(em);
    }

    private <T> T executeIsolated(Supplier<T> action, boolean serializable) {
        EntityManager prevEm = currentEm.get();
        Boolean prevWrite = writeTx.get();
        List<DataChanged> prevEvents = pendingEvents.get();
        List<Runnable> prevCallbacks = afterCommitCallbacks.get();

        EntityManager em = jpa.getEntityManagerFactory().createEntityManager();
        List<DataChanged> localEvents = new ArrayList<>();
        List<Runnable> localCallbacks = new ArrayList<>();

        currentEm.set(em);
        writeTx.set(Boolean.TRUE);
        pendingEvents.set(localEvents);
        afterCommitCallbacks.set(localCallbacks);

        boolean committed = false;
        try {
            em.getTransaction().begin();
            if (serializable) {
                em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
            }
            T result = action.get();
            em.flush();
            em.getTransaction().commit();
            committed = true;
            return result;
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            if (prevEm != null) {
                currentEm.set(prevEm);
            } else {
                currentEm.remove();
            }
            if (prevWrite != null) {
                writeTx.set(prevWrite);
            } else {
                writeTx.remove();
            }
            if (prevEvents != null) {
                pendingEvents.set(prevEvents);
            } else {
                pendingEvents.remove();
            }
            if (prevCallbacks != null) {
                afterCommitCallbacks.set(prevCallbacks);
            } else {
                afterCommitCallbacks.remove();
            }
            if (em.isOpen()) {
                em.close();
            }
            if (committed) {
                for (Runnable cb : localCallbacks) {
                    cb.run();
                }
                for (DataChanged ev : localEvents) {
                    eventBus.fire(ev);
                }
            }
        }
    }

    public final class PreparedDbTx {
        private final EntityManager em;
        private final List<DataChanged> localEvents = new ArrayList<>();
        private final List<Runnable> localCallbacks = new ArrayList<>();
        private EntityManager prevEm;
        private Boolean prevWrite;
        private List<DataChanged> prevEvents;
        private List<Runnable> prevCallbacks;

        private PreparedDbTx(EntityManager em) {
            this.em = em;
        }

        public void bind() {
            prevEm = currentEm.get();
            prevWrite = writeTx.get();
            prevEvents = pendingEvents.get();
            prevCallbacks = afterCommitCallbacks.get();
            currentEm.set(em);
            writeTx.set(Boolean.TRUE);
            pendingEvents.set(localEvents);
            afterCommitCallbacks.set(localCallbacks);
        }

        public void unbind() {
            if (prevEm != null) {
                currentEm.set(prevEm);
            } else {
                currentEm.remove();
            }
            if (prevWrite != null) {
                writeTx.set(prevWrite);
            } else {
                writeTx.remove();
            }
            if (prevEvents != null) {
                pendingEvents.set(prevEvents);
            } else {
                pendingEvents.remove();
            }
            if (prevCallbacks != null) {
                afterCommitCallbacks.set(prevCallbacks);
            } else {
                afterCommitCallbacks.remove();
            }
        }

        public void flush() {
            em.flush();
        }

        public void commit() {
            em.getTransaction().commit();
            if (em.isOpen()) {
                em.close();
            }
            for (Runnable cb : localCallbacks) {
                cb.run();
            }
            for (DataChanged ev : localEvents) {
                eventBus.fire(ev);
            }
        }

        public void rollback() {
            try {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
            } finally {
                if (em.isOpen()) {
                    em.close();
                }
            }
        }
    }
}
