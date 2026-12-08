package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.repository.CoordinatesRepository;
import ru.ifmo.is.repository.VehicleRepository;

import java.util.List;

@ApplicationScoped
@Transactional
public class CoordinatesService {

    @Inject
    private CoordinatesRepository coordinates;

    @Inject
    private VehicleRepository vehicles;

    @Inject
    private Event<DataChanged> events;

    public List<Coordinates> findAll() {
        return coordinates.findAll();
    }

    public Coordinates find(Long id) {
        return coordinates.find(id);
    }

    public void create(Coordinates c) {
        coordinates.persist(c);
        events.fire(DataChanged.COORDINATES);
    }

    public void update(Coordinates c) {
        if (coordinates.find(c.getId()) == null) {
            throw new IllegalStateException("Координаты уже удалены другим пользователем");
        }
        coordinates.merge(c);
        events.fire(DataChanged.COORDINATES);
    }

    public void delete(Long id) {
        Coordinates c = coordinates.find(id);
        if (c == null) {
            throw new IllegalStateException("Координаты уже удалены");
        }
        long used = vehicles.countByCoordinates(id);
        if (used > 0) {
            throw new IllegalStateException(
                    "Нельзя удалить: координаты используются в " + used + " транспортных средствах");
        }
        coordinates.remove(c);
        events.fire(DataChanged.COORDINATES);
    }
}
