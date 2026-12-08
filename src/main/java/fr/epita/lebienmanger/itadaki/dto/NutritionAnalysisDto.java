package fr.epita.lebienmanger.itadaki.dto;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record NutritionAnalysisDto(
        @JsonPropertyDescription("Nom court et précis du plat identifié en français")
        String dishName,

        @JsonPropertyDescription("Estimation totale des calories en kcal (entier >= 0)")
        Integer calories,

        @JsonPropertyDescription("Estimation des glucides en grammes (nombre décimal >= 0)")
        Double carbohydrates,

        @JsonPropertyDescription("Estimation des lipides en grammes (nombre décimal >= 0)")
        Double fats,

        @JsonPropertyDescription("Estimation des protéines en grammes (nombre décimal >= 0)")
        Double proteins,

        @JsonPropertyDescription("Résumé détaillé des ingrédients détectés, portions estimées et conseils nutritionnels")
        String notes
) {
}
