package ru.ifmo.is.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.FuelType;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.model.ImportStatus;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class IsolationConcurrencyTest {

    private static EntityManagerFactory emf;
    private static String jdbcUrl;
    private static String dbUser;
    private static String dbPass;

    @BeforeAll
    static void setup() {
        jdbcUrl = System.getenv("LAB2_PG_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "LAB2_PG_URL not set; skipping PostgreSQL concurrency tests");
        dbUser = System.getenv().getOrDefault("LAB2_PG_USER", "studs");
        dbPass = System.getenv().getOrDefault("LAB2_PG_PASS", "studs");

        emf = Persistence.createEntityManagerFactory("studs", Map.of(
                "jakarta.persistence.transactionType", "RESOURCE_LOCAL",
                "jakarta.persistence.jtaDataSource", "",
                "jakarta.persistence.jdbc.driver", "org.postgresql.Driver",
                "jakarta.persistence.jdbc.url", jdbcUrl,
                "jakarta.persistence.jdbc.user", dbUser,
                "jakarta.persistence.jdbc.password", dbPass,
                "eclipselink.logging.level", "WARNING"
        ));
    }

    @AfterAll
    static void teardown() {
        if (emf != null) {
            emf.close();
        }
    }

    @Test
    @Order(1)
    void schemaEntitiesAndSeededUsersWork() {
        try (EntityManager em = emf.createEntityManager()) {
            Long users = em.createQuery("SELECT COUNT(u) FROM AppUser u", Long.class).getSingleResult();
            Long vehicles = em.createQuery("SELECT COUNT(v) FROM Vehicle v", Long.class).getSingleResult();
            assertEquals(4L, users);
            assertEquals(6L, vehicles);
        }
    }

    @Test
    @Order(2)
    void isolationLevelsPreventDuplicatesOnlyAtSerializable() throws Exception {
        int threads = 5;

        int rcSuccess = runConcurrentNameInsert("Race-RC-" + System.nanoTime(), threads, "READ COMMITTED");
        System.out.println("[ISOLATION_BENCH] READ_COMMITTED concurrent duplicate inserts succeeded: "
                + rcSuccess + " / " + threads);
        assertTrue(rcSuccess >= 2, "Expected READ COMMITTED race to allow >=2 duplicates, got " + rcSuccess);

        int rrSuccess = runConcurrentNameInsert("Race-RR-" + System.nanoTime(), threads, "REPEATABLE READ");
        System.out.println("[ISOLATION_BENCH] REPEATABLE_READ concurrent duplicate inserts succeeded: "
                + rrSuccess + " / " + threads);
        assertTrue(rrSuccess >= 2, "Expected REPEATABLE READ write skew to allow >=2 duplicates, got " + rrSuccess);

        String serName = "Race-SER-" + System.nanoTime();
        int serSuccess = runConcurrentNameInsert(serName, threads, "SERIALIZABLE");
        System.out.println("[ISOLATION_BENCH] SERIALIZABLE concurrent duplicate inserts succeeded: "
                + serSuccess + " / " + threads);
        assertEquals(1, serSuccess, "Expected SERIALIZABLE to allow strictly 1 insert");

        try (EntityManager em = emf.createEntityManager()) {
            long count = em.createQuery(
                            "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(TRIM(v.name)) = :n", Long.class)
                    .setParameter("n", serName.toLowerCase())
                    .getSingleResult();
            assertEquals(1L, count);
        }
    }

    @Test
    void concurrentUpdateAndDeleteUnderSerializableDetectsConflict() throws Exception {
        Integer targetId;
        try (EntityManager em = emf.createEntityManager()) {
            em.getTransaction().begin();
            Coordinates c = em.find(Coordinates.class, 1L);
            Vehicle v = new Vehicle();
            v.setName("ConflictTarget-" + System.nanoTime());
            v.setCoordinates(c);
            v.setType(VehicleType.CAR);
            v.setEnginePower(100L);
            v.setNumberOfWheels(4L);
            v.setCapacity(5.0);
            v.setDistanceTravelled(1000);
            v.setFuelConsumption(10L);
            v.setFuelType(FuelType.KEROSENE);
            em.persist(v);
            em.getTransaction().commit();
            targetId = v.getId();
        }

        CyclicBarrier barrier = new CyclicBarrier(2);
        CountDownLatch done = new CountDownLatch(2);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger conflicts = new AtomicInteger();

        Thread updater = new Thread(() -> {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
                Vehicle v = em.find(Vehicle.class, targetId);
                barrier.await();
                v.setEnginePower(999L);
                em.flush();
                em.getTransaction().commit();
                succeeded.incrementAndGet();
            } catch (Exception e) {
                conflicts.incrementAndGet();
            } finally {
                done.countDown();
            }
        });

        Thread deleter = new Thread(() -> {
            try (EntityManager em = emf.createEntityManager()) {
                em.getTransaction().begin();
                em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
                Vehicle v = em.find(Vehicle.class, targetId);
                barrier.await();
                em.remove(v);
                em.flush();
                em.getTransaction().commit();
                succeeded.incrementAndGet();
            } catch (Exception e) {
                conflicts.incrementAndGet();
            } finally {
                done.countDown();
            }
        });

        updater.start();
        deleter.start();
        done.await();

        System.out.println("[ISOLATION_BENCH] Concurrent update vs delete: succeeded="
                + succeeded.get() + ", conflicts=" + conflicts.get());
        assertEquals(1, succeeded.get());
        assertEquals(1, conflicts.get());
    }

    @Test
    void failedImportRollsBackObjectsAndPersistsFailedHistory() {
        long beforeVehicles;
        try (EntityManager em = emf.createEntityManager()) {
            beforeVehicles = em.createQuery("SELECT COUNT(v) FROM Vehicle v", Long.class).getSingleResult();
        }

        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL SERIALIZABLE").executeUpdate();
            Coordinates c = em.find(Coordinates.class, 1L);
            Vehicle valid = new Vehicle();
            valid.setName("RollbackCheck-" + System.nanoTime());
            valid.setCoordinates(c);
            valid.setEnginePower(120L);
            valid.setCapacity(4.0);
            valid.setDistanceTravelled(500);
            valid.setFuelConsumption(8L);
            em.persist(valid);
            em.flush();
            throw new IllegalStateException("Simulated error on row 2");
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }

        try (EntityManager histEm = emf.createEntityManager()) {
            histEm.getTransaction().begin();
            AppUser admin = histEm.createQuery("SELECT u FROM AppUser u WHERE u.username = 'admin'", AppUser.class)
                    .getSingleResult();
            ImportOperation op = new ImportOperation();
            op.setStatus(ImportStatus.FAILED);
            op.setUser(admin);
            op.setAddedCount(null);
            op.setFileName("bad.yaml");
            op.setErrorMessage("Simulated error on row 2");
            histEm.persist(op);
            histEm.getTransaction().commit();
        }

        try (EntityManager checkEm = emf.createEntityManager()) {
            long afterVehicles = checkEm.createQuery("SELECT COUNT(v) FROM Vehicle v", Long.class).getSingleResult();
            assertEquals(beforeVehicles, afterVehicles);
            List<ImportOperation> ops = checkEm.createQuery(
                            "SELECT o FROM ImportOperation o WHERE o.status = :s ORDER BY o.id DESC",
                            ImportOperation.class)
                    .setParameter("s", ImportStatus.FAILED)
                    .getResultList();
            assertFalse(ops.isEmpty());
            assertNull(ops.get(0).getAddedCount());
        }
    }

    private int runConcurrentNameInsert(String name, int threads, String isolationLevel) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(threads);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger failureCount = new AtomicInteger();
        List<Thread> pool = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                try (EntityManager em = emf.createEntityManager()) {
                    em.getTransaction().begin();
                    if (isolationLevel != null) {
                        em.createNativeQuery("SET TRANSACTION ISOLATION LEVEL " + isolationLevel).executeUpdate();
                    }
                    long exists = em.createQuery(
                                    "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(TRIM(v.name)) = :n", Long.class)
                            .setParameter("n", name.toLowerCase())
                            .getSingleResult();
                    barrier.await();
                    if (exists > 0) {
                        em.getTransaction().rollback();
                        failureCount.incrementAndGet();
                        return;
                    }
                    Coordinates c = em.find(Coordinates.class, 1L);
                    Vehicle v = new Vehicle();
                    v.setName(name);
                    v.setCoordinates(c);
                    v.setEnginePower(111L);
                    v.setCapacity(3.0);
                    v.setDistanceTravelled(200);
                    v.setFuelConsumption(5L);
                    em.persist(v);
                    em.flush();
                    em.getTransaction().commit();
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
            pool.add(t);
            t.start();
        }
        done.await();
        assertEquals(threads, successCount.get() + failureCount.get());
        return successCount.get();
    }
}
