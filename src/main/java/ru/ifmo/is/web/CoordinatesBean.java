package ru.ifmo.is.web;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import lombok.Getter;
import lombok.Setter;
import ru.ifmo.is.model.Coordinates;
import ru.ifmo.is.service.CoordinatesService;

import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class CoordinatesBean implements Serializable {

    @Inject
    private CoordinatesService service;

    @Getter
    private List<Coordinates> list;

    @Getter
    @Setter
    private Coordinates selected;

    @PostConstruct
    public void init() {
        selected = new Coordinates();
        refresh();
    }

    public void refresh() {
        list = service.findAll();
    }

    public void openNew() {
        selected = new Coordinates();
    }

    public void openEdit(Coordinates coordinates) {
        Coordinates fresh = service.find(coordinates.getId());
        if (fresh == null) {
            Messages.error("Координаты уже удалены");
            refresh();
            return;
        }
        selected = fresh;
    }

    public void save() {
        try {
            if (selected.getId() == null) {
                service.create(selected);
                Messages.info("Координаты созданы");
            } else {
                service.update(selected);
                Messages.info("Координаты обновлены");
            }
            refresh();
        } catch (Exception e) {
            Messages.error(e);
        }
    }

    public void delete(Coordinates coordinates) {
        try {
            service.delete(coordinates.getId());
            Messages.info("Координаты удалены");
        } catch (Exception e) {
            Messages.error(e);
        }
        refresh();
    }
}
