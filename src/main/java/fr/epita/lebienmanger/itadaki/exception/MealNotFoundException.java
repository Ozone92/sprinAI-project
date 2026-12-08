package fr.epita.lebienmanger.itadaki.exception;

public class MealNotFoundException extends RuntimeException {

    public MealNotFoundException(Long id) {
        super("Aucun repas trouvé avec l'identifiant " + id + ".");
    }
}
