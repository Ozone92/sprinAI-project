package fr.epita.lebienmanger.itadaki.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Indications de l'utilisateur pour corriger l'analyse nutritionnelle d'un plat")
public record MealCorrectionRequestDto(
        @Schema(
                description = "Précisions sur les ingrédients, quantités ou erreurs de l'analyse précédente",
                example = "Ce n'est pas du poulet mais du tofu, et il y a environ 150g de riz basmati."
        )
        @NotBlank(message = "Le feedback utilisateur ne peut pas être vide.")
        @Size(max = 2000, message = "Le feedback utilisateur ne doit pas dépasser 2000 caractères.")
        String feedback
) {
}
