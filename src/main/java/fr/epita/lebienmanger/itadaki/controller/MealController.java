package fr.epita.lebienmanger.itadaki.controller;

import fr.epita.lebienmanger.itadaki.dto.MealCorrectionRequestDto;
import fr.epita.lebienmanger.itadaki.dto.MealResponseDto;
import fr.epita.lebienmanger.itadaki.dto.NutritionStatsResponseDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;
import fr.epita.lebienmanger.itadaki.service.MealService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/meals")
@RequiredArgsConstructor
@Tag(name = "Repas & Nutrition", description = "Analyse multimodale de photos de plats, corrections utilisateur, historique et statistiques")
public class MealController {

    private final MealService mealService;

    @Operation(
            summary = "Analyser la photo d'un plat",
            description = "Envoie une photo de plat à Ollama via Spring AI pour estimer le nom du plat, les calories et les macronutriments, puis enregistre l'analyse en base H2."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Plat analysé et sauvegardé avec succès"),
            @ApiResponse(responseCode = "400", description = "Fichier image manquant ou format non supporté"),
            @ApiResponse(responseCode = "502", description = "Erreur lors de la communication ou de l'analyse par Ollama")
    })
    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MealResponseDto> analyzeMeal(
            @Parameter(
                    description = "Photo du plat (JPEG, PNG, WEBP ou GIF, max 10 Mo)",
                    required = true,
                    content = @Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE)
            )
            @RequestParam("image") MultipartFile image
    ) {
        MealResponseDto created = mealService.analyzeAndSaveMeal(image);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @Operation(
            summary = "Corriger l'analyse d'un plat",
            description = "Relance une nouvelle analyse auprès d'Ollama en lui transmettant la photo d'origine, l'analyse précédente et les précisions de l'utilisateur."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Analyse corrigée et mise à jour avec succès"),
            @ApiResponse(responseCode = "400", description = "Feedback invalide ou vide"),
            @ApiResponse(responseCode = "404", description = "Repas introuvable"),
            @ApiResponse(responseCode = "502", description = "Erreur lors de la réanalyse par Ollama")
    })
    @PostMapping("/{id}/correct")
    public ResponseEntity<MealResponseDto> correctMeal(
            @Parameter(description = "Identifiant du repas à corriger", required = true)
            @PathVariable Long id,
            @Valid @RequestBody MealCorrectionRequestDto request
    ) {
        MealResponseDto updated = mealService.correctMeal(id, request.feedback());
        return ResponseEntity.ok(updated);
    }

    @Operation(
            summary = "Consulter l'historique des repas",
            description = "Retourne tous les repas analysés du plus récent au plus ancien avec leurs valeurs nutritionnelles, URL de photo et historique des analyses."
    )
    @GetMapping
    public ResponseEntity<List<MealResponseDto>> getAllMeals(
            @Parameter(description = "Inclure l'image encodée en Base64 dans la réponse JSON (false par défaut)")
            @RequestParam(defaultValue = "false") boolean includeImageBase64
    ) {
        return ResponseEntity.ok(mealService.getAllMeals(includeImageBase64));
    }

    @Operation(
            summary = "Consulter un repas par son identifiant",
            description = "Retourne le détail d'un repas spécifique ainsi que toutes ses révisions d'analyse."
    )
    @GetMapping("/{id}")
    public ResponseEntity<MealResponseDto> getMealById(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean includeImageBase64
    ) {
        return ResponseEntity.ok(mealService.getMealById(id, includeImageBase64));
    }

    @Operation(
            summary = "Récupérer la photo d'un repas",
            description = "Retourne le flux binaire de l'image associée au repas avec son Content-Type d'origine."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Image du plat",
            content = @Content(schema = @Schema(type = "string", format = "binary"))
    )
    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> getMealImage(@PathVariable Long id) {
        MealResponseDto meal = mealService.getMealById(id, true);
        MediaType mediaType = MediaType.parseMediaType(meal.imageContentType());
        var image = Base64.getDecoder().decode(meal.imageBase64());
        return ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS))
                .body(image);
    }

    @Operation(
            summary = "Supprimer un repas",
            description = "Supprime un repas et son historique d'analyses de la base de données."
    )
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMeal(@PathVariable Long id) {
        mealService.deleteMeal(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(
            summary = "Statistiques d'évolution nutritionnelle",
            description = "Retourne le cumul global ainsi que le détail par jour des calories, glucides, lipides et protéines consommés."
    )
    @GetMapping("/stats")
    public ResponseEntity<NutritionStatsResponseDto> getNutritionStats() {
        return ResponseEntity.ok(mealService.getNutritionStats());
    }
}