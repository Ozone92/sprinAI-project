package fr.epita.lebienmanger.itadaki.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Synthèse de l'évolution de la consommation nutritionnelle")
public record NutritionStatsResponseDto(
        long totalMeals,
        double averageDailyCalories,
        int totalCalories,
        double totalCarbohydrates,
        double totalFats,
        double totalProteins,
        List<DailyStatsDto> dailyBreakdown
) {
}
