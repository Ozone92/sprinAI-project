package fr.epita.lebienmanger.itadaki.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Détail d'une révision d'analyse IA pour un repas")
public record MealAnalysisDto(
        Integer revisionNumber,
        LocalDateTime analyzedAt,
        String dishName,
        Integer calories,
        Double carbohydrates,
        Double fats,
        Double proteins,
        String aiAnalysisNotes,
        String userFeedback
) {
}
