package ru.ifmo.is.web;

import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import lombok.Getter;
import lombok.Setter;
import org.primefaces.model.DefaultStreamedContent;
import org.primefaces.model.StreamedContent;
import org.primefaces.model.file.UploadedFile;
import ru.ifmo.is.model.ImportOperation;
import ru.ifmo.is.service.ImportHistoryService;
import ru.ifmo.is.service.ImportService;
import ru.ifmo.is.storage.MinioStorageService;

import java.io.ByteArrayInputStream;
import java.io.Serializable;
import java.util.List;
import java.util.Locale;

@Named
@ViewScoped
public class ImportBean implements Serializable {

    @Inject
    private ImportService importService;

    @Inject
    private ImportHistoryService historyService;

    @Inject
    private MinioStorageService storage;

    @Inject
    private AuthBean authBean;

    @Getter
    @Setter
    private UploadedFile file;

    @Getter
    @Setter
    private boolean simulateFault;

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
                    file.getFileName(), file.getContent(), authBean.getCurrentUser(), simulateFault);
            Messages.info("Импорт завершён (2PC), добавлено объектов: " + count);
        } catch (Exception e) {
            Messages.error(e);
        } finally {
            file = null;
            refresh();
        }
    }

    public StreamedContent download(ImportOperation op) {
        if (op == null || op.getFileKey() == null) {
            Messages.error("Файл недоступен");
            return null;
        }
        if (!authBean.isAdmin() && !op.getUser().getId().equals(authBean.getCurrentUser().getId())) {
            Messages.error("Нет доступа к этому файлу");
            return null;
        }
        byte[] bytes = importService.downloadFile(op, authBean.getCurrentUser());
        String name = op.getFileName();
        String lower = name.toLowerCase(Locale.ROOT);
        String contentType = lower.endsWith(".csv") ? "text/csv" : "application/x-yaml";
        return DefaultStreamedContent.builder()
                .name(name)
                .contentType(contentType)
                .stream(() -> new ByteArrayInputStream(bytes))
                .build();
    }

    public boolean isMinioAvailable() {
        return storage.isAvailable();
    }
}
