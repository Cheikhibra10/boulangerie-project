package com.boulangerie.rh.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/** Public holiday. Kept as data: moveable religious holidays are confirmed late. */
@Entity
@Table(name = "jours_feries")
@Getter
@Setter
@Accessors(chain = true)
public class JourFerie {

    @Id
    @Column(name = "jour")
    private LocalDate jour;

    @Column(nullable = false, length = 120)
    private String libelle;
}