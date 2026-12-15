package com.boulangerie.rh.dto;

import com.boulangerie.rh.model.Equipe;
import com.boulangerie.rh.model.TypeContrat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateContratRequest(
        @NotNull TypeContrat type,
        @NotNull LocalDate dateDebut,
        LocalDate dateFin,
        @NotNull @DecimalMin("0.01") BigDecimal salaireBase,
        String poste,
        Equipe equipe,
        Integer jourRepos,   // required if type == JOURNALIER (validated in domain)
        Long utilisateurId,
        Long livreurId,
        @Valid ManualIdentity manualIdentity
) {
    public record ManualIdentity(
            @NotNull String prenom,
            @NotNull String nom,
            @NotNull String telephone,
            @Email String email
    ) {}
}
