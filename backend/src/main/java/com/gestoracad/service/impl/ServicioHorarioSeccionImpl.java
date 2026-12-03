package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoHorarioDetalle;
import com.gestoracad.dto.DtoHorarioSeccion;
import com.gestoracad.entity.HorarioSeccion;
import com.gestoracad.entity.Seccion;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorHorarioSeccion;
import com.gestoracad.repository.RepositorioHorarioSeccion;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioHorarioSeccion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Implementación de horarios estructurados con detección de choques por
 * sección, docente y aula.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioHorarioSeccionImpl implements ServicioHorarioSeccion {

    private static final String MODULE = "SECCION";
    private static final String ENTITY = "tb_seccion_horarios";
    private static final int SUMMARY_MAX_LENGTH = 255;
    private static final Map<String, Integer> WEEK_ORDER = Map.of(
            "LUNES", 1,
            "MARTES", 2,
            "MIERCOLES", 3,
            "JUEVES", 4,
            "VIERNES", 5,
            "SABADO", 6,
            "DOMINGO", 7);

    private final RepositorioHorarioSeccion scheduleRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioPeriodoAcademico periodRepository;
    private final MapeadorHorarioSeccion scheduleMapper;
    private final ServicioAuditoria auditService;

    public ServicioHorarioSeccionImpl(RepositorioHorarioSeccion scheduleRepository,
                                      RepositorioSeccion sectionRepository,
                                      RepositorioPeriodoAcademico periodRepository,
                                      MapeadorHorarioSeccion scheduleMapper,
                                      ServicioAuditoria auditService) {
        this.scheduleRepository = scheduleRepository;
        this.sectionRepository = sectionRepository;
        this.periodRepository = periodRepository;
        this.scheduleMapper = scheduleMapper;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoHorarioSeccion> getSchedules(Long sectionId) {
        ensureSection(sectionId);
        return scheduleRepository.findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(sectionId)
                .stream()
                .map(scheduleMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoHorarioDetalle> getTeacherSchedules(Long teacherId, Long periodId) {
        return scheduleRepository.findActiveByTeacherAndPeriod(teacherId, periodId)
                .stream()
                .sorted(Comparator
                        .comparingInt((HorarioSeccion h) -> WEEK_ORDER.getOrDefault(h.getDay(), 99))
                        .thenComparing(HorarioSeccion::getStartTime))
                .map(this::toDetail)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public void validateSectionSchedules(Long sectionId, Long newTeacherId,
                                         Long newPeriodId, String newClassroom) {
        List<HorarioSeccion> blocks = scheduleRepository
                .findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(sectionId);
        for (HorarioSeccion block : blocks) {
            List<HorarioSeccion> overlaps = scheduleRepository.findOverlapping(
                    newPeriodId, block.getDay(), block.getStartTime(), block.getEndTime());
            for (HorarioSeccion other : overlaps) {
                if (other.getSection().getId().equals(sectionId)) {
                    continue;
                }
                if (newTeacherId != null && other.getSection().getTeacher() != null
                        && newTeacherId.equals(other.getSection().getTeacher().getId())) {
                    throw new ExcepcionApi("El nuevo docente ya tiene una sección en ese horario ("
                            + other.getSection().getCourse().getCode() + "-"
                            + other.getSection().getCode() + ", "
                            + block.getDay() + " " + format(block.getStartTime())
                            + "-" + format(block.getEndTime()) + ").");
                }
                if (sameClassroom(newClassroom, other.getClassroom())) {
                    throw new ExcepcionApi("El aula '" + newClassroom
                            + "' ya está ocupada en ese horario por "
                            + other.getSection().getCourse().getCode() + "-"
                            + other.getSection().getCode() + ".");
                }
            }
        }
    }

    @Override
    @Transactional
    public DtoHorarioSeccion addSchedule(Long sectionId, DtoHorarioSeccion dto, String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        if (!section.isActive()) {
            throw new ExcepcionApi("No se puede agregar horario a una sección desactivada");
        }
        if (section.getPeriod() == null || !section.getPeriod().isActive()) {
            throw new ExcepcionApi("No se puede agregar horario a una sección de un periodo desactivado");
        }
        if (dto.getStartTime() == null || dto.getEndTime() == null
                || !dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new ExcepcionApi("La hora de fin debe ser posterior a la hora de inicio");
        }
        // Serializa las altas del mismo periodo para evitar dobles reservas
        // cuando dos usuarios guardan bloques simultáneamente.
        periodRepository.findByIdForUpdate(section.getPeriod().getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Periodo académico", "id", section.getPeriod().getId()));
        String day = dto.getDay() == null ? "" : dto.getDay().toUpperCase(Locale.ROOT).trim();
        LocalTime start = dto.getStartTime();
        LocalTime end = dto.getEndTime();
        String classroom = normalizeClassroom(dto.getClassroom());

        boolean duplicate = scheduleRepository
                .findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(sectionId)
                .stream()
                .anyMatch(h -> h.getDay().equalsIgnoreCase(day) && h.getStartTime().equals(start));
        if (duplicate) {
            throw new ExcepcionApi("La sección ya tiene un bloque que inicia a esa hora el " + day);
        }

        List<HorarioSeccion> overlaps = scheduleRepository.findOverlapping(
                section.getPeriod().getId(), day, start, end);
        for (HorarioSeccion other : overlaps) {
            if (other.getSection().getId().equals(sectionId)) {
                throw new ExcepcionApi("La sección ya tiene un bloque que se cruza el " + day
                        + " entre " + format(start) + " y " + format(end));
            }
            if (section.getTeacher() != null && other.getSection().getTeacher() != null
                    && section.getTeacher().getId().equals(other.getSection().getTeacher().getId())) {
                throw new ExcepcionApi("El docente ya tiene una sección en ese horario ("
                        + other.getSection().getCourse().getCode() + "-" + other.getSection().getCode() + ")");
            }
            if (sameClassroom(classroom, other.getClassroom())) {
                throw new ExcepcionApi("El aula '" + classroom
                        + "' está ocupada en ese horario por "
                        + other.getSection().getCourse().getCode() + "-" + other.getSection().getCode());
            }
        }

        HorarioSeccion entity = new HorarioSeccion();
        entity.setSection(section);
        entity.setDay(day);
        entity.setStartTime(start);
        entity.setEndTime(end);
        entity.setClassroom(classroom);
        entity.setActive(true);
        HorarioSeccion saved = scheduleRepository.save(entity);
        syncSectionText(section);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, MODULE,
                "Horario agregado a " + section.getCourse().getCode() + "-" + section.getCode()
                        + ": " + day + " " + format(start) + "-" + format(end),
                "/api/v1/sections/" + sectionId + "/schedules", "POST", clientIp, "SUCCESS", userAgent,
                ENTITY, saved.getId());

        return scheduleMapper.toDto(saved);
    }

    @Override
    @Transactional
    public void removeSchedule(Long sectionId, Long scheduleId, String clientIp, String userAgent) {
        Seccion section = ensureSection(sectionId);
        HorarioSeccion entity = scheduleRepository.findByIdAndSectionId(scheduleId, sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Horario", "id", scheduleId));
        // Se elimina físicamente para poder reutilizar la misma franja. El
        // historial queda registrado en la auditoría.
        scheduleRepository.delete(entity);
        syncSectionText(section);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, MODULE,
                "Horario retirado de " + section.getCourse().getCode() + "-" + section.getCode(),
                "/api/v1/sections/" + sectionId + "/schedules/" + scheduleId, "DELETE", clientIp,
                "SUCCESS", userAgent, ENTITY, scheduleId);
    }

    private void syncSectionText(Seccion section) {
        List<HorarioSeccion> schedules = scheduleRepository
                .findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(section.getId())
                .stream()
                .sorted(Comparator
                        .comparingInt((HorarioSeccion h) -> WEEK_ORDER.getOrDefault(h.getDay(), 99))
                        .thenComparing(HorarioSeccion::getStartTime))
                .toList();
        String summary = schedules.stream()
                .map(h -> abbreviate(h.getDay()) + " " + format(h.getStartTime()) + "-" + format(h.getEndTime()))
                .collect(Collectors.joining(" · "));
        if (summary.length() > SUMMARY_MAX_LENGTH) {
            summary = summary.substring(0, SUMMARY_MAX_LENGTH - 1) + "…";
        }
        section.setSchedule(summary.isBlank() ? null : summary);
        sectionRepository.save(section);
    }

    private DtoHorarioDetalle toDetail(HorarioSeccion schedule) {
        DtoHorarioDetalle dto = new DtoHorarioDetalle();
        dto.setId(schedule.getId());
        dto.setDay(schedule.getDay());
        dto.setStartTime(schedule.getStartTime());
        dto.setEndTime(schedule.getEndTime());
        dto.setClassroom(schedule.getClassroom());
        Seccion section = schedule.getSection();
        if (section != null) {
            dto.setSectionId(section.getId());
            dto.setSectionCode(section.getCode());
            if (section.getCourse() != null) {
                dto.setCourseCode(section.getCourse().getCode());
                dto.setCourseName(section.getCourse().getName());
            }
            if (section.getPeriod() != null) {
                dto.setPeriodCode(section.getPeriod().getCode());
            }
            if (section.getTeacher() != null) {
                dto.setTeacherId(section.getTeacher().getId());
                dto.setTeacherName(section.getTeacher().getFirstName() + " " + section.getTeacher().getLastName());
            }
        }
        return dto;
    }

    private String normalizeClassroom(String classroom) {
        if (classroom == null) {
            return null;
        }
        String normalized = classroom.trim().replaceAll("\\s+", " ");
        return normalized.isBlank() ? null : normalized;
    }

    private Seccion ensureSection(Long sectionId) {
        return sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
    }

    private boolean sameClassroom(String first, String second) {
        return first != null && second != null
                && !first.isBlank() && !second.isBlank()
                && first.trim().equalsIgnoreCase(second.trim());
    }

    private String format(LocalTime time) {
        return String.format("%02d:%02d", time.getHour(), time.getMinute());
    }

    private String abbreviate(String day) {
        return switch (day) {
            case "LUNES" -> "LUN";
            case "MARTES" -> "MAR";
            case "MIERCOLES" -> "MIÉ";
            case "JUEVES" -> "JUE";
            case "VIERNES" -> "VIE";
            case "SABADO" -> "SÁB";
            case "DOMINGO" -> "DOM";
            default -> day;
        };
    }
}
