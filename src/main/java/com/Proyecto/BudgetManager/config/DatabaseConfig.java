package com.Proyecto.BudgetManager.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Conexión a SQLite. La ruta sale de spring.datasource.url (application.properties),
 * así las pruebas pueden usar su propia base de datos y el respaldo copia el archivo correcto.
 */
@Configuration
public class DatabaseConfig {

    @Bean
    @Primary
    public DataSource dataSource(@Value("${spring.datasource.url}") String url,
                                 @Value("${app.backup.dir:./backups}") String backupDir) {
        try {
            Path archivoBd = Paths.get(url.replace("jdbc:sqlite:", ""));
            if (archivoBd.getParent() != null) {
                Files.createDirectories(archivoBd.getParent());
            }
            Files.createDirectories(Paths.get(backupDir));
        } catch (IOException e) {
            System.err.println("Error creando carpetas: " + e.getMessage());
        }
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.sqlite.JDBC");
        dataSource.setUrl(url);
        return dataSource;
    }
}
