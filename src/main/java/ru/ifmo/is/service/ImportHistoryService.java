package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.model.ImportStatus;
import ru.ifmo.is.model.Role;
import ru.ifmo.is.repository.ImportOperationRepository;
import ru.ifmo.is.repository.UserRepository;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class ImportHistoryService {

    private static final Logger LOG = Logger.getLogger(ImportHistoryService.class.getName());

    @Inject
    private ImportOperationRepository operations;

    @Inject
    private UserRepository users;

    @Inject
    private TxBoundary boundary;

    public List<ImportOperation> findForUser(AppUser user) {
        if (user == null) {
            return List.of();
        }
        if (user.getRole() == Role.ADMIN) {
            return operations.findAll();
        }
        return operations.findByUser(user.getId());
    }

    public ImportOperation find(Long id) {
        return operations.find(id);
    }

    public void recordSuccess(Long userId, String fileName, int addedCount, String fileKey) {
        boundary.inNewTx(() -> {
            ImportOperation op = new ImportOperation();
            op.setStatus(ImportStatus.SUCCESS);
            op.setUser(users.find(userId));
            op.setAddedCount(addedCount);
            op.setFileName(fileName);
            op.setFileKey(fileKey);
            operations.persist(op);
            boundary.fireAfterCommit(DataChanged.ALL);
            return null;
        });
    }

    public void recordFailureQuietly(Long userId, String fileName, String errorMessage) {
        try {
            boundary.inNewTx(() -> {
                ImportOperation op = new ImportOperation();
                op.setStatus(ImportStatus.FAILED);
                op.setUser(users.find(userId));
                op.setAddedCount(null);
                op.setFileName(fileName);
                op.setFileKey(null);
                op.setErrorMessage(errorMessage);
                operations.persist(op);
                boundary.fireAfterCommit(DataChanged.IMPORTS);
                return null;
            });
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Cannot record FAILED import operation (database may be unavailable)", e);
        }
    }
}
