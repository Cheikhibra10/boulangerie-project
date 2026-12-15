package com.boulangerie.administration.security;

import java.time.Duration;

/** Compteurs de tentatives échouées par clé, sur une fenêtre de temps. L'horloge est celle de la base partagée. */
public interface LoginAttemptStore {

    /** Compte une tentative et renvoie le nombre de tentatives de la fenêtre en cours (une fenêtre expirée repart à 1). */
    int incrementer(String cle, Duration fenetre);

    /** Nombre de tentatives de la fenêtre en cours (0 si aucune ou si la fenêtre a expiré). */
    int compter(String cle, Duration fenetre);

    void effacer(String cle);

    /** Supprime les compteurs dont la fenêtre a démarré il y a plus de {@code conservation} ; renvoie leur nombre. */
    int purger(Duration conservation);

}
