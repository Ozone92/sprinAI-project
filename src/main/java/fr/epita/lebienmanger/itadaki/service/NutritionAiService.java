package fr.epita.lebienmanger.itadaki.service;

import fr.epita.lebienmanger.itadaki.dto.NutritionAnalysisDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;

public interface NutritionAiService {
    /**
     * Analyze a picture and return its nutrition values.
     * @param imageBytes - The image to analyze as an array of bytes.
     * @param contentType - The type of the image (image/jpeg)
     * @return - The analysis of the image.
     */
    NutritionAnalysisDto analyzeMealImage(byte[] imageBytes, String contentType);

    /**
     * Analyze an already send image with new user feedback.
     * @param imageBytes - The original meal image.
     * @param contentType - The type of the image (image/jpeg)
     * @param previousMeal - The previous meal analyses.
     * @param userFeedback - The feedback from the user.
     * @return - The new analyses based on user feedback.
     */
    NutritionAnalysisDto reanalyzeMealImage(
            byte[] imageBytes,
            String contentType,
            Meal previousMeal,
            String userFeedback
    );
}
