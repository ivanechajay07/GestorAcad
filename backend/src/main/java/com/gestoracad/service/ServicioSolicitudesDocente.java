package com.gestoracad.service;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoCambioNotaRequest;
import com.gestoracad.dto.DtoRectificacionActaRequest;
import com.gestoracad.dto.DtoResolucionRevisionNota;
import com.gestoracad.dto.DtoResolucionSolicitudDocente;
import com.gestoracad.dto.DtoRevisionNotaRequest;
import com.gestoracad.dto.DtoSolicitudDocente;

import java.util.List;

public interface ServicioSolicitudesDocente {

    DtoSolicitudDocente createGradeChange(Long evaluationId, Long studentId,
                                          DtoCambioNotaRequest dto, String clientIp, String userAgent);

    DtoSolicitudDocente createActaRectification(Long sectionId,
                                                DtoRectificacionActaRequest dto,
                                                String clientIp, String userAgent);

    DtoSolicitudDocente createActaClosureRequest(Long sectionId,
                                                 DtoRectificacionActaRequest dto,
                                                 String clientIp, String userAgent);

    DtoSolicitudDocente createReviewRequest(Long evaluationId, DtoRevisionNotaRequest dto,
                                            String clientIp, String userAgent);

    List<DtoSolicitudDocente> getSectionRequests(Long sectionId);

    List<DtoSolicitudDocente> getSectionGradeReviews(Long sectionId);

    List<DtoSolicitudDocente> getStudentReviewRequests();

    List<DtoSolicitudDocente> listRequests();

    DtoSolicitudDocente resolveRequest(Long requestId, DtoResolucionSolicitudDocente dto,
                                       String clientIp, String userAgent);

    DtoSolicitudDocente resolveGradeReview(Long requestId, DtoResolucionRevisionNota dto,
                                           String clientIp, String userAgent);

    DtoActa cerrarActaFirmada(Long sectionId, String clientIp, String userAgent);
}
