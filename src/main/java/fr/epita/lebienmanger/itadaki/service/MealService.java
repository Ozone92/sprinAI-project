package fr.epita.lebienmanger.itadaki.service;

import fr.epita.lebienmanger.itadaki.dto.MealResponseDto;
import fr.epita.lebienmanger.itadaki.dto.NutritionStatsResponseDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface MealService {
    /**
     * Send the image to Ollama to be analyzed and get the result.
     * @param imageFile - The Image to analyze.
     * @return - Food composition and name.
     */
    MealResponseDto analyzeAndSaveMeal(MultipartFile imageFile);

    /**
     * Send the image and the user feedback to eb analyze again by Ollama.
     * @param mealId - The id of the meal from the database.
     * @param feedback - The user feedback.
     * @return - The response adjusted.
     */
    MealResponseDto correctMeal(Long mealId, String feedback);

    /**
     * Get all the meals from the database.
     * @param includeImageBase64 - Boolean if there is the encoded image in the response.
     * @return - Data of all meals.
     */
    List<MealResponseDto> getAllMeals(boolean includeImageBase64);

    /**
     * Get a meal by its id.
     * @param mealId - The meal id to get.
     * @param includeImageBase64 - If the response should include the encoded image.
     * @return - Data of the meal.
     */
    MealResponseDto getMealById(Long mealId, boolean includeImageBase64);

    /**
     * Delete a meal by its id.
     * @param mealId - Id of the meal to delete.
     */
    void deleteMeal(Long mealId);

    /**
     * Return the total nutrition values and the daily breakdown.
     * @return - An object with total and daily nutrition values.
     */
    NutritionStatsResponseDto getNutritionStats();
}
