package ru.ifmo.is.config;

import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class SchemaInitializer {

    private static final Logger LOG = Logger.getLogger(SchemaInitializer.class.getName());

    @Resource(lookup = "java:app/jdbc/studs")
    private DataSource dataSource;

    void onStart(@Observes @Initialized(ApplicationScoped.class) Object event) {
        try (InputStream in = getClass().getResourceAsStream("/schema.sql");
             Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            LOG.info("schema.sql applied");
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "schema.sql failed, apply it manually with psql", e);
        }
    }
}
