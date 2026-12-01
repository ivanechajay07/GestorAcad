package com.gestoracad.service;

import com.gestoracad.dto.DtoActaPreview;
import com.gestoracad.dto.DtoAsistenciaEstudiante;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoEntregaRequest;
import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.dto.DtoEstadoCuenta;
import com.gestoracad.dto.DtoJustificacionAsistencia;
import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoSolicitudJustificacion;
import com.gestoracad.dto.DtoTrabajoCurso;

import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Contrato de portales acotados por la identidad de la cuenta.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioPortalAcademico {

    DtoPortalEstudiante getStudentSummary();

    List<DtoPortalEstudiante.Curso> getStudentHistory();

    List<DtoAsistenciaEstudiante> getStudentAttendance(Long sectionId);

    DtoJustificacionAsistencia requestAttendanceJustification(Long attendanceId,
                                                              DtoSolicitudJustificacion dto,
                                                              MultipartFile file,
                                                              String clientIp, String userAgent);

    List<DtoComunicado> getStudentAnnouncements();

    DtoComunicado markAnnouncementRead(Long announcementId);

    DtoTrabajoCurso getStudentCoursework();

    DtoEntregaTarea submitTask(Long taskId, DtoEntregaRequest dto, MultipartFile file);

    DtoEstadoCuenta getStudentAccount();

    DtoActaPreview getTeacherActaPreview(Long sectionId);

    DtoPortalDocente getTeacherSummary();
}
