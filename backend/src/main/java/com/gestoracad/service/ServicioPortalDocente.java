package com.gestoracad.service;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoArchivoDescarga;
import com.gestoracad.dto.DtoAsistencia;
import com.gestoracad.dto.DtoCalificacion;
import com.gestoracad.dto.DtoCalificacionEntrega;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoComunicadoRequest;
import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.dto.DtoEvaluacion;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.dto.DtoJustificacionAsistencia;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoLibroNotasActualizado;
import com.gestoracad.dto.DtoMaterial;
import com.gestoracad.dto.DtoMaterialRequest;
import com.gestoracad.dto.DtoRegistroAuditoria;
import com.gestoracad.dto.DtoResolucionJustificacion;
import com.gestoracad.dto.DtoSeccionDocente;
import com.gestoracad.dto.DtoTarea;
import com.gestoracad.dto.DtoTareaRequest;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrato del portal operativo del docente.
 * Todas las operaciones validan que la sección pertenezca al docente autenticado.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioPortalDocente {

    DtoSeccionDocente getSection(Long sectionId);

    List<DtoEvaluacion> getEvaluations(Long sectionId);

    DtoEvaluacion createEvaluation(Long sectionId, DtoEvaluacion dto, String clientIp, String userAgent);

    DtoEvaluacion updateEvaluation(Long evaluationId, DtoEvaluacion dto, String clientIp, String userAgent);

    void publishEvaluation(Long evaluationId, boolean published, String clientIp, String userAgent);

    List<DtoCalificacion> getGrades(Long evaluationId);

    void saveGrades(Long evaluationId, List<DtoCalificacion> grades, String clientIp, String userAgent);

    DtoLibroNotas getGradebook(Long sectionId);

    DtoArchivoDescarga exportGradebookXlsx(Long sectionId, String clientIp, String userAgent);

    DtoLibroNotasActualizado saveGradebook(Long sectionId, DtoGuardarLibroNotas dto,
                                           String clientIp, String userAgent);

    List<DtoAsistencia> getAttendance(Long sectionId, LocalDate date);

    List<DtoAsistencia> getAttendanceHistory(Long sectionId);

    List<DtoJustificacionAsistencia> getJustifications(Long sectionId);

    DtoJustificacionAsistencia resolveJustification(Long justificationId,
                                                    DtoResolucionJustificacion dto,
                                                    String clientIp, String userAgent);

    List<DtoComunicado> getAnnouncements(Long sectionId);

    DtoComunicado createAnnouncement(Long sectionId, DtoComunicadoRequest dto,
                                     String clientIp, String userAgent);

    DtoComunicado updateAnnouncement(Long announcementId, DtoComunicadoRequest dto,
                                     String clientIp, String userAgent);

    void deleteAnnouncement(Long announcementId, String clientIp, String userAgent);

    List<DtoMaterial> getMaterials(Long sectionId);

    DtoMaterial createMaterial(Long sectionId, DtoMaterialRequest dto, MultipartFile file,
                               String clientIp, String userAgent);

    DtoMaterial updateMaterial(Long materialId, DtoMaterialRequest dto,
                               String clientIp, String userAgent);

    void deleteMaterial(Long materialId, String clientIp, String userAgent);

    List<DtoTarea> getTasks(Long sectionId);

    DtoTarea createTask(Long sectionId, DtoTareaRequest dto,
                        String clientIp, String userAgent);

    DtoTarea updateTask(Long taskId, DtoTareaRequest dto,
                        String clientIp, String userAgent);

    void deleteTask(Long taskId, String clientIp, String userAgent);

    List<DtoEntregaTarea> getTaskSubmissions(Long taskId);

    List<DtoRegistroAuditoria> getSectionHistory(Long sectionId);

    DtoEntregaTarea gradeSubmission(Long submissionId, DtoCalificacionEntrega dto,
                                    String clientIp, String userAgent);

    void saveAttendance(Long sectionId, LocalDate date, List<DtoAsistencia> attendance,
                        String clientIp, String userAgent);

    DtoActa getActa(Long sectionId);

    void deleteEvaluation(Long evaluationId, String clientIp, String userAgent);
}
