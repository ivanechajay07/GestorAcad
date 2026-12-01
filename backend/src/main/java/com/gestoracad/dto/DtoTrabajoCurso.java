package com.gestoracad.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Materiales y tareas visibles para un estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoTrabajoCurso {

    private List<DtoMaterial> materials = new ArrayList<>();
    private List<DtoTarea> tasks = new ArrayList<>();

    public List<DtoMaterial> getMaterials() { return materials; }
    public void setMaterials(List<DtoMaterial> materials) { this.materials = materials; }
    public List<DtoTarea> getTasks() { return tasks; }
    public void setTasks(List<DtoTarea> tasks) { this.tasks = tasks; }
}
