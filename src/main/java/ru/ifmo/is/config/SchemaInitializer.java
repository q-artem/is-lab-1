package ru.ifmo.is.config;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class SchemaInitializer {

    private static final Logger LOG = Logger.getLogger(SchemaInitializer.class.getName());

    @Inject
    private DbcpDataSourceProvider dbcp;

    void onStart(@Observes @Initialized(ApplicationScoped.class) Object event) {
        try (InputStream in = getClass().getResourceAsStream("/schema.sql");
             Connection connection = dbcp.getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            connection.commit();
            LOG.info("schema.sql applied via DBCP2");
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "schema.sql failed, apply it manually with psql", e);
        }
    }
}
