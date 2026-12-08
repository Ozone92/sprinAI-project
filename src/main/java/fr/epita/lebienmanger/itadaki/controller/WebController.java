package fr.epita.lebienmanger.itadaki.controller;

import fr.epita.lebienmanger.itadaki.dto.MealResponseDto;
import fr.epita.lebienmanger.itadaki.service.MealService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class WebController {

    private final MealService mealService;

    @Value("${spring.ai.ollama.chat.options.model:llama3.2-vision}")
    private String ollamaModel;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("meals", mealService.getAllMeals(false));
        model.addAttribute("stats", mealService.getNutritionStats());
        model.addAttribute("ollamaModel", ollamaModel);
        return "index";
    }

    @PostMapping("/web/meals/analyze")
    public String analyzeMeal(
            @RequestParam("image") MultipartFile image,
            RedirectAttributes redirectAttributes
    ) {
        try {
            MealResponseDto meal = mealService.analyzeAndSaveMeal(image);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Plat analysé : " + meal.dishName() + " (" + meal.calories() + " kcal)."
            );
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/web/meals/{id}/correct")
    public String correctMeal(
            @PathVariable Long id,
            @RequestParam("feedback") String feedback,
            RedirectAttributes redirectAttributes
    ) {
        if (feedback == null || feedback.isBlank()) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Veuillez saisir une indication avant de relancer l'analyse."
            );
            return "redirect:/";
        }
        try {
            MealResponseDto updated = mealService.correctMeal(id, feedback);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Analyse mise à jour : " + updated.dishName() + " (" + updated.calories() + " kcal)."
            );
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/web/meals/{id}/delete")
    public String deleteMeal(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            mealService.deleteMeal(id);
            redirectAttributes.addFlashAttribute("successMessage", "Repas supprimé de l'historique.");
        } catch (Exception ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/";
    }
}
