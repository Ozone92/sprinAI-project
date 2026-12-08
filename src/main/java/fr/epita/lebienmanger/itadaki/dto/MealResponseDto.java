package fr.epita.lebienmanger.itadaki.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Repas analysé avec ses valeurs nutritionnelles, sa photo et l'historique de ses analyses")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MealResponseDto(
        Long id,
        LocalDateTime createdAt,
        String dishName,
        Integer calories,
        Double carbohydrates,
        Double fats,
        Double proteins,
        String aiAnalysisNotes,
        String userFeedback,
        Boolean isCorrected,
        String imageFileName,
        String imageContentType,
        String imageUrl,
        @Schema(description = "Image encodée en Base64 (incluse si includeImageBase64=true)")
        String imageBase64,
        List<MealAnalysisDto> analysisHistory
) {
}
