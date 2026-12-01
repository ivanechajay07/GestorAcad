package com.gestoracad.dto;

import jakarta.validation.constraints.Size;

/**
 * Datos de la entrega enviada por un estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoEntregaRequest {

    @Size(max = 2000, message = "El contenido no puede exceder 2000 caracteres")
    private String content;

    @Size(max = 500, message = "El enlace no puede exceder 500 caracteres")
    private String link;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getLink() { return link; }
    public void setLink(String link) { this.link = link; }
}
