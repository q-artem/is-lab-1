package ru.ifmo.is.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Entity
@Table(name = "coordinates")
@Getter
@Setter
public class Coordinates implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @DecimalMin(value = "-340", inclusive = false, message = "должно быть больше -340")
    @Column(nullable = false)
    private Float x;

    @NotNull
    @Min(value = -534, message = "должно быть больше -535")
    @Column(nullable = false)
    private Long y;

    @Override
    public String toString() {
        return "(" + x + "; " + y + ")";
    }
}
