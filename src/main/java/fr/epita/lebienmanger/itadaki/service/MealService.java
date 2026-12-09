package fr.epita.lebienmanger.itadaki.service;

import fr.epita.lebienmanger.itadaki.dto.MealResponseDto;
import fr.epita.lebienmanger.itadaki.dto.NutritionStatsResponseDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface MealService {
    MealResponseDto analyzeAndSaveMeal(MultipartFile imageFile);
    MealResponseDto correctMeal(Long mealId, String feedback);
    List<MealResponseDto> getAllMeals(boolean includeImageBase64);
    MealResponseDto getMealById(Long mealId, boolean includeImageBase64);
    Meal getMealEntity(Long mealId);
    void deleteMeal(Long mealId);
    NutritionStatsResponseDto getNutritionStats();
}
