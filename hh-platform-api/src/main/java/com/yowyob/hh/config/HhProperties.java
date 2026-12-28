package com.yowyob.hh.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Réglages propres à H&H (préfixe {@code hh}). Chaque valeur a un défaut sûr : l'application démarre
 * sans configuration particulière, et la production ne règle que ce qui diffère.
 */
@ConfigurationProperties(prefix = "hh")
public record HhProperties(Reservation reservation, Kafka kafka, Security security, Kernel kernel,
        Photos photos, Notifications notifications, Workers workers) {

    public HhProperties {
        reservation = reservation == null ? new Reservation(null, 0, null) : reservation;
        kafka = kafka == null ? new Kafka(null, null, null, null, null, null, null, true) : kafka;
        security = security == null ? new Security(null, null, null, true) : security;
        kernel = kernel == null ? new Kernel(false, null, null) : kernel;
        photos = photos == null ? new Photos(0, 0) : photos;
        notifications = notifications == null ? new Notifications(false) : notifications;
        workers = workers == null ? new Workers(true) : workers;
    }

    /** RG-05 / RG-06 : délai de réponse (réglable aussi dans settings-core) et durée maximale. */
    public record Reservation(Duration delaiReponse, int maxNuits, String fuseauHoraire) {
        public Reservation {
            delaiReponse = delaiReponse == null ? Duration.ofHours(24) : delaiReponse;
            maxNuits = maxNuits <= 0 ? 30 : maxNuits;
            fuseauHoraire = fuseauHoraire == null ? "Africa/Douala" : fuseauHoraire;
        }
    }

    /**
     * Sujets Kafka. Le Kafka de production est PARTAGÉ entre les projets Yowyob : les noms portent le
     * préfixe {@code hh.} pour éviter toute collision.
     */
    public record Kafka(String reservationTopic, String annonceTopic, String hebergementTopic,
            String notificationTopic, String dlqTopic, String maintenanceGroupId, String notificationGroupId,
            boolean consumersEnabled) {
        public Kafka {
            reservationTopic = def(reservationTopic, "hh.reservation-events");
            annonceTopic = def(annonceTopic, "hh.annonce-events");
            hebergementTopic = def(hebergementTopic, "hh.hebergement-events");
            notificationTopic = def(notificationTopic, "hh.notification-events");
            dlqTopic = def(dlqTopic, "hh.dlq-events");
            maintenanceGroupId = def(maintenanceGroupId, "hh-platform-api-maintenance");
            notificationGroupId = def(notificationGroupId, "hh-platform-api-notification");
        }

        public List<String> notificationSources() {
            return List.of(reservationTopic, annonceTopic, hebergementTopic);
        }
    }

    /**
     * Validation des JWT du Kernel : JWKS par défaut ; une clé publique PEM locale peut la remplacer
     * en développement. {@code enforceTenant} refuse un jeton émis pour un autre tenant.
     */
    public record Security(String jwksUri, String publicKeyLocation, String issuer, boolean enforceTenant) {
        public Security {
            issuer = issuer == null ? "kernel-core" : issuer;
        }
    }

    /** {@code stubEnabled} : adaptateurs Kernel simulés, pour le développement hors Kernel uniquement. */
    public record Kernel(boolean stubEnabled, List<String> businessActorValidStatuses, String plateformeOrganizationId) {
        public Kernel {
            businessActorValidStatuses = businessActorValidStatuses == null || businessActorValidStatuses.isEmpty()
                    ? List.of("APPROVED") : businessActorValidStatuses;
        }
    }

    /** Photos d'annonce : 5 Mo maximum par photo, 12 photos par envoi. */
    public record Photos(long maxOctets, int maxParEnvoi) {
        public Photos {
            maxOctets = maxOctets <= 0 ? 5L * 1024 * 1024 : maxOctets;
            maxParEnvoi = maxParEnvoi <= 0 ? 12 : maxParEnvoi;
        }
    }

    /** Relais e-mail / SMS via notification-core : coupé tant que la ClientApplication n'y a pas droit. */
    public record Notifications(boolean externesActives) {
    }

    /** Tâches planifiées (expiration, complétion) : désactivables pour une réplique « API seule ». */
    public record Workers(boolean schedulersEnabled) {
    }

    private static String def(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
