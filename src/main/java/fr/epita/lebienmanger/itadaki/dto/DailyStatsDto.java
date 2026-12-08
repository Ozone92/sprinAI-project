package fr.epita.lebienmanger.itadaki.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

@Schema(description = "Totaux nutritionnels cumulés pour une journée")
public record DailyStatsDto(
        LocalDate date,
        long mealCount,
        int totalCalories,
        double totalCarbohydrates,
        double totalFats,
        double totalProteins
) {
}
