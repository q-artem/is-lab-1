package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;

import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class TwoPhaseImportCoordinator {

    private static final Logger LOG = Logger.getLogger(TwoPhaseImportCoordinator.class.getName());

    public void execute(
            String txId,
            TwoPhaseParticipant dbParticipant,
            TwoPhaseParticipant storageParticipant,
            boolean simulateServerFault
    ) {
        boolean dbPrepared = false;
        boolean storagePrepared = false;
        boolean storageCommitted = false;

        try {
            // Phase 1: PREPARE
            LOG.info("2PC [" + txId + "] Phase 1 PREPARE -> " + dbParticipant.name());
            dbParticipant.prepare();
            dbPrepared = true;

            if (simulateServerFault) {
                throw new RuntimeException(
                        "Симулированная ошибка бизнес-логики между БД и файловым хранилищем");
            }

            LOG.info("2PC [" + txId + "] Phase 1 PREPARE -> " + storageParticipant.name());
            storageParticipant.prepare();
            storagePrepared = true;

            // Phase 2: COMMIT
            LOG.info("2PC [" + txId + "] Phase 2 COMMIT -> " + storageParticipant.name());
            storageParticipant.commit();
            storageCommitted = true;

            LOG.info("2PC [" + txId + "] Phase 2 COMMIT -> " + dbParticipant.name());
            dbParticipant.commit();
            LOG.info("2PC [" + txId + "] COMMITTED");
        } catch (RuntimeException ex) {
            LOG.log(Level.WARNING, "2PC [" + txId + "] ROLLBACK initiated: " + ex.getMessage());
            if (storageCommitted || storagePrepared) {
                safeRollback(txId, storageParticipant);
            }
            if (dbPrepared) {
                safeRollback(txId, dbParticipant);
            }
            throw ex;
        }
    }

    private static void safeRollback(String txId, TwoPhaseParticipant participant) {
        try {
            LOG.info("2PC [" + txId + "] ROLLBACK -> " + participant.name());
            participant.rollback();
        } catch (RuntimeException re) {
            LOG.log(Level.SEVERE, "2PC [" + txId + "] rollback failed for " + participant.name(), re);
        }
    }
}
