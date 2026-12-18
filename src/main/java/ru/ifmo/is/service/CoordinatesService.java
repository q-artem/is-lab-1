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
public class CoordinatesService {

    @Inject
    private CoordinatesRepository coordinates;

    @Inject
    private VehicleRepository vehicles;

    @Inject
    private Event<DataChanged> events;

    @Inject
    private TxExecutor tx;

    @Transactional(Transactional.TxType.SUPPORTS)
    public List<Coordinates> findAll() {
        return coordinates.findAll();
    }

    @Transactional(Transactional.TxType.SUPPORTS)
    public Coordinates find(Long id) {
        return coordinates.find(id);
    }

    public void create(Coordinates c) {
        tx.runSerializableVoid(() -> {
            ensureUniqueXY(c, null);
            coordinates.persist(c);
            events.fire(DataChanged.COORDINATES);
        });
    }

    public void update(Coordinates c) {
        tx.runSerializableVoid(() -> {
            if (coordinates.find(c.getId()) == null) {
                throw new IllegalStateException("Координаты уже удалены другим пользователем");
            }
            ensureUniqueXY(c, c.getId());
            coordinates.merge(c);
            events.fire(DataChanged.COORDINATES);
        });
    }

    public void delete(Long id) {
        tx.runSerializableVoid(() -> {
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
        });
    }

    private void ensureUniqueXY(Coordinates c, Long excludeId) {
        if (coordinates.findByXY(c.getX(), c.getY(), excludeId) != null) {
            throw new IllegalStateException(
                    "Координаты (" + c.getX() + "; " + c.getY() + ") уже существуют");
        }
    }
}
