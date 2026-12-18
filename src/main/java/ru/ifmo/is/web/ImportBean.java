package ru.ifmo.is.web;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import lombok.Getter;
import lombok.Setter;
import org.primefaces.model.file.UploadedFile;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.service.ImportHistoryService;
import ru.ifmo.is.service.ImportService;

import java.io.Serializable;
import java.util.List;

@Named
@ViewScoped
public class ImportBean implements Serializable {

    @Inject
    private ImportService importService;

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private AuthBean authBean;

    @Getter
    @Setter
    private UploadedFile file;

    @Getter
    private List<ImportOperation> history;

    @PostConstruct
    public void init() {
        refresh();
    }

    public void refresh() {
        history = historyService.findForUser(authBean.getCurrentUser());
    }

    public void upload() {
        if (file == null || file.getSize() == 0) {
            Messages.error("Выберите файл (.yaml, .yml или .csv)");
            return;
        }
        try {
            int count = importService.importFile(
                    file.getFileName(), file.getContent(), authBean.getCurrentUser());
            Messages.info("Импорт завершён, добавлено объектов: " + count);
        } catch (Exception e) {
            Messages.error(e);
        } finally {
            file = null;
            refresh();
        }
    }
}
