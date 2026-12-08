package fr.epita.lebienmanger.itadaki.repository;

import fr.epita.lebienmanger.itadaki.entity.Meal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MealRepository extends JpaRepository<Meal, Long> {

    List<Meal> findAllByOrderByCreatedAtDesc();
}
