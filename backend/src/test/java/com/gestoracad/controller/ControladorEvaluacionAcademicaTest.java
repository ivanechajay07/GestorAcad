package com.gestoracad.controller;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.service.ServicioEvaluacionAcademica;
import com.gestoracad.service.ServicioSolicitudesDocente;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifica que el cierre administrativo del acta use el flujo firmado.
 */
@ExtendWith(MockitoExtension.class)
class ControladorEvaluacionAcademicaTest {

    @Mock private ServicioEvaluacionAcademica evaluationService;
    @Mock private ServicioSolicitudesDocente requestService;

    @Test
    void cierreAdministrativoDelegaEnElServicioFirmado() {
        ControladorEvaluacionAcademica controller =
                new ControladorEvaluacionAcademica(evaluationService, requestService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("User-Agent", "JUnit");

        DtoActa signed = new DtoActa();
        signed.setSectionId(1L);
        signed.setStatus("CERRADA");
        signed.setSignatureHash("a".repeat(64));
        signed.setSignedBy("coordinacion");
        when(requestService.cerrarActaFirmada(1L, "127.0.0.1", "JUnit")).thenReturn(signed);

        ResponseEntity<DtoRespuestaApi<DtoActa>> response = controller.closeActa(1L, request);

        assertNotNull(response.getBody());
        assertEquals("Acta cerrada y firmada correctamente", response.getBody().getMessage());
        assertEquals(64, response.getBody().getData().getSignatureHash().length());
        verify(requestService).cerrarActaFirmada(1L, "127.0.0.1", "JUnit");
        verify(evaluationService, never()).closeActa(any(), any(), any());
    }
}
