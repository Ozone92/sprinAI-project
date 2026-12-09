package fr.epita.lebienmanger.itadaki;

import fr.epita.lebienmanger.itadaki.dto.NutritionAnalysisDto;
import fr.epita.lebienmanger.itadaki.repository.MealRepository;
import fr.epita.lebienmanger.itadaki.service.impl.NutritionAiServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ItadakiApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MealRepository mealRepository;

    @MockitoBean
    private NutritionAiServiceImpl nutritionAiServiceImpl;

    @BeforeEach
    void setUp() {
        mealRepository.deleteAll();
    }

    @Test
    void fullMealLifecycle_analyzeCorrectListStatsAndImage() throws Exception {
        byte[] fakeJpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        MockMultipartFile file = new MockMultipartFile(
                "image",
                "poulet-riz.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                fakeJpeg
        );

        when(nutritionAiServiceImpl.analyzeMealImage(any(byte[].class), anyString()))
                .thenReturn(new NutritionAnalysisDto(
                        "Poulet grillé et riz",
                        620,
                        65.0,
                        14.0,
                        52.0,
                        "Estimation initiale : 150g de poulet grillé et 180g de riz blanc."
                ));

        // 1. POST /api/meals/analyze
        MvcResult createResult = mockMvc.perform(multipart("/api/meals/analyze").file(file))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dishName", is("Poulet grillé et riz")))
                .andExpect(jsonPath("$.calories", is(620)))
                .andExpect(jsonPath("$.isCorrected", is(false)))
                .andExpect(jsonPath("$.analysisHistory", hasSize(1)))
                .andReturn();

        Long mealId = mealRepository.findAll().getFirst().getId();

        // 2. GET /api/meals/{id}/image
        mockMvc.perform(get("/api/meals/{id}/image", mealId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(fakeJpeg));

        // 3. POST /api/meals/{id}/correct
        when(nutritionAiServiceImpl.reanalyzeMealImage(any(byte[].class), anyString(), any(), anyString()))
                .thenReturn(new NutritionAnalysisDto(
                        "Tofu sauté et riz basmati",
                        480,
                        58.0,
                        12.0,
                        28.0,
                        "Corrigé selon l'utilisateur : tofu à la place du poulet et 150g de riz basmati."
                ));

        mockMvc.perform(post("/api/meals/{id}/correct", mealId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"feedback": "Ce n'est pas du poulet mais du tofu, et il y a environ 150g de riz"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dishName", is("Tofu sauté et riz basmati")))
                .andExpect(jsonPath("$.calories", is(480)))
                .andExpect(jsonPath("$.isCorrected", is(true)))
                .andExpect(jsonPath("$.analysisHistory", hasSize(2)));

        // 4. GET /api/meals
        mockMvc.perform(get("/api/meals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].dishName", is("Tofu sauté et riz basmati")));

        // 5. GET /api/meals/stats
        mockMvc.perform(get("/api/meals/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMeals", is(1)))
                .andExpect(jsonPath("$.totalCalories", is(480)))
                .andExpect(jsonPath("$.dailyBreakdown", hasSize(1)))
                .andExpect(jsonPath("$.dailyBreakdown[0].totalCalories", is(480)));

        // 6. GET / (Thymeleaf UI), static assets & GET /v3/api-docs (OpenAPI)
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

        mockMvc.perform(get("/css/itadaki.css"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/js/itadaki.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/meals/analyze']").exists());

        // 7. DELETE /api/meals/{id}
        mockMvc.perform(delete("/api/meals/{id}", mealId))
                .andExpect(status().isNoContent());
    }

    @Test
    void analyzeMeal_withInvalidFileType_returnsBadRequestJson() throws Exception {
        MockMultipartFile textFile = new MockMultipartFile(
                "image",
                "notes.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "not an image".getBytes()
        );

        mockMvc.perform(multipart("/api/meals/analyze").file(textFile))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.path", is("/api/meals/analyze")));
    }

    @Test
    void correctMeal_unknownId_returnsNotFoundJson() throws Exception {
        mockMvc.perform(post("/api/meals/9999/correct")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"feedback": "Il y a moins de sauce"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }
}
