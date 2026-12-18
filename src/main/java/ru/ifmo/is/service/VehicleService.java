package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;
import ru.ifmo.is.repository.CoordinatesRepository;
import ru.ifmo.is.repository.VehicleRepository;

import java.util.List;

@ApplicationScoped
public class VehicleService {

    @Inject
    private VehicleRepository vehicles;

    @Inject
    private CoordinatesRepository coordinates;

    @Inject
    private Event<DataChanged> events;

    @Inject
    private TxExecutor tx;

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<Vehicle> findAll() {
        return vehicles.findAll();
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public Vehicle find(Integer id) {
        return vehicles.find(id);
    }

    public void create(Vehicle vehicle, Long coordinatesId, Coordinates newCoordinates) {
        tx.runSerializableVoid(() -> {
            ensureUniqueName(vehicle.getName(), null);
            boolean createdCoords = resolveAndAttachCoordinates(vehicle, coordinatesId, newCoordinates);
            vehicles.persist(vehicle);
            events.fire(createdCoords ? DataChanged.ALL : DataChanged.VEHICLES);
        });
    }

    public void update(Vehicle vehicle, Long coordinatesId, Coordinates newCoordinates) {
        tx.runSerializableVoid(() -> {
            if (vehicles.find(vehicle.getId()) == null) {
                throw new IllegalStateException("Объект уже удалён другим пользователем");
            }
            ensureUniqueName(vehicle.getName(), vehicle.getId());
            boolean createdCoords = resolveAndAttachCoordinates(vehicle, coordinatesId, newCoordinates);
            vehicles.merge(vehicle);
            events.fire(createdCoords ? DataChanged.ALL : DataChanged.VEHICLES);
        });
    }

    public void delete(Integer id) {
        tx.runSerializableVoid(() -> {
            Vehicle vehicle = vehicles.find(id);
            if (vehicle == null) {
                throw new IllegalStateException("Объект уже удалён");
            }
            vehicles.remove(vehicle);
            events.fire(DataChanged.VEHICLES);
        });
    }

    public int deleteByFuelConsumption(long value) {
        return tx.runSerializable(() -> {
            int deleted = vehicles.deleteByFuelConsumption(value);
            if (deleted > 0) {
                events.fire(DataChanged.VEHICLES);
            }
            return deleted;
        });
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public long countFuelConsumptionGreaterThan(long value) {
        return vehicles.countFuelConsumptionGreaterThan(value);
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<Vehicle> findFuelConsumptionGreaterThan(long value) {
        return vehicles.findFuelConsumptionGreaterThan(value);
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<Vehicle> findByType(VehicleType type) {
        return vehicles.findByType(type);
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<Vehicle> findByWheelsBetween(long min, long max) {
        return vehicles.findByWheelsBetween(min, max);
    }

    private void ensureUniqueName(String name, Integer excludeId) {
        if (vehicles.existsByNameIgnoreCase(name, excludeId)) {
            throw new IllegalStateException(
                    "Транспортное средство с названием '" + name.trim() + "' уже существует");
        }
    }

    private boolean resolveAndAttachCoordinates(Vehicle vehicle, Long id, Coordinates fresh) {
        if (fresh != null) {
            Coordinates existing = coordinates.findByXY(fresh.getX(), fresh.getY(), null);
            if (existing != null) {
                vehicle.setCoordinates(existing);
                return false;
            }
            coordinates.persist(fresh);
            vehicle.setCoordinates(fresh);
            return true;
        }
        Coordinates existing = coordinates.find(id);
        if (existing == null) {
            throw new IllegalStateException("Выбранные координаты не найдены");
        }
        vehicle.setCoordinates(existing);
        return false;
    }
}
