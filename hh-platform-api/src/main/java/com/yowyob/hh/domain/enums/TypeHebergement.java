package com.yowyob.hh.domain.enums;

/**
 * CHAMBRE_HOTEL existe dès la V0 (colonne et contrainte prêtes) mais aucune classe ne le
 * matérialise : c'est le point d'entrée de la V1 (Hôtels), voir {@code Hebergement.reconstituer}.
 */
public enum TypeHebergement {
    MAISON_ENTIERE, CHAMBRE_HOTES, CHAMBRE_HOTEL
}
