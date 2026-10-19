package com.boulangerie.rh.factory;

import com.boulangerie.administration.api.LivreurLookupApi;
import com.boulangerie.administration.api.UtilisateurLookupApi;
import com.boulangerie.rh.dto.CreateContratRequest;
import com.boulangerie.rh.model.Employe;
import com.boulangerie.rh.model.StatutEmploye;
import com.boulangerie.rh.repository.EmployeRepository;
import com.boulangerie.shared.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
public class EmployeFactory {

    private final EmployeRepository employeRepository;
    private final UtilisateurLookupApi utilisateurLookupApi;
    private final LivreurLookupApi livreurLookupApi;

    public Employe createFromIdentity(LocalDate dateEmbauche,
                                      Long utilisateurId,
                                      Long livreurId,
                                      CreateContratRequest.ManualIdentity manualIdentity) {
        validateXorIdentity(utilisateurId, livreurId, manualIdentity);

        Employe employe = Employe.createNew(dateEmbauche);

        if (utilisateurId != null) {
            assertUtilisateurNotLinked(utilisateurId);
            var user = utilisateurLookupApi.getByIdOrThrow(utilisateurId);
            employe.linkToUtilisateur(user.id(), user.prenom(), user.nom(), user.email(), user.telephone());
        } else if (livreurId != null) {
            assertLivreurNotLinked(livreurId);
            var livreur = livreurLookupApi.getByIdOrThrow(livreurId);
            employe.linkToLivreur(livreur.id(), livreur.prenom(), livreur.nom(), livreur.telephone());
        } else {
            employe.setManualIdentity(
                    manualIdentity.prenom(),
                    manualIdentity.nom(),
                    manualIdentity.email(),
                    manualIdentity.telephone()
            );
        }

        employe = employeRepository.save(employe);
        employe.assignMatriculeFromId();
        return employeRepository.save(employe);
    }

    private void validateXorIdentity(Long utilisateurId, Long livreurId,
                                     CreateContratRequest.ManualIdentity manualIdentity) {
        int identityCount = (utilisateurId != null ? 1 : 0)
                + (livreurId != null ? 1 : 0)
                + (manualIdentity != null ? 1 : 0);

        if (identityCount != 1) {
            throw new BadRequestException(
                    "Une et une seule source d'identité doit être fournie: utilisateurId, livreurId ou manualIdentity");
        }
    }

    private void assertUtilisateurNotLinked(Long utilisateurId) {
        employeRepository.findByUtilisateurId(utilisateurId).ifPresent(existing -> {
            throw new BadRequestException("Cet utilisateur est déjà lié à un autre employé.");
        });
    }

    private void assertLivreurNotLinked(Long livreurId) {
        employeRepository.findByLivreurId(livreurId).ifPresent(existing -> {
            throw new BadRequestException("Ce livreur est déjà lié à un autre employé.");
        });
    }
}
