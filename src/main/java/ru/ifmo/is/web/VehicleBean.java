package ru.ifmo.is.web;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import lombok.Getter;
import lombok.Setter;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.model.FuelType;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;
import ru.ifmo.is.service.CoordinatesService;
import ru.ifmo.is.service.VehicleService;

import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class VehicleBean implements Serializable {

    @Inject
    private VehicleService vehicleService;

    @Inject
    private CoordinatesService coordinatesService;

    @Getter
    private List<Vehicle> vehicles;

    @Getter
    private List<Coordinates> coordinatesList;

    @Getter
    @Setter
    private Vehicle selected;

    @Getter
    @Setter
    private Long coordinatesId;

    @Getter
    @Setter
    private boolean newCoordinates;

    @Getter
    @Setter
    private Coordinates newCoords;

    @PostConstruct
    public void init() {
        selected = new Vehicle();
        newCoords = new Coordinates();
        refresh();
    }

    public void refresh() {
        vehicles = vehicleService.findAll();
        coordinatesList = coordinatesService.findAll();
    }

    public void openNew() {
        coordinatesList = coordinatesService.findAll();
        selected = new Vehicle();
        coordinatesId = null;
        newCoords = new Coordinates();
        newCoordinates = coordinatesList.isEmpty();
    }

    public void openEdit(Vehicle vehicle) {
        coordinatesList = coordinatesService.findAll();
        Vehicle fresh = vehicleService.find(vehicle.getId());
        if (fresh == null) {
            Messages.error("Объект уже удалён");
            refresh();
            return;
        }
        selected = fresh;
        coordinatesId = fresh.getCoordinates().getId();
        newCoords = new Coordinates();
        newCoordinates = false;
    }

    public void openView(Vehicle vehicle) {
        Vehicle fresh = vehicleService.find(vehicle.getId());
        if (fresh == null) {
            Messages.error("Объект уже удалён");
            refresh();
            return;
        }
        selected = fresh;
    }

    public void save() {
        try {
            Coordinates fresh = newCoordinates ? newCoords : null;
            if (selected.getId() == null) {
                vehicleService.create(selected, coordinatesId, fresh);
                Messages.info("Объект создан");
            } else {
                vehicleService.update(selected, coordinatesId, fresh);
                Messages.info("Объект обновлён");
            }
            refresh();
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public void delete(Vehicle vehicle) {
        try {
            vehicleService.delete(vehicle.getId());
            Messages.info("Объект удалён");
        } catch (Exception e) {
            Messages.error(e);
        }
        refresh();
    }

    public VehicleType[] getTypes() {
        return VehicleType.values();
    }

    public FuelType[] getFuelTypes() {
        return FuelType.values();
    }
}
