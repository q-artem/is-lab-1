package ru.ifmo.is.web;

import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import lombok.Getter;
import lombok.Setter;
import ru.ifmo.is.model.Vehicle;
import ru.ifmo.is.model.VehicleType;
import ru.ifmo.is.service.VehicleService;

import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class OperationsBean implements Serializable {

    @Inject
    private VehicleService service;

    @Getter
    @Setter
    private Long fuelToDelete;

    @Getter
    @Setter
    private Long fuelCountThreshold;

    @Getter
    @Setter
    private Long fuelListThreshold;

    @Getter
    @Setter
    private VehicleType type;

    @Getter
    @Setter
    private Long minWheels;

    @Getter
    @Setter
    private Long maxWheels;

    @Getter
    private Long count;

    @Getter
    private List<Vehicle> result;

    @Getter
    private String resultTitle;

    public void deleteByFuel() {
        try {
            int deleted = service.deleteByFuelConsumption(fuelToDelete);
            Messages.info("Удалено объектов: " + deleted);
            result = null;
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public void countByFuel() {
        try {
            count = service.countFuelConsumptionGreaterThan(fuelCountThreshold);
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public void findByFuel() {
        try {
            result = service.findFuelConsumptionGreaterThan(fuelListThreshold);
            resultTitle = "fuelConsumption > " + fuelListThreshold;
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public void findByType() {
        try {
            result = service.findByType(type);
            resultTitle = "Тип " + type;
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public void findByWheels() {
        if (minWheels > maxWheels) {
            Messages.error("Минимум больше максимума");
            return;
        }
        try {
            result = service.findByWheelsBetween(minWheels, maxWheels);
            resultTitle = "Колёса от " + minWheels + " до " + maxWheels;
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public VehicleType[] getTypes() {
        return VehicleType.values();
    }
}
