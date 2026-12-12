package com.Proyecto.BudgetManager.service;

import com.Proyecto.BudgetManager.dto.CategoryRequest;
import com.Proyecto.BudgetManager.entity.CategoryEntity;
import com.Proyecto.BudgetManager.entity.UserEntity;
import com.Proyecto.BudgetManager.exception.BusinessException;
import com.Proyecto.BudgetManager.repository.CategoryLimitRepository;
import com.Proyecto.BudgetManager.repository.CategoryRepository;
import com.Proyecto.BudgetManager.repository.TransactionRepository;
import com.Proyecto.BudgetManager.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Nivel: Unitaria (Mockito). Técnicas: caja negra (crear, validar y eliminar categorías)
 * y adivinación de errores (nombres con símbolos, duplicados con otra capitalización, categorías en uso).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CategoryService - categorías del sistema y personalizadas")
class CategoryServiceTest {

    private static final String CORREO = "ana@unal.edu.co";

    @Mock CategoryRepository categories;
    @Mock UserRepository users;
    @Mock TransactionRepository transactions;
    @Mock CategoryLimitRepository limits;
    @InjectMocks CategoryService service;

    private CategoryEntity categoriaPropia(String nombre) {
        CategoryEntity c = new CategoryEntity();
        c.setId(7L);
        c.setName(nombre);
        c.setUser(new UserEntity());
        return c;
    }

    @Test
    @DisplayName("requireAvailable normaliza el nombre y lo devuelve si existe")
    void requireAvailable_Existe_DevuelveNormalizado() {
        when(categories.countAvailableByName(CORREO, "OCIO")).thenReturn(1L);

        assertThat(service.requireAvailable(CORREO, "  ocio ")).isEqualTo("OCIO");
    }

    @Test
    @DisplayName("requireAvailable con una categoría que no existe -> error")
    void requireAvailable_NoExiste_Lanza() {
        when(categories.countAvailableByName(CORREO, "INVENTADA")).thenReturn(0L);

        assertThatThrownBy(() -> service.requireAvailable(CORREO, "inventada"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("no existe");
    }

    @Test
    @DisplayName("Crear 'transporte' -> se guarda como TRANSPORTE del usuario")
    void create_NombreValido_GuardaEnMayusculas() {
        UserEntity ana = new UserEntity();
        when(categories.countAvailableByName(CORREO, "TRANSPORTE")).thenReturn(0L);
        when(users.findByEmail(CORREO)).thenReturn(Optional.of(ana));

        service.create(CORREO, new CategoryRequest("transporte"));

        ArgumentCaptor<CategoryEntity> captor = ArgumentCaptor.forClass(CategoryEntity.class);
        verify(categories).save(captor.capture());
        assertThat(captor.getValue().getName()).isEqualTo("TRANSPORTE");
        assertThat(captor.getValue().getUser()).isSameAs(ana);
        assertThat(captor.getValue().isSystem()).isFalse();
    }

    @ParameterizedTest(name = "nombre inválido: \"{0}\"")
    @ValueSource(strings = {"A", "Hola!", "<b>x</b>"})
    @DisplayName("Nombres inválidos no llegan a la base de datos")
    void create_NombreInvalido_Rechaza(String nombre) {
        assertThatThrownBy(() -> service.create(CORREO, new CategoryRequest(nombre)))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(categories);
    }

    @Test
    @DisplayName("Duplicado con otra capitalización ('Ocio' cuando ya existe OCIO) -> error")
    void create_Duplicado_Rechaza() {
        when(categories.countAvailableByName(CORREO, "OCIO")).thenReturn(1L);

        assertThatThrownBy(() -> service.create(CORREO, new CategoryRequest("Ocio")))
                .hasMessageContaining("Ya tienes");
        verify(categories, never()).save(any());
    }

    @Test
    @DisplayName("Eliminar una categoría del sistema o ajena -> error")
    void delete_NoEsPropia_Rechaza() {
        when(categories.findByIdAndUserEmail(1L, CORREO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(CORREO, 1L))
                .hasMessageContaining("tú creaste");
    }

    @Test
    @DisplayName("Eliminar una categoría con movimientos -> error y no se borra")
    void delete_EnUso_Rechaza() {
        CategoryEntity transporte = categoriaPropia("TRANSPORTE");
        when(categories.findByIdAndUserEmail(7L, CORREO)).thenReturn(Optional.of(transporte));
        when(transactions.countByUserEmailAndCategory(CORREO, "TRANSPORTE")).thenReturn(2L);
        when(limits.countByBudgetUserEmailAndCategory(CORREO, "TRANSPORTE")).thenReturn(0L);

        assertThatThrownBy(() -> service.delete(CORREO, 7L))
                .hasMessageContaining("2 movimiento");
        verify(categories, never()).delete(any());
    }

    @Test
    @DisplayName("Eliminar una categoría propia sin uso -> se borra")
    void delete_SinUso_Borra() {
        CategoryEntity transporte = categoriaPropia("TRANSPORTE");
        when(categories.findByIdAndUserEmail(7L, CORREO)).thenReturn(Optional.of(transporte));
        when(transactions.countByUserEmailAndCategory(CORREO, "TRANSPORTE")).thenReturn(0L);
        when(limits.countByBudgetUserEmailAndCategory(CORREO, "TRANSPORTE")).thenReturn(0L);

        service.delete(CORREO, 7L);

        verify(categories).delete(transporte);
    }
}
