package ru.ifmo.is.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import java.util.Map;
import java.util.logging.Logger;

@ApplicationScoped
public class JpaProducer {

    private static final Logger LOG = Logger.getLogger(JpaProducer.class.getName());

    @Inject
    private DbcpDataSourceProvider dbcp;

    private EntityManagerFactory emf;

    @PostConstruct
    void init() {
        emf = Persistence.createEntityManagerFactory("studs", Map.of(
                "jakarta.persistence.nonJtaDataSource", dbcp.getDataSource(),
                "eclipselink.jdbc.exclusive-connection.mode", "Transactional",
                "eclipselink.cache.shared.default", "false",
                "eclipselink.ddl-generation", "none"
        ));
        LOG.info("EntityManagerFactory initialized with Apache Commons DBCP2 DataSource");
    }

    public EntityManagerFactory getEntityManagerFactory() {
        return emf;
    }

    @PreDestroy
    void close() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }
}
