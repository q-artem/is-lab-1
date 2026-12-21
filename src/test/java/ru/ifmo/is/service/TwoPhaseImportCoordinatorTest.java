package ru.ifmo.is.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TwoPhaseImportCoordinatorTest {

    private final TwoPhaseImportCoordinator coordinator = new TwoPhaseImportCoordinator();

    private static final class RecordingParticipant implements TwoPhaseParticipant {
        private final String name;
        private final List<String> log;
        private final RuntimeException failOnPrepare;
        private final RuntimeException failOnCommit;

        RecordingParticipant(String name, List<String> log, RuntimeException failOnPrepare, RuntimeException failOnCommit) {
            this.name = name;
            this.log = log;
            this.failOnPrepare = failOnPrepare;
            this.failOnCommit = failOnCommit;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void prepare() {
            log.add(name + ":prepare");
            if (failOnPrepare != null) {
                throw failOnPrepare;
            }
        }

        @Override
        public void commit() {
            log.add(name + ":commit");
            if (failOnCommit != null) {
                throw failOnCommit;
            }
        }

        @Override
        public void rollback() {
            log.add(name + ":rollback");
        }
    }

    @Test
    void happyPathPreparesThenCommitsBoth() {
        List<String> log = new ArrayList<>();
        var db = new RecordingParticipant("DB", log, null, null);
        var minio = new RecordingParticipant("MinIO", log, null, null);

        coordinator.execute("tx-1", db, minio, false);

        assertEquals(List.of("DB:prepare", "MinIO:prepare", "MinIO:commit", "DB:commit"), log);
    }

    @Test
    void minioFailureRollsBackDbOnly() {
        List<String> log = new ArrayList<>();
        var db = new RecordingParticipant("DB", log, null, null);
        var minio = new RecordingParticipant("MinIO", log, new IllegalStateException("MinIO down"), null);

        assertThrows(IllegalStateException.class, () -> coordinator.execute("tx-2", db, minio, false));

        assertEquals(List.of("DB:prepare", "MinIO:prepare", "DB:rollback"), log);
    }

    @Test
    void simulatedServerFaultRollsBackDbWithoutTouchingMinio() {
        List<String> log = new ArrayList<>();
        var db = new RecordingParticipant("DB", log, null, null);
        var minio = new RecordingParticipant("MinIO", log, null, null);

        assertThrows(RuntimeException.class, () -> coordinator.execute("tx-3", db, minio, true));

        assertEquals(List.of("DB:prepare", "DB:rollback"), log);
    }

    @Test
    void dbCommitFailureRollsBackMinioAndDb() {
        List<String> log = new ArrayList<>();
        var db = new RecordingParticipant("DB", log, null, new IllegalStateException("DB died"));
        var minio = new RecordingParticipant("MinIO", log, null, null);

        assertThrows(IllegalStateException.class, () -> coordinator.execute("tx-4", db, minio, false));

        assertEquals(
                List.of("DB:prepare", "MinIO:prepare", "MinIO:commit", "DB:commit", "MinIO:rollback", "DB:rollback"),
                log
        );
    }

    @Test
    void dbPrepareFailureTouchesNothingElse() {
        List<String> log = new ArrayList<>();
        var db = new RecordingParticipant("DB", log, new IllegalStateException("DB unavailable"), null);
        var minio = new RecordingParticipant("MinIO", log, null, null);

        assertThrows(IllegalStateException.class, () -> coordinator.execute("tx-5", db, minio, false));

        assertEquals(List.of("DB:prepare"), log);
    }
}
