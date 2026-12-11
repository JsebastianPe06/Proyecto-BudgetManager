package com.Proyecto.BudgetManager.sistema;

import com.Proyecto.BudgetManager.entity.BudgetEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.integracion.IntegracionBase;
import com.Proyecto.BudgetManager.repository.BudgetRepository;
import com.Proyecto.BudgetManager.repository.CategoryRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Nivel: Sistema. Peticiones HTTP completas con MockMvc: seguridad, controlador, servicio,
 * base de datos y vista Thymeleaf. Técnica: caja negra sobre los flujos de usuario.
 */
@Transactional
@DisplayName("Sistema: flujos web de punta a punta")
class FlujosWebSistemaTest extends IntegracionBase {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired BudgetRepository budgets;
    @Autowired CategoryRepository categories;

    private String correo;
    private RequestPostProcessor sesion;

    @BeforeEach
    void setUp() {
        correo = UUID.randomUUID() + "@test.co";
        crearUsuario(correo);
        sesion = user(correo).roles("USER");
    }

    private UserEntity crearUsuario(String email) {
        UserEntity u = new UserEntity();
        u.setEmail(email);
        u.setFullName("Prueba Sistema");
        u.setPasswordHash("HASH");
        u.setRole("USER");
        return users.save(u);
    }

    @Test
    @DisplayName("Sin iniciar sesión, /budget redirige al login")
    void sinSesion_RedirigeAlLogin() throws Exception {
        mvc.perform(get("/budget"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/auth/login"));
    }

    @Test
    @DisplayName("Un usuario normal no puede entrar al panel de administración")
    void usuarioNormal_AdminProhibido() throws Exception {
        mvc.perform(get("/admin/parameters").with(sesion))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("FR-01: registro válido redirige al login con aviso")
    void registroValido_RedirigeAlLogin() throws Exception {
        String nuevo = UUID.randomUUID() + "@test.co";

        mvc.perform(post("/auth/register").with(csrf())
                        .param("fullName", "Nueva Persona")
                        .param("email", nuevo)
                        .param("password", "secreta123")
                        .param("confirmPassword", "secreta123"))
                .andExpect(redirectedUrl("/auth/login?registered"));

        assertThat(users.existsByEmail(nuevo)).isTrue();
    }

    @Test
    @DisplayName("FR-01: contraseñas distintas muestran error en el formulario")
    void registroContrasenasDistintas_MuestraError() throws Exception {
        mvc.perform(post("/auth/register").with(csrf())
                        .param("fullName", "Nueva Persona")
                        .param("email", UUID.randomUUID() + "@test.co")
                        .param("password", "secreta123")
                        .param("confirmPassword", "otra12345"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attribute("error", "Las contraseñas no coinciden"));
    }

    @Test
    @DisplayName("FR-09: crear presupuesto, agregar límite y ver la tabla del mes")
    void presupuesto_FlujoCompleto() throws Exception {
        mvc.perform(post("/budget/new").with(sesion).with(csrf())
                        .param("month", "12").param("year", "2026").param("totalAmount", "1000000"))
                .andExpect(redirectedUrl("/budget?mes=12&anio=2026&ok"));

        mvc.perform(post("/budget/limits").with(sesion).with(csrf())
                        .param("mes", "12").param("anio", "2026")
                        .param("category", "ocio").param("limitAmount", "200000"))
                .andExpect(redirectedUrl("/budget?mes=12&anio=2026&ok"));

        mvc.perform(get("/budget").param("mes", "12").param("anio", "2026").with(sesion))
                .andExpect(status().isOk())
                .andExpect(view().name("budget/view"))
                .andExpect(model().attribute("filas", hasSize(1)))
                .andExpect(content().string(containsString("OCIO")));
    }

    @Test
    @DisplayName("US-03: un límite que supera el total muestra el error en el formulario")
    void limiteQueSuperaElTotal_MuestraError() throws Exception {
        mvc.perform(post("/budget/new").with(sesion).with(csrf())
                .param("month", "12").param("year", "2026").param("totalAmount", "100000"));

        mvc.perform(post("/budget/limits").with(sesion).with(csrf())
                        .param("mes", "12").param("anio", "2026")
                        .param("category", "OCIO").param("limitAmount", "200000"))
                .andExpect(status().isOk())
                .andExpect(view().name("budget/limits-form"))
                .andExpect(model().attributeExists("error"));
    }

    @Test
    @DisplayName("Seguridad: no se puede abrir el presupuesto de otro usuario")
    void presupuestoAjeno_NoSePuedeEditar() throws Exception {
        BudgetEntity ajeno = new BudgetEntity();
        ajeno.setUser(crearUsuario(UUID.randomUUID() + "@test.co"));
        ajeno.setMonth(12);
        ajeno.setYear(2026);
        ajeno.setTotalAmount(new BigDecimal("500000"));
        budgets.save(ajeno);

        mvc.perform(get("/budget/{id}/edit", ajeno.getId()).with(sesion))
                .andExpect(view().name("error/business"))
                .andExpect(model().attribute("error", "El presupuesto no existe"));
    }

    @Test
    @DisplayName("Categorías: crear 'transporte' la guarda como TRANSPORTE del usuario")
    void crearCategoria_ApareceEnLaLista() throws Exception {
        mvc.perform(post("/categories").with(sesion).with(csrf()).param("name", "transporte"))
                .andExpect(redirectedUrl("/categories?ok"));

        assertThat(categories.countAvailableByName(correo, "TRANSPORTE")).isEqualTo(1);
        mvc.perform(get("/categories").with(sesion))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TRANSPORTE")));
    }

    @Test
    @DisplayName("US-01: un gasto sin saldo se rechaza con 'Saldo insuficiente'")
    void gastoSinSaldo_MuestraError() throws Exception {
        mvc.perform(post("/transactions/new").with(sesion).with(csrf())
                        .param("type", "GASTO").param("amount", "50000")
                        .param("category", "OCIO").param("priority", "MEDIA")
                        .param("transactionDate", "2026-12-11"))
                .andExpect(status().isOk())
                .andExpect(view().name("transactions/form"))
                .andExpect(model().attribute("error", containsString("Saldo insuficiente")));
    }

    @Test
    @DisplayName("US-01: con un ingreso previo, el gasto se registra")
    void gastoConSaldo_SeRegistra() throws Exception {
        mvc.perform(post("/transactions/new").with(sesion).with(csrf())
                        .param("type", "INGRESO").param("amount", "2000000")
                        .param("category", "NECESIDADES").param("priority", "MEDIA")
                        .param("transactionDate", "2026-12-01"))
                .andExpect(redirectedUrl("/transactions?ok"));

        mvc.perform(post("/transactions/new").with(sesion).with(csrf())
                        .param("type", "GASTO").param("amount", "50000")
                        .param("category", "ocio").param("priority", "MEDIA")
                        .param("transactionDate", "2026-12-11"))
                .andExpect(redirectedUrl("/transactions?ok"));

        List<?> lista = (List<?>) mvc.perform(get("/transactions").with(sesion))
                .andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("transactions");
        assertThat(lista).hasSize(2);
    }
}
