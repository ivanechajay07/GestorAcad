package com.gestoracad.repository;

import com.gestoracad.entity.MensajeDirecto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RepositorioMensajeDirecto extends JpaRepository<MensajeDirecto, Long> {

    List<MensajeDirecto> findBySectionIdAndTeacherIdAndActiveTrueOrderByCreatedAtAsc(Long sectionId, Long teacherId);

    List<MensajeDirecto> findBySectionIdAndTeacherIdAndStudentIdAndActiveTrueOrderByCreatedAtAsc(
            Long sectionId, Long teacherId, Long studentId);

    List<MensajeDirecto> findByStudentIdAndActiveTrueOrderByCreatedAtDesc(Long studentId);
}
