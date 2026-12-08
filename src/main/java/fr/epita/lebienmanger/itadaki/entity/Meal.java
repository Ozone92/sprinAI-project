package fr.epita.lebienmanger.itadaki.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "meals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Meal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Lob
    @Column(nullable = false)
    private byte[] imageData;

    @Column(nullable = false, length = 100)
    private String imageContentType;

    @Column(length = 255)
    private String imageFileName;

    @Column(nullable = false, length = 255)
    private String dishName;

    @Column(nullable = false)
    private Integer calories;

    @Column(nullable = false)
    private Double carbohydrates;

    @Column(nullable = false)
    private Double fats;

    @Column(nullable = false)
    private Double proteins;

    @Column(columnDefinition = "TEXT")
    private String aiAnalysisNotes;

    @Column(columnDefinition = "TEXT")
    private String userFeedback;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isCorrected = false;

    @OneToMany(mappedBy = "meal", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("revisionNumber ASC")
    @Builder.Default
    private List<MealAnalysis> analysisHistory = new ArrayList<>();

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.isCorrected == null) {
            this.isCorrected = false;
        }
    }

    public void addAnalysis(MealAnalysis analysis) {
        analysis.setMeal(this);
        this.analysisHistory.add(analysis);
    }
}
