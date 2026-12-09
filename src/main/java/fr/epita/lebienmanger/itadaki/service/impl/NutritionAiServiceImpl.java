package fr.epita.lebienmanger.itadaki.service.impl;

import fr.epita.lebienmanger.itadaki.dto.NutritionAnalysisDto;
import fr.epita.lebienmanger.itadaki.entity.Meal;
import fr.epita.lebienmanger.itadaki.exception.AiAnalysisException;
import fr.epita.lebienmanger.itadaki.service.NutritionAiService;
import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;

@Service
@Slf4j
public class NutritionAiServiceImpl implements NutritionAiService {

    private static final String SYSTEM_PROMPT = """
            Tu es un nutritionniste expert spécialisé dans l'analyse visuelle de plats pour l'application Itadaki.
            Ta mission est d'identifier le plat visible sur la photo, d'estimer les portions et de calculer
            les valeurs nutritionnelles réalistes (calories en kcal, glucides en g, lipides en g, protéines en g).
            Règles strictes :
            - Réponds UNIQUEMENT par un objet JSON valide respectant exactement le schéma demandé, sans aucun texte avant ou après.
            - Rédige les champs textuels (`dishName` et `notes`) en français.
            - Assure la cohérence calorique approximative : calories ≈ 4 × glucides + 4 × protéines + 9 × lipides.
            - Tous les nombres doivent être positifs ou nuls.
            """;

    private final ChatClient chatClient;
    private final BeanOutputConverter<NutritionAnalysisDto> outputConverter;

    public NutritionAiServiceImpl(ChatClient chatClient) {
        this.chatClient = chatClient;
        this.outputConverter = new BeanOutputConverter<>(NutritionAnalysisDto.class);
    }

    public NutritionAnalysisDto analyzeMealImage(byte[] imageBytes, String contentType) {
        String userPrompt = """
                Analyse cette photo de plat en détail.
                Identifie le nom du plat, les ingrédients visibles, les portions estimées et calcule les valeurs nutritionnelles totales.
                Respecte strictement ce format JSON :
                %s
                """.formatted(outputConverter.getFormat());

        return executeMultimodalAnalysis(imageBytes, contentType, userPrompt, "initiale", null);
    }

    public NutritionAnalysisDto reanalyzeMealImage(
            byte[] imageBytes,
            String contentType,
            Meal previousMeal,
            String userFeedback
    ) {
        String userPrompt = """
                Voici la photo d'origine d'un plat que tu avais précédemment analysé ainsi :
                - Nom du plat précédent : %s
                - Calories estimées : %d kcal
                - Glucides : %.1f g
                - Lipides : %.1f g
                - Protéines : %.1f g
                - Notes précédentes : %s

                L'utilisateur a apporté la correction suivante :
                "%s"

                Réanalyse la photo en tenant impérativement compte des précisions de l'utilisateur pour corriger
                le nom du plat, les ingrédients, les calories et les macronutriments.
                Explique brièvement dans `notes` les ajustements effectués.
                Respecte strictement ce format JSON :
                %s
                """.formatted(
                previousMeal.getDishName(),
                previousMeal.getCalories(),
                previousMeal.getCarbohydrates(),
                previousMeal.getFats(),
                previousMeal.getProteins(),
                previousMeal.getAiAnalysisNotes() != null ? previousMeal.getAiAnalysisNotes() : "Aucune note",
                userFeedback,
                outputConverter.getFormat()
        );

        return executeMultimodalAnalysis(imageBytes, contentType, userPrompt, "de correction", previousMeal.getId().toString());
    }

    private NutritionAnalysisDto executeMultimodalAnalysis(
            byte[] imageBytes,
            String contentType,
            String userPrompt,
            String analysisType,
            @Nullable String sessionId
    ) {
        MimeType mimeType = resolveMimeType(contentType);
        Media imageMedia = new Media(mimeType, new ByteArrayResource(imageBytes));

        try {
            log.info("Envoi d'une requête d'analyse {} à Ollama ({} octets, type {})",
                    analysisType, imageBytes.length, mimeType);

            var prompt = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(userSpec -> userSpec
                            .text(userPrompt)
                            .media(imageMedia));

            if (sessionId != null) {
                prompt.advisors(SessionAdvisors.session(sessionId));
            }

            String rawResponse = prompt.call().content();

            if (rawResponse == null || rawResponse.isBlank()) {
                throw new AiAnalysisException("Le modèle Ollama a renvoyé une réponse vide.");
            }

            log.debug("Réponse brute Ollama : {}", rawResponse);
            NutritionAnalysisDto parsed = outputConverter.convert(rawResponse);
            if (parsed == null) {
                throw new AiAnalysisException("Impossible de convertir la réponse du modèle en NutritionAnalysisDto.");
            }

            return sanitize(parsed);
        } catch (AiAnalysisException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Erreur lors de l'analyse {} par Ollama", analysisType, ex);
            throw new AiAnalysisException(
                    "Échec de l'analyse IA via Ollama. Vérifiez qu'Ollama est démarré et que le modèle multimodal configuré est bien téléchargé. Détail : "
                            + ex.getMessage(),
                    ex
            );
        }
    }

    private MimeType resolveMimeType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MimeTypeUtils.IMAGE_JPEG;
        }
        try {
            return MimeTypeUtils.parseMimeType(contentType);
        } catch (Exception ex) {
            return MimeTypeUtils.IMAGE_JPEG;
        }
    }

    private NutritionAnalysisDto sanitize(NutritionAnalysisDto dto) {
        String dishName = (dto.dishName() == null || dto.dishName().isBlank())
                ? "Plat non identifié"
                : dto.dishName().trim();
        double carbs = roundOneDecimal(Math.max(0.0, dto.carbohydrates() != null ? dto.carbohydrates() : 0.0));
        double fats = roundOneDecimal(Math.max(0.0, dto.fats() != null ? dto.fats() : 0.0));
        double proteins = roundOneDecimal(Math.max(0.0, dto.proteins() != null ? dto.proteins() : 0.0));

        int calories;
        if (dto.calories() != null && dto.calories() >= 0) {
            calories = dto.calories();
        } else {
            calories = (int) Math.round(carbs * 4 + proteins * 4 + fats * 9);
        }

        String notes = (dto.notes() == null || dto.notes().isBlank())
                ? "Estimation réalisée automatiquement à partir de l'image."
                : dto.notes().trim();

        return new NutritionAnalysisDto(dishName, calories, carbs, fats, proteins, notes);
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
