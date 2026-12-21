package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.model.ImportStatus;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.repository.CoordinatesRepository;
import ru.ifmo.is.repository.ImportOperationRepository;
import ru.ifmo.is.repository.UserRepository;
import ru.ifmo.is.repository.VehicleRepository;
import ru.ifmo.is.storage.MinioStorageService;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@ApplicationScoped
public class ImportService {

    @Inject
    private VehicleRepository vehicles;

    @Inject
    private CoordinatesRepository coordinates;

    @Inject
    private ImportOperationRepository operations;

    @Inject
    private UserRepository users;

    @Inject
    private ImportHistoryService history;

    @Inject
    private TxBoundary boundary;

    @Inject
    private MinioStorageService storage;

    @Inject
    private TwoPhaseImportCoordinator coordinator;

    public int importFile(String fileName, byte[] content, AppUser user) {
        return importFile(fileName, content, user, false);
    }

    public int importFile(String fileName, byte[] content, AppUser user, boolean simulateServerFault) {
        if (user == null || user.getId() == null) {
            throw new IllegalStateException("Необходима авторизация");
        }
        String safeName = (fileName == null || fileName.isBlank()) ? "import" : fileName;
        String storedName = sanitizeFileName(safeName);
        String contentType = detectContentType(safeName);

        try {
            List<Vehicle> parsed = ImportParser.parse(safeName, content);
            int maxAttempts = 3;
            for (int attempt = 1; attempt <= maxAttempts; attempt++) {
                String txId = UUID.randomUUID().toString();
                String stagingKey = "staging/" + txId + "/" + storedName;
                String finalKey = "imports/" + txId + "/" + storedName;

                DbImportParticipant dbPart = new DbImportParticipant(parsed, user.getId(), safeName, finalKey);
                MinioImportParticipant minioPart = new MinioImportParticipant(
                        storage, stagingKey, finalKey, content, contentType);
                try {
                    coordinator.execute(txId, dbPart, minioPart, simulateServerFault);
                    return parsed.size();
                } catch (RuntimeException e) {
                    if (TxExecutor.isSerializationFailure(e) && attempt < maxAttempts) {
                        continue;
                    }
                    if (TxExecutor.isSerializationFailure(e)) {
                        throw new IllegalStateException(
                                "Конфликт параллельной транзакции (SERIALIZABLE), повторите импорт", e);
                    }
                    throw e;
                }
            }
            throw new IllegalStateException("Не удалось выполнить импорт");
        } catch (RuntimeException e) {
            history.recordFailureQuietly(user.getId(), safeName, rootMessage(e));
            throw e;
        }
    }

    public byte[] downloadFile(ImportOperation operation, AppUser user) {
        if (user == null || operation == null || operation.getFileKey() == null) {
            throw new IllegalStateException("Файл недоступен для скачивания");
        }
        return storage.download(operation.getFileKey());
    }

    private void persistBatch(List<Vehicle> parsed, Long userId, String fileName, String finalKey) {
        Map<CoordKey, Coordinates> batchCoords = new HashMap<>();
        for (int i = 0; i < parsed.size(); i++) {
            Vehicle src = parsed.get(i);
            if (vehicles.existsByNameIgnoreCase(src.getName(), null)) {
                throw new IllegalStateException("Запись #" + (i + 1)
                        + ": транспортное средство с названием '" + src.getName().trim() + "' уже существует");
            }
            Vehicle entity = copyVehicle(src);
            Coordinates coords = resolveCoordinates(src.getCoordinates(), batchCoords);
            entity.setCoordinates(coords);
            vehicles.persist(entity);
        }

        ImportOperation op = new ImportOperation();
        op.setStatus(ImportStatus.SUCCESS);
        op.setUser(users.find(userId));
        op.setAddedCount(parsed.size());
        op.setFileName(fileName);
        op.setFileKey(finalKey);
        operations.persist(op);
        boundary.fireAfterCommit(DataChanged.ALL);
    }

    private Coordinates resolveCoordinates(Coordinates src, Map<CoordKey, Coordinates> batchCoords) {
        CoordKey key = new CoordKey(src.getX(), src.getY());
        Coordinates inBatch = batchCoords.get(key);
        if (inBatch != null) {
            return inBatch;
        }
        Coordinates existing = coordinates.findByXY(src.getX(), src.getY(), null);
        if (existing != null) {
            batchCoords.put(key, existing);
            return existing;
        }
        Coordinates fresh = new Coordinates();
        fresh.setX(src.getX());
        fresh.setY(src.getY());
        coordinates.persist(fresh);
        batchCoords.put(key, fresh);
        return fresh;
    }

    private static Vehicle copyVehicle(Vehicle src) {
        Vehicle v = new Vehicle();
        v.setName(src.getName().trim());
        v.setType(src.getType());
        v.setEnginePower(src.getEnginePower());
        v.setNumberOfWheels(src.getNumberOfWheels());
        v.setCapacity(src.getCapacity());
        v.setDistanceTravelled(src.getDistanceTravelled());
        v.setFuelConsumption(src.getFuelConsumption());
        v.setFuelType(src.getFuelType());
        return v;
    }

    private static String sanitizeFileName(String name) {
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String detectContentType(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".csv")) {
            return "text/csv; charset=UTF-8";
        }
        if (lower.endsWith(".yaml") || lower.endsWith(".yml")) {
            return "application/x-yaml; charset=UTF-8";
        }
        return "application/octet-stream";
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        int depth = 0;
        while (root.getCause() != null && root.getCause() != root && depth++ < 20) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }

    private record CoordKey(Float x, Long y) {
    }

    private final class DbImportParticipant implements TwoPhaseParticipant {
        private final List<Vehicle> parsed;
        private final Long userId;
        private final String fileName;
        private final String finalKey;
        private TxBoundary.PreparedDbTx preparedTx;

        private DbImportParticipant(List<Vehicle> parsed, Long userId, String fileName, String finalKey) {
            this.parsed = parsed;
            this.userId = userId;
            this.fileName = fileName;
            this.finalKey = finalKey;
        }

        @Override
        public String name() {
            return "PostgreSQL (DBCP2)";
        }

        @Override
        public void prepare() {
            preparedTx = boundary.openPreparedSerializable();
            preparedTx.bind();
            try {
                persistBatch(parsed, userId, fileName, finalKey);
                preparedTx.flush();
            } finally {
                preparedTx.unbind();
            }
        }

        @Override
        public void commit() {
            if (preparedTx != null) {
                preparedTx.commit();
                preparedTx = null;
            }
        }

        @Override
        public void rollback() {
            if (preparedTx != null) {
                preparedTx.rollback();
                preparedTx = null;
            }
        }
    }

    private static final class MinioImportParticipant implements TwoPhaseParticipant {
        private final MinioStorageService storage;
        private final String stagingKey;
        private final String finalKey;
        private final byte[] content;
        private final String contentType;

        private MinioImportParticipant(
                MinioStorageService storage,
                String stagingKey,
                String finalKey,
                byte[] content,
                String contentType
        ) {
            this.storage = storage;
            this.stagingKey = stagingKey;
            this.finalKey = finalKey;
            this.content = content;
            this.contentType = contentType;
        }

        @Override
        public String name() {
            return "MinIO (S3)";
        }

        @Override
        public void prepare() {
            storage.putStaging(stagingKey, content, contentType);
        }

        @Override
        public void commit() {
            storage.promoteStagingToFinal(stagingKey, finalKey);
        }

        @Override
        public void rollback() {
            storage.removeQuietly(stagingKey);
            storage.removeQuietly(finalKey);
        }
    }
}
