package ru.ifmo.is.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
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
    private TxBoundary boundary;

    @Inject
    private TxExecutor tx;

    public List<Coordinates> findAll() {
        return coordinates.findAll();
    }

    public Coordinates find(Long id) {
        return coordinates.find(id);
    }

    public void create(Coordinates c) {
        tx.runSerializableVoid(() -> {
            ensureUniqueXY(c, null);
            coordinates.persist(c);
            boundary.fireAfterCommit(DataChanged.COORDINATES);
        });
    }

    public void update(Coordinates c) {
        tx.runSerializableVoid(() -> {
            if (coordinates.find(c.getId()) == null) {
                throw new IllegalStateException("Координаты уже удалены другим пользователем");
            }
            ensureUniqueXY(c, c.getId());
            coordinates.merge(c);
            boundary.fireAfterCommit(DataChanged.COORDINATES);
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
            boundary.fireAfterCommit(DataChanged.COORDINATES);
        });
    }

    private void ensureUniqueXY(Coordinates c, Long excludeId) {
        if (coordinates.findByXY(c.getX(), c.getY(), excludeId) != null) {
            throw new IllegalStateException(
                    "Координаты (" + c.getX() + "; " + c.getY() + ") уже существуют");
        }
    }
}
