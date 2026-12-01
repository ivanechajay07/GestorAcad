package com.gestoracad.service;

import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Usuario;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.SincronizadorIdentidad;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la sincronización de identidad entre cuenta y ficha.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class SincronizadorIdentidadTest {

    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioDocente teacherRepository;

    @Test
    @DisplayName("La ficha actualiza el nombre de la cuenta cuando difiere")
    void fichaUpdatesAccountName() {
        SincronizadorIdentidad synchronizer = synchronizer();
        Usuario user = user("Ana", "Torres");

        synchronizer.sincronizarCuentaDesdeFicha(user, "Ana María", "Torres Vega");

        assertEquals("Ana María", user.getFirstName());
        assertEquals("Torres Vega", user.getLastName());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("No guarda la cuenta cuando el nombre ya coincide o viene en blanco")
    void accountIsNotSavedWhenNameIsEqualOrBlank() {
        SincronizadorIdentidad synchronizer = synchronizer();
        Usuario user = user("Ana", "Torres");

        synchronizer.sincronizarCuentaDesdeFicha(user, "Ana", "  ");
        synchronizer.sincronizarCuentaDesdeFicha(user, null, "Torres");

        assertEquals("Ana", user.getFirstName());
        assertEquals("Torres", user.getLastName());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("La cuenta actualiza la ficha de estudiante y docente vinculadas")
    void accountUpdatesLinkedProfiles() {
        SincronizadorIdentidad synchronizer = synchronizer();
        Usuario user = user("Ana", "Torres");
        user.setId(7L);
        Estudiante student = new Estudiante();
        student.setId(11L);
        student.setFirstName("Ana");
        student.setLastName("Torres");
        Docente teacher = new Docente();
        teacher.setId(12L);
        teacher.setFirstName("Ana");
        teacher.setLastName("Torres");
        when(studentRepository.findByUserId(7L)).thenReturn(Optional.of(student));
        when(teacherRepository.findByUserId(7L)).thenReturn(Optional.of(teacher));

        synchronizer.sincronizarFichaDesdeCuenta(user, "Ana María", "Torres Vega");

        assertEquals("Ana María", student.getFirstName());
        assertEquals("Torres Vega", student.getLastName());
        assertEquals("Ana María", teacher.getFirstName());
        assertEquals("Torres Vega", teacher.getLastName());
        verify(studentRepository).save(student);
        verify(teacherRepository).save(teacher);
    }

    @Test
    @DisplayName("No guarda las fichas cuando el nombre viene en blanco")
    void profilesAreNotSavedWhenNameIsBlank() {
        SincronizadorIdentidad synchronizer = synchronizer();
        Usuario user = user("Ana", "Torres");
        user.setId(7L);
        Estudiante student = new Estudiante();
        student.setFirstName("Ana");
        student.setLastName("Torres");
        when(studentRepository.findByUserId(7L)).thenReturn(Optional.of(student));

        synchronizer.sincronizarFichaDesdeCuenta(user, " ", null);

        verify(studentRepository, never()).save(any(Estudiante.class));
    }

    private SincronizadorIdentidad synchronizer() {
        return new SincronizadorIdentidad(userRepository, studentRepository, teacherRepository);
    }

    private Usuario user(String firstName, String lastName) {
        Usuario user = new Usuario();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        return user;
    }
}
