package com.gestoracad.service.impl;

import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Usuario;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioUsuario;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Mantiene alineada la identidad legal entre la cuenta institucional y su ficha
 * de estudiante o docente. La ficha es la fuente de verdad del nombre legal.
 * Usa repositorios directamente para evitar ciclos entre servicios.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class SincronizadorIdentidad {

    private final RepositorioUsuario userRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioDocente teacherRepository;

    public SincronizadorIdentidad(RepositorioUsuario userRepository,
                                  RepositorioEstudiante studentRepository,
                                  RepositorioDocente teacherRepository) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
    }

    /**
     * Actualiza el nombre de la cuenta desde la ficha. No toca email ni username.
     */
    public void sincronizarCuentaDesdeFicha(Usuario user, String nombres, String apellidos) {
        if (user == null) {
            return;
        }
        boolean changed = false;
        if (StringUtils.hasText(nombres)) {
            String value = nombres.trim();
            if (!value.equals(user.getFirstName())) {
                user.setFirstName(value);
                changed = true;
            }
        }
        if (StringUtils.hasText(apellidos)) {
            String value = apellidos.trim();
            if (!value.equals(user.getLastName())) {
                user.setLastName(value);
                changed = true;
            }
        }
        if (changed) {
            userRepository.save(user);
        }
    }

    /**
     * Actualiza la ficha vinculada desde la cuenta. No modifica la cuenta.
     */
    public void sincronizarFichaDesdeCuenta(Usuario user, String nombres, String apellidos) {
        if (user == null || user.getId() == null) {
            return;
        }
        studentRepository.findByUserId(user.getId()).ifPresent(student -> {
            if (updateStudent(student, nombres, apellidos)) {
                studentRepository.save(student);
            }
        });
        teacherRepository.findByUserId(user.getId()).ifPresent(teacher -> {
            if (updateTeacher(teacher, nombres, apellidos)) {
                teacherRepository.save(teacher);
            }
        });
    }

    private boolean updateStudent(Estudiante student, String nombres, String apellidos) {
        boolean changed = false;
        if (StringUtils.hasText(nombres)) {
            String value = nombres.trim();
            if (!value.equals(student.getFirstName())) {
                student.setFirstName(value);
                changed = true;
            }
        }
        if (StringUtils.hasText(apellidos)) {
            String value = apellidos.trim();
            if (!value.equals(student.getLastName())) {
                student.setLastName(value);
                changed = true;
            }
        }
        return changed;
    }

    private boolean updateTeacher(Docente teacher, String nombres, String apellidos) {
        boolean changed = false;
        if (StringUtils.hasText(nombres)) {
            String value = nombres.trim();
            if (!value.equals(teacher.getFirstName())) {
                teacher.setFirstName(value);
                changed = true;
            }
        }
        if (StringUtils.hasText(apellidos)) {
            String value = apellidos.trim();
            if (!value.equals(teacher.getLastName())) {
                teacher.setLastName(value);
                changed = true;
            }
        }
        return changed;
    }
}
