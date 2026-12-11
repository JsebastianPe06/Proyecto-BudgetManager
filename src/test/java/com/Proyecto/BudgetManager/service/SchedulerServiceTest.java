package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.entity.TransactionEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.enums.Priority;
import com.Proyecto.BudgetManager.enums.TransactionType;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria. Técnica: Caja blanca (cobertura de caminos).
 * procesarGastosRecurrentes tiene 4 decisiones (es recurrente, día nulo, es hoy, ya existe):
 * V(G) = 4 + 1 = 5 caminos independientes -> 5 casos.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SchedulerService - gastos recurrentes y respaldo")
class SchedulerServiceTest {

    @Mock TransactionRepository transactions;
    @Mock UserRepository users;

    private SchedulerService serviceEnFecha(LocalDate hoy) {
        Clock reloj = Clock.fixed(hoy.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return new SchedulerService(transactions, users, reloj);
    }

    private static TransactionEntity recurrente(Integer dia, String fecha) {
        UserEntity ana = new UserEntity();
        ana.setId(1L);
        ana.setEmail("ana@unal.edu.co");
        TransactionEntity t = new TransactionEntity();
        t.setUser(ana);
        t.setType(TransactionType.GASTO);
        t.setAmount(new BigDecimal("50000"));
        t.setCategory("NECESIDADES");
        t.setPriority(Priority.ALTA);
        t.setTransactionDate(fecha);
        t.setRecurrent(true);
        t.setRecurrentDay(dia);
        return t;
    }

    @Nested
    @DisplayName("procesarGastosRecurrentes")
    class Recurrentes {

        @Test
        @DisplayName("Camino 1: hoy es el día -> genera el gasto del mes")
        void hoyEsElDia_GeneraGasto() {
            when(transactions.findAll()).thenReturn(List.of(recurrente(15, "2026-10-15")));

            serviceEnFecha(LocalDate.of(2026, 11, 15)).procesarGastosRecurrentes();

            ArgumentCaptor<TransactionEntity> captor = ArgumentCaptor.forClass(TransactionEntity.class);
            verify(transactions).save(captor.capture());
            assertThat(captor.getValue().getTransactionDate()).isEqualTo("2026-11-15");
            assertThat(captor.getValue().isRecurrent()).isFalse();   // la copia no vuelve a generar copias
            assertThat(captor.getValue().getCategory()).isEqualTo("NECESIDADES");
        }

        @Test
        @DisplayName("Camino 2: día 31 en noviembre -> se genera el 30 (US-02 escenario 2)")
        void dia31EnMesDe30_GeneraElUltimoDia() {
            when(transactions.findAll()).thenReturn(List.of(recurrente(31, "2026-10-31")));

            serviceEnFecha(LocalDate.of(2026, 11, 30)).procesarGastosRecurrentes();

            verify(transactions).save(any());
        }

        @Test
        @DisplayName("Camino 3: hoy no es el día -> no genera nada")
        void hoyNoEsElDia_NoGenera() {
            when(transactions.findAll()).thenReturn(List.of(recurrente(15, "2026-10-15")));

            serviceEnFecha(LocalDate.of(2026, 11, 14)).procesarGastosRecurrentes();

            verify(transactions, never()).save(any());
        }

        @Test
        @DisplayName("Camino 4: ya se generó hoy -> no lo duplica")
        void yaGeneradoHoy_NoDuplica() {
            List<TransactionEntity> existentes = new ArrayList<>();
            existentes.add(recurrente(15, "2026-10-15"));
            TransactionEntity copiaDeHoy = recurrente(null, "2026-11-15");
            copiaDeHoy.setRecurrent(false);
            existentes.add(copiaDeHoy);
            when(transactions.findAll()).thenReturn(existentes);

            serviceEnFecha(LocalDate.of(2026, 11, 15)).procesarGastosRecurrentes();

            verify(transactions, never()).save(any());
        }

        @Test
        @DisplayName("Camino 5: recurrente sin día configurado -> se ignora")
        void recurrenteSinDia_SeIgnora() {
            when(transactions.findAll()).thenReturn(List.of(recurrente(null, "2026-10-15")));

            serviceEnFecha(LocalDate.of(2026, 11, 15)).procesarGastosRecurrentes();

            verify(transactions, never()).save(any());
        }
    }

    @Nested
    @DisplayName("backupBaseDeDatos")
    class Respaldo {

        @TempDir Path carpeta;

        private SchedulerService serviceConRutas(Path bd, Path respaldos) {
            SchedulerService s = serviceEnFecha(LocalDate.of(2026, 12, 11));
            ReflectionTestUtils.setField(s, "dbUrl", "jdbc:sqlite:" + bd);
            ReflectionTestUtils.setField(s, "backupDir", respaldos.toString());
            return s;
        }

        @Test
        @DisplayName("Si la base de datos existe, crea una copia en la carpeta de respaldos")
        void bdExiste_CreaCopia() throws IOException {
            Path bd = Files.writeString(carpeta.resolve("budgetmanager.db"), "datos");
            Path respaldos = carpeta.resolve("backups");

            serviceConRutas(bd, respaldos).backupBaseDeDatos();

            try (Stream<Path> archivos = Files.list(respaldos)) {
                List<Path> copias = archivos.toList();
                assertThat(copias).hasSize(1);
                assertThat(copias.get(0).getFileName().toString()).startsWith("budgetmanager-").endsWith(".db");
                assertThat(Files.readString(copias.get(0))).isEqualTo("datos");
            }
        }

        @Test
        @DisplayName("Si la base de datos no existe, no crea nada y no falla")
        void bdNoExiste_NoHaceNada() throws IOException {
            Path respaldos = carpeta.resolve("backups");

            serviceConRutas(carpeta.resolve("no-existe.db"), respaldos).backupBaseDeDatos();

            try (Stream<Path> archivos = Files.list(respaldos)) {
                assertThat(archivos).isEmpty();
            }
        }
    }
}
