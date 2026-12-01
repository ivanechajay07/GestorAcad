package com.gestoracad.dto;

import java.time.LocalDateTime;

/**
 * Resultado del guardado por lote del libro de notas. Incluye la matriz
 * recalculada por el servidor para evitar una segunda consulta.
 */
public class DtoLibroNotasActualizado {

    private int created;
    private int updated;
    private int cleared;
    private int reactivated;
    private int unchanged;
    private LocalDateTime savedAt;
    private DtoLibroNotas gradebook;

    public int getCreated() { return created; }
    public void setCreated(int created) { this.created = created; }
    public int getUpdated() { return updated; }
    public void setUpdated(int updated) { this.updated = updated; }
    public int getCleared() { return cleared; }
    public void setCleared(int cleared) { this.cleared = cleared; }
    public int getReactivated() { return reactivated; }
    public void setReactivated(int reactivated) { this.reactivated = reactivated; }
    public int getUnchanged() { return unchanged; }
    public void setUnchanged(int unchanged) { this.unchanged = unchanged; }
    public LocalDateTime getSavedAt() { return savedAt; }
    public void setSavedAt(LocalDateTime savedAt) { this.savedAt = savedAt; }
    public DtoLibroNotas getGradebook() { return gradebook; }
    public void setGradebook(DtoLibroNotas gradebook) { this.gradebook = gradebook; }
}
