package ru.ifmo.is.model;

import jakarta.persistence.Cacheable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Entity
@Table(name = "coordinates")
@Cacheable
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

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    @Override
    public String toString() {
        return "(" + x + "; " + y + ")";
    }
}
