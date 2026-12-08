package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;
import ru.ifmo.is.repository.CoordinatesRepository;
import ru.ifmo.is.repository.VehicleRepository;

import java.util.List;

@ApplicationScoped
@Transactional
public class VehicleService {

    @Inject
    private VehicleRepository vehicles;

    @Inject
    private CoordinatesRepository coordinates;

    public List<Vehicle> findAll() {
        return vehicles.findAll();
    }

    public Vehicle find(Integer id) {
        return vehicles.find(id);
    }

    public void create(Vehicle vehicle, Long coordinatesId, Coordinates newCoordinates) {
        vehicle.setCoordinates(resolveCoordinates(coordinatesId, newCoordinates));
        vehicles.persist(vehicle);
    }

    public void update(Vehicle vehicle, Long coordinatesId, Coordinates newCoordinates) {
        if (vehicles.find(vehicle.getId()) == null) {
            throw new IllegalStateException("Объект уже удалён другим пользователем");
        }
        vehicle.setCoordinates(resolveCoordinates(coordinatesId, newCoordinates));
        vehicles.merge(vehicle);
    }

    public void delete(Integer id) {
        Vehicle vehicle = vehicles.find(id);
        if (vehicle == null) {
            throw new IllegalStateException("Объект уже удалён");
        }
        vehicles.remove(vehicle);
    }

    public int deleteByFuelConsumption(long value) {
        return vehicles.deleteByFuelConsumption(value);
    }

    public long countFuelConsumptionGreaterThan(long value) {
        return vehicles.countFuelConsumptionGreaterThan(value);
    }

    public List<Vehicle> findFuelConsumptionGreaterThan(long value) {
        return vehicles.findFuelConsumptionGreaterThan(value);
    }

    public List<Vehicle> findByType(VehicleType type) {
        return vehicles.findByType(type);
    }

    public List<Vehicle> findByWheelsBetween(long min, long max) {
        return vehicles.findByWheelsBetween(min, max);
    }

    private Coordinates resolveCoordinates(Long id, Coordinates fresh) {
        if (fresh != null) {
            coordinates.persist(fresh);
            return fresh;
        }
        Coordinates existing = coordinates.find(id);
        if (existing == null) {
            throw new IllegalStateException("Выбранные координаты не найдены");
        }
        return existing;
    }
}
