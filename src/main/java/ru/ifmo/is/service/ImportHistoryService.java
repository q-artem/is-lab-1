package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.model.ImportStatus;
import ru.ifmo.is.model.Role;
import ru.ifmo.is.repository.ImportOperationRepository;
import ru.ifmo.is.repository.UserRepository;

import java.util.List;

@ApplicationScoped
public class ImportHistoryService {

    @Inject
    private ImportOperationRepository operations;

    @Inject
    private UserRepository users;

    @Inject
    private Event<DataChanged> events;

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<ImportOperation> findForUser(AppUser user) {
        if (user == null) {
            return List.of();
        }
        if (user.getRole() == Role.ADMIN) {
            return operations.findAll();
        }
        return operations.findByUser(user.getId());
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void recordSuccess(Long userId, String fileName, int addedCount) {
        ImportOperation op = new ImportOperation();
        op.setStatus(ImportStatus.SUCCESS);
        op.setUser(users.find(userId));
        op.setAddedCount(addedCount);
        op.setFileName(fileName);
        operations.persist(op);
        events.fire(DataChanged.ALL);
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public void recordFailure(Long userId, String fileName, String errorMessage) {
        ImportOperation op = new ImportOperation();
        op.setStatus(ImportStatus.FAILED);
        op.setUser(users.find(userId));
        op.setAddedCount(null);
        op.setFileName(fileName);
        op.setErrorMessage(errorMessage);
        operations.persist(op);
        events.fire(DataChanged.IMPORTS);
    }
}
