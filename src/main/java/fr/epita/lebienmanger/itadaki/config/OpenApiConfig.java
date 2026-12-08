package fr.epita.lebienmanger.itadaki.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI itadakiOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Itadaki — API de Nutrition par IA Multimodale")
                        .version("1.0.0")
                        .description("""
                                POC d'application de nutrition permettant d'analyser la photo d'un plat via Spring AI & Ollama,
                                d'estimer ses calories et macronutriments (glucides, lipides, protéines), de corriger l'analyse
                                grâce au retour utilisateur, et de suivre l'historique ainsi que les statistiques journalières.
                                """)
                        .contact(new Contact()
                                .name("Équipe LeBienManger — EPITA")));
    }
}
