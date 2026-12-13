package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.exception.BusinessException;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BackupServiceTest {
    @TempDir
    Path tempDir;
    private HikariDataSource dataSource; 
    private BackupService backupService;
    private Path dbPath;

    @BeforeEach
    void setUp() throws IOException {
        dataSource = mock(HikariDataSource.class);
        dbPath = tempDir.resolve("budgetmanager.db");
        Files.createFile(dbPath);
        String backupDirStr = tempDir.resolve("backups").toString();
        String dbUrl = "jdbc:sqlite:" + dbPath.toString();
        backupService = new BackupService(dataSource, backupDirStr, dbUrl);
        Files.createDirectories(tempDir.resolve("backups"));
    }

    // PRUEBAS DE LISTADO
    @Test
    void listBackups_CuandoNoHayCarpeta_RetornaVacia() throws IOException {
        BackupService servicioSinCarpeta = new BackupService(dataSource, tempDir.resolve("no_existe").toString(), "jdbc:sqlite:" + dbPath);
        assertTrue(servicioSinCarpeta.listBackups().isEmpty());
    }

    @Test
    void listBackups_CuandoHayArchivos_LosListaOrdenados() throws IOException {
        Path b1 = tempDir.resolve("backups/backup1.db");
        Path b2 = tempDir.resolve("backups/backup2.db");
        Files.createFile(b1);
        Files.createFile(b2);
        b2.toFile().setLastModified(System.currentTimeMillis() + 10000);
        List<BackupService.BackupFile> backups = backupService.listBackups();
        assertEquals(2, backups.size());
        assertEquals("backup2.db", backups.get(0).name()); // El más reciente primero
    }

    // PRUEBAS DE SEGURIDAD
    @Test
    void getBackupPath_NombreNulo_LanzaExcepcion() {
        assertThrows(BusinessException.class, () -> backupService.getBackupPath(null));
    }

    @Test
    void getBackupPath_NoTerminaEnDb_LanzaExcepcion() {
        assertThrows(BusinessException.class, () -> backupService.getBackupPath("archivo.txt"));
    }

    @Test
    void getBackupPath_IntentoDePathTraversal_LanzaExcepcion() {
        BusinessException ex = assertThrows(BusinessException.class, 
                () -> backupService.getBackupPath("../../data/malicioso.db"));
        assertTrue(ex.getMessage().contains("Acceso denegado"));
    }

    @Test
    void getBackupPath_ArchivoNoExiste_LanzaExcepcion() {
        assertThrows(BusinessException.class, () -> backupService.getBackupPath("no_existe.db"));
    }

    @Test
    void getBackupPath_ArchivoValido_RetornaRuta() throws IOException {
        Path valido = tempDir.resolve("backups/valido.db");
        Files.createFile(valido);
        
        Path result = backupService.getBackupPath("valido.db");
        assertNotNull(result);
        assertTrue(Files.exists(result));
    }

    // PRUEBAS DE RESTAURACIÓN 
    @Test
    void restoreBackup_Exito_CierraConexionYCopiaArchivo() throws IOException {
        Path backupFile = tempDir.resolve("backups/restore_me.db");
        Files.writeString(backupFile, "Contenido del respaldo");
        backupService.restoreBackup("restore_me.db");
        verify(dataSource).close(); 
        String contenidoActual = Files.readString(dbPath);
        assertEquals("Contenido del respaldo", contenidoActual);
    }

    @Test
    void restoreBackup_ArchivoNoExiste_LanzaExcepcion() {
        assertThrows(BusinessException.class, () -> backupService.restoreBackup("no_existe.db"));
    }
}