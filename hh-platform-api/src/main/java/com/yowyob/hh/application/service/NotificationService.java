package com.yowyob.hh.application.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.NotificationsUseCase;
import com.yowyob.hh.application.port.in.PageNotifications;
import com.yowyob.hh.application.port.in.TraiterEvenementUseCase;
import com.yowyob.hh.application.port.out.BusinessActorInfo;
import com.yowyob.hh.application.port.out.EmailService;
import com.yowyob.hh.application.port.out.NotificationRepositoryPort;
import com.yowyob.hh.application.port.out.SmsService;
import com.yowyob.hh.config.HhProperties;
import com.yowyob.hh.domain.event.EvenementDomaine;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.Notification;

/**
 * UC7 — Notifications. Un utilisateur les reçoit sous deux identités : son actorId (invité) et son
 * BusinessActor (hôte) ; un autre utilisateur ne peut ni les lire ni les marquer (isolation).
 * Les notifications naissent des événements Kafka ; l'e-mail et le SMS sont relayés par
 * notification-core quand le droit NOTIFICATION est actif (hh.notifications.externes-actives).
 */
@Service
public class NotificationService implements NotificationsUseCase, TraiterEvenementUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepositoryPort notifications;
    private final BusinessActorResolver businessActors;
    private final EmailService email;
    private final SmsService sms;
    private final boolean externes;

    public NotificationService(NotificationRepositoryPort notifications, BusinessActorResolver businessActors,
            EmailService email, SmsService sms, HhProperties properties) {
        this.notifications = notifications;
        this.businessActors = businessActors;
        this.email = email;
        this.sms = sms;
        this.externes = properties.notifications().externesActives();
    }

    @Override
    public Mono<PageNotifications> mes(Acteur acteur, Boolean lu) {
        return destinataires(acteur)
                .flatMap(ids -> notifications.findByDestinataires(ids).collectList())
                .map(toutes -> {
                    List<Notification> filtrees = toutes.stream().filter(n -> lu == null || n.lu() == lu).toList();
                    long nonLues = toutes.stream().filter(n -> !n.lu()).count();
                    return new PageNotifications(filtrees, filtrees.size(), nonLues);
                });
    }

    @Override
    public Mono<Void> marquerLue(UUID notificationId, Acteur acteur) {
        return destinataires(acteur)
                .flatMap(ids -> notifications.updateLu(notificationId, ids))
                .flatMap(n -> n == 1 ? Mono.<Void>empty()
                        : Mono.error(new NotFoundException("Notification introuvable")));
    }

    private Mono<Set<UUID>> destinataires(Acteur acteur) {
        Set<UUID> ids = new LinkedHashSet<>();
        ids.add(acteur.actorId());
        return businessActors.monBusinessActor(acteur)
                .map(BusinessActorInfo::id)
                .onErrorResume(e -> Mono.empty())
                .doOnNext(ids::add)
                .then(Mono.fromSupplier(() -> ids));
    }

    // ------------------------------------------------------------------ événements → notifications

    @Override
    public Mono<Void> traiter(EvenementDomaine e) {
        return Flux.fromIterable(messages(e))
                .concatMap(m -> notifications.save(Notification.nouvelle(m.destinataire(), m.texte(), e.eventId()))
                        .filter(Boolean::booleanValue)        // déjà créée (événement relu) : rien à renvoyer
                        .flatMap(x -> relayer(m)))
                .then();
    }

    private Mono<Void> relayer(Message m) {
        if (!externes) {
            return Mono.empty();
        }
        Mono<Void> envoi = email.envoyer(m.destinataire(), "H&H Platform", m.texte());
        if (m.sms()) {
            envoi = envoi.then(sms.envoyer(m.destinataire(), m.texte()));
        }
        return envoi.onErrorResume(err -> {
            LOGGER.warn("Relais e-mail/SMS vers {} en échec : {}", m.destinataire(), err.getMessage());
            return Mono.empty();
        });
    }

    private record Message(UUID destinataire, String texte, boolean sms) {
    }

    /** Qui prévenir, et comment le dire, pour chaque type d'événement. */
    static List<Message> messages(EvenementDomaine e) {
        List<Message> m = new ArrayList<>();
        UUID invite = e.uuid("inviteActorId");
        UUID hote = e.uuid("proprietaireBaId");
        String ref = e.texte("reference") != null ? e.texte("reference") : "";
        String sejour = " (" + e.texte("arrivee") + " → " + e.texte("depart") + ")";
        String motif = e.texte("motif") != null ? " Motif : " + e.texte("motif") : "";
        String titre = e.texte("titre") != null ? "« " + e.texte("titre") + " »" : "";
        switch (e.type()) {
            case ReservationCreated -> {
                ajouter(m, hote, "Nouvelle demande de réservation " + ref + sejour + " : répondez avant l'échéance.", true);
                ajouter(m, invite, "Votre demande " + ref + sejour + " a été envoyée à l'hôte.", false);
            }
            case ReservationAccepted -> ajouter(m, invite, "Votre réservation " + ref + sejour
                    + " est confirmée. Participation aux charges : " + e.texte("participation") + " XAF.", true);
            case ReservationRefused -> ajouter(m, invite, "Votre demande " + ref + sejour + " a été refusée." + motif,
                    true);
            case ReservationCancelledByInvite -> ajouter(m, hote, "La réservation " + ref + sejour
                    + " a été annulée par l'invité.", true);
            case ReservationExpired -> {
                ajouter(m, invite, "Votre demande " + ref + sejour + " a expiré sans réponse de l'hôte.", true);
                ajouter(m, hote, "La demande " + ref + sejour + " a expiré faute de réponse.", false);
            }
            case ReservationTerminee -> {
                ajouter(m, invite, "Votre séjour " + ref + " est terminé. Merci d'avoir voyagé avec H&H.", false);
                ajouter(m, hote, "Le séjour " + ref + " est terminé.", false);
            }
            case ReservationCancelledByAdmin -> {
                String texte = "Litige tranché : la réservation " + ref + " est annulée." + motif;
                ajouter(m, invite, texte, true);
                ajouter(m, hote, texte, true);
            }
            case AnnoncePubliee -> ajouter(m, hote, "Votre annonce " + titre + " est publiée.", false);
            case AnnonceRejetee -> ajouter(m, hote, "Votre annonce " + titre + " a été refusée." + motif, false);
            case AnnonceSuspendue -> ajouter(m, hote, "Votre annonce " + titre + " a été suspendue." + motif, true);
            case HebergementRetire -> ajouter(m, hote, "Votre hébergement a été retiré ; ses annonces sont archivées.",
                    false);
            default -> {
                // Les autres événements (créations, modifications) ne donnent pas lieu à notification.
            }
        }
        return m;
    }

    private static void ajouter(List<Message> m, UUID destinataire, String texte, boolean sms) {
        if (destinataire != null) {
            m.add(new Message(destinataire, texte, sms));
        }
    }
}
