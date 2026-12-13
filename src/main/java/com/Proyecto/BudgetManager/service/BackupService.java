package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.exception.BusinessException;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class BackupService {
    private final DataSource dataSource;
    private final String backupDir;
    private final String dbUrl;

    public BackupService(DataSource dataSource,@Value("${app.backup.dir:./backups}") String backupDir,
                        @Value("${spring.datasource.url}") String dbUrl) {
        this.dataSource = dataSource;
        this.backupDir = backupDir;
        this.dbUrl = dbUrl;
    }

    private Path validarYObtenerRuta(String fileName) {
        if (fileName == null || fileName.isBlank() || !fileName.endsWith(".db")) {
            throw new BusinessException("Nombre de archivo inválido.");
        }
        Path baseDir = Paths.get(backupDir).toAbsolutePath().normalize();
        Path targetFile = baseDir.resolve(fileName).normalize();
        if (!targetFile.startsWith(baseDir)) {
            throw new BusinessException("Acceso denegado: Intento de salir del directorio de respaldos.");
        }
        if (!Files.exists(targetFile)) {
            throw new BusinessException("El archivo de respaldo no existe.");
        }
        return targetFile;
    }

    public List<BackupFile> listBackups() throws IOException {
        Path dir = Paths.get(backupDir);
        if (!Files.exists(dir)) return new ArrayList<>();
        List<BackupFile> backups = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            stream.filter(p -> p.toString().endsWith(".db"))
                .forEach(p -> {
                    try {
                        backups.add(new BackupFile(
                                p.getFileName().toString(),
                                Files.size(p),
                                LocalDateTime.ofInstant(Instant.ofEpochMilli(p.toFile().lastModified()), ZoneId.systemDefault())
                        ));
                    } catch (IOException ignored) {}
                });
        }
        backups.sort((a, b) -> b.date().compareTo(a.date()));
        return backups;
    }

    public void restoreBackup(String fileName) {
        Path source = validarYObtenerRuta(fileName);
        Path target = Paths.get(dbUrl.replace("jdbc:sqlite:", ""));
        try {
            if (dataSource instanceof HikariDataSource hikari) {
                hikari.close();
            }
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            throw new BusinessException("Error crítico al restaurar: " + e.getMessage() + ". Reinicie la aplicación.");
        }
    }

    public Path getBackupPath(String fileName) {
        return validarYObtenerRuta(fileName); 
    }

    public record BackupFile(String name, long size, LocalDateTime date) {
        public String getSizeFormatted() {
            if (size < 1024) return size + " B";
            if (size < 1024 * 1024) return (size / 1024) + " KB";
            return String.format("%.2f MB", size / (1024.0 * 1024.0));
        }
    }
}
