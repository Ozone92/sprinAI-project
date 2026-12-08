# Itadaki いただき — POC Application de Nutrition (Équipe LeBienManger)

Application Spring Boot (Maven) d'analyse nutritionnelle de plats à partir de photos, propulsée par **Spring AI** et un modèle multimodal local **Ollama**.

## Stack technique
- **Java 25** & **Spring Boot 4.2.0** (Maven)
- **Spring AI 2.1.0** (`spring-ai-starter-model-ollama`, `ChatClient` + `BeanOutputConverter`)
- **Spring Data JPA** & **H2** (base locale `./data/itadaki-db` + console H2)
- **Springdoc OpenAPI 3.2.1** (Swagger UI)
- **Thymeleaf** (interface web de démonstration)

## Prérequis — Modèle multimodal Ollama
Assurez-vous qu'Ollama est lancé localement (`http://localhost:11434`) et téléchargez un modèle multimodal (ex. `llama3.2-vision` ou `llava`) :

```bash
ollama pull llama3.2-vision
```

> Vous pouvez changer le modèle utilisé dans `src/main/resources/application.properties` via la propriété `spring.ai.ollama.chat.options.model`.

## Lancement de l'application

Sous Windows PowerShell (avec JDK 25) :

```powershell
$env:JAVA_HOME = "C:\Users\admin\.jdks\openjdk-25"
.\mvnw.cmd spring-boot:run
```

Pour lancer les tests :

```powershell
$env:JAVA_HOME = "C:\Users\admin\.jdks\openjdk-25"
.\mvnw.cmd test
```

## URLs utiles
- **Interface web (Thymeleaf)** : http://localhost:8080/
- **Swagger UI (API REST)** : http://localhost:8080/swagger-ui.html
- **Spécification OpenAPI JSON** : http://localhost:8080/v3/api-docs
- **Console H2** : http://localhost:8080/h2-console (JDBC URL : `jdbc:h2:file:./data/itadaki-db`, user : `sa`, password vide)

## Endpoints REST principaux
| Méthode | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/meals/analyze` | Envoie une photo (`multipart/form-data`, champ `image`) à Ollama et sauvegarde l'analyse |
| `POST` | `/api/meals/{id}/correct` | Relance une analyse avec la photo d'origine, l'estimation précédente et le feedback utilisateur (`{"feedback": "..."}`) |
| `GET` | `/api/meals` | Historique des repas analysés du plus récent au plus ancien (`?includeImageBase64=true` optionnel) |
| `GET` | `/api/meals/{id}` | Détail d'un repas et historique complet de ses révisions d'analyse |
| `GET` | `/api/meals/{id}/image` | Flux binaire de la photo du plat |
| `DELETE` | `/api/meals/{id}` | Supprime un repas |
| `GET` | `/api/meals/stats` | Cumul global et évolution journalière des calories et macronutriments |
