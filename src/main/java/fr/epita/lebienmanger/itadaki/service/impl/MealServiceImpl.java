package fr.epita.lebienmanger.itadaki.service.impl;

import fr.epita.lebienmanger.itadaki.dto.DailyStatsDto;
import fr.epita.lebienmanger.itadaki.dto.MealAnalysisDto;
import fr.epita.lebienmanger.itadaki.dto.MealResponseDto;
import fr.epita.lebienmanger.itadaki.dto.NutritionAnalysisDto;
import fr.epita.lebienmanger.itadaki.dto.NutritionStatsResponseDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;
import fr.epita.lebienmanger.itadaki.entity.MealAnalysis;
import fr.epita.lebienmanger.itadaki.exception.InvalidImageException;
import fr.epita.lebienmanger.itadaki.exception.MealNotFoundException;
import fr.epita.lebienmanger.itadaki.repository.MealRepository;
import fr.epita.lebienmanger.itadaki.service.MealService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class MealServiceImpl implements MealService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp",
            "image/gif"
    );

    private final MealRepository mealRepository;
    private final NutritionAiServiceImpl nutritionAiServiceImpl;

    @Transactional
    public MealResponseDto analyzeAndSaveMeal(MultipartFile imageFile) {
        validateImageFile(imageFile);

        byte[] imageBytes;
        try {
            imageBytes = imageFile.getBytes();
        } catch (IOException ex) {
            throw new InvalidImageException("Impossible de lire le fichier image envoyé.");
        }

        String contentType = normalizeContentType(imageFile.getContentType());
        NutritionAnalysisDto analysis = nutritionAiServiceImpl.analyzeMealImage(imageBytes, contentType);

        LocalDateTime now = LocalDateTime.now();
        Meal meal = Meal.builder()
                .createdAt(now)
                .imageData(imageBytes)
                .imageContentType(contentType)
                .dishName(analysis.dishName())
                .calories(analysis.calories())
                .carbohydrates(analysis.carbohydrates())
                .fats(analysis.fats())
                .proteins(analysis.proteins())
                .aiAnalysisNotes(analysis.notes())
                .isCorrected(false)
                .build();

        meal.addAnalysis(MealAnalysis.builder()
                .revisionNumber(1)
                .analyzedAt(now)
                .dishName(analysis.dishName())
                .calories(analysis.calories())
                .carbohydrates(analysis.carbohydrates())
                .fats(analysis.fats())
                .proteins(analysis.proteins())
                .aiAnalysisNotes(analysis.notes())
                .build());

        Meal saved = mealRepository.save(meal);
        return toResponseDto(saved, false);
    }

    @Transactional
    public MealResponseDto correctMeal(Long mealId, String feedback) {
        Meal meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new MealNotFoundException(mealId));

        NutritionAnalysisDto corrected = nutritionAiServiceImpl.reanalyzeMealImage(
                meal.getImageData(),
                meal.getImageContentType(),
                meal,
                feedback
        );

        int nextRevision = meal.getAnalysisHistory().size() + 1;

        meal.setDishName(corrected.dishName());
        meal.setCalories(corrected.calories());
        meal.setCarbohydrates(corrected.carbohydrates());
        meal.setFats(corrected.fats());
        meal.setProteins(corrected.proteins());
        meal.setAiAnalysisNotes(corrected.notes());
        meal.setUserFeedback(feedback.trim());
        meal.setIsCorrected(true);

        meal.addAnalysis(MealAnalysis.builder()
                .revisionNumber(nextRevision)
                .analyzedAt(LocalDateTime.now())
                .dishName(corrected.dishName())
                .calories(corrected.calories())
                .carbohydrates(corrected.carbohydrates())
                .fats(corrected.fats())
                .proteins(corrected.proteins())
                .aiAnalysisNotes(corrected.notes())
                .userFeedback(feedback.trim())
                .build());

        Meal updated = mealRepository.save(meal);
        return toResponseDto(updated, false);
    }

    @Transactional(readOnly = true)
    public List<MealResponseDto> getAllMeals(boolean includeImageBase64) {
        return mealRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(meal -> toResponseDto(meal, includeImageBase64))
                .toList();
    }

    @Transactional(readOnly = true)
    public MealResponseDto getMealById(Long mealId, boolean includeImageBase64) {
        Meal meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new MealNotFoundException(mealId));
        return toResponseDto(meal, includeImageBase64);
    }

    @Transactional(readOnly = true)
    public Meal getMealEntity(Long mealId) {
        return mealRepository.findById(mealId)
                .orElseThrow(() -> new MealNotFoundException(mealId));
    }

    @Transactional
    public void deleteMeal(Long mealId) {
        if (!mealRepository.existsById(mealId)) {
            throw new MealNotFoundException(mealId);
        }
        mealRepository.deleteById(mealId);
    }

    @Transactional(readOnly = true)
    public NutritionStatsResponseDto getNutritionStats() {
        List<Meal> meals = mealRepository.findAll();

        Map<LocalDate, List<Meal>> byDay = new TreeMap<>(Comparator.reverseOrder());
        for (Meal meal : meals) {
            LocalDate day = meal.getCreatedAt().toLocalDate();
            byDay.computeIfAbsent(day, ignored -> new java.util.ArrayList<>()).add(meal);
        }

        List<DailyStatsDto> dailyBreakdown = byDay.entrySet().stream()
                .map(entry -> {
                    List<Meal> dayMeals = entry.getValue();
                    int dayCalories = dayMeals.stream().mapToInt(Meal::getCalories).sum();
                    double dayCarbs = roundOneDecimal(dayMeals.stream().mapToDouble(Meal::getCarbohydrates).sum());
                    double dayFats = roundOneDecimal(dayMeals.stream().mapToDouble(Meal::getFats).sum());
                    double dayProteins = roundOneDecimal(dayMeals.stream().mapToDouble(Meal::getProteins).sum());
                    return new DailyStatsDto(
                            entry.getKey(),
                            dayMeals.size(),
                            dayCalories,
                            dayCarbs,
                            dayFats,
                            dayProteins
                    );
                })
                .toList();

        int totalCalories = meals.stream().mapToInt(Meal::getCalories).sum();
        double totalCarbs = roundOneDecimal(meals.stream().mapToDouble(Meal::getCarbohydrates).sum());
        double totalFats = roundOneDecimal(meals.stream().mapToDouble(Meal::getFats).sum());
        double totalProteins = roundOneDecimal(meals.stream().mapToDouble(Meal::getProteins).sum());
        double averageDailyCalories = dailyBreakdown.isEmpty()
                ? 0.0
                : roundOneDecimal((double) totalCalories / dailyBreakdown.size());

        return new NutritionStatsResponseDto(
                meals.size(),
                averageDailyCalories,
                totalCalories,
                totalCarbs,
                totalFats,
                totalProteins,
                dailyBreakdown
        );
    }

    private void validateImageFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidImageException("Veuillez fournir une image de plat non vide.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            throw new InvalidImageException(
                    "Format de fichier non supporté (" + contentType + "). Formats acceptés : JPEG, PNG, WEBP, GIF."
            );
        }
    }

    private String normalizeContentType(String contentType) {
        if ("image/jpg".equalsIgnoreCase(contentType)) {
            return "image/jpeg";
        }
        return contentType != null ? contentType.toLowerCase() : "image/jpeg";
    }

    private MealResponseDto toResponseDto(Meal meal, boolean includeImageBase64) {
        String base64 = includeImageBase64 && meal.getImageData() != null
                ? Base64.getEncoder().encodeToString(meal.getImageData())
                : null;

        List<MealAnalysisDto> history = meal.getAnalysisHistory().stream()
                .map(a -> new MealAnalysisDto(
                        a.getRevisionNumber(),
                        a.getAnalyzedAt(),
                        a.getDishName(),
                        a.getCalories(),
                        a.getCarbohydrates(),
                        a.getFats(),
                        a.getProteins(),
                        a.getAiAnalysisNotes(),
                        a.getUserFeedback()
                ))
                .toList();

        return new MealResponseDto(
                meal.getId(),
                meal.getCreatedAt(),
                meal.getDishName(),
                meal.getCalories(),
                meal.getCarbohydrates(),
                meal.getFats(),
                meal.getProteins(),
                meal.getAiAnalysisNotes(),
                meal.getUserFeedback(),
                meal.getIsCorrected(),
                meal.getImageContentType(),
                "/api/meals/" + meal.getId() + "/image",
                base64,
                history
        );
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
