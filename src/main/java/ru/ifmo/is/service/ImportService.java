package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import ru.ifmo.is.model.AppUser;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.repository.CoordinatesRepository;
import ru.ifmo.is.repository.VehicleRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class ImportService {

    @Inject
    private VehicleRepository vehicles;

    @Inject
    private CoordinatesRepository coordinates;

    @Inject
    private ImportHistoryService history;

    @Inject
    private TxExecutor tx;

    public int importFile(String fileName, byte[] content, AppUser user) {
        if (user == null || user.getId() == null) {
            throw new IllegalStateException("Необходима авторизация");
        }
        String safeName = (fileName == null || fileName.isBlank()) ? "import" : fileName;
        try {
            List<Vehicle> parsed = ImportParser.parse(safeName, content);
            int count = tx.runSerializable(() -> persistBatch(parsed));
            history.recordSuccess(user.getId(), safeName, count);
            return count;
        } catch (RuntimeException e) {
            history.recordFailure(user.getId(), safeName, rootMessage(e));
            throw e;
        }
    }

    private int persistBatch(List<Vehicle> parsed) {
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
        return parsed.size();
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
}
