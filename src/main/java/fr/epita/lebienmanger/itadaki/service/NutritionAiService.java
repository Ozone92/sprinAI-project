package fr.epita.lebienmanger.itadaki.service;

import fr.epita.lebienmanger.itadaki.dto.NutritionAnalysisDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;

public interface NutritionAiService {
    NutritionAnalysisDto analyzeMealImage(byte[] imageBytes, String contentType);
    NutritionAnalysisDto reanalyzeMealImage(
            byte[] imageBytes,
            String contentType,
            Meal previousMeal,
            String userFeedback
    );
}
