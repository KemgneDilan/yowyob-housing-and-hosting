package com.yowyob.hh.application.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ArchiverAnnonceUseCase;
import com.yowyob.hh.application.port.in.ConsulterFicheAnnonceUseCase;
import com.yowyob.hh.application.port.in.CreationAnnonce;
import com.yowyob.hh.application.port.in.CreerAnnonceUseCase;
import com.yowyob.hh.application.port.in.FicheAnnonce;
import com.yowyob.hh.application.port.in.GererPhotosUseCase;
import com.yowyob.hh.application.port.in.MasquerAnnonceUseCase;
import com.yowyob.hh.application.port.in.MesAnnoncesUseCase;
import com.yowyob.hh.application.port.in.ModifierAnnonceUseCase;
import com.yowyob.hh.application.port.in.PhotoBrute;
import com.yowyob.hh.application.port.out.AnnonceHebergementRepositoryPort;
import com.yowyob.hh.application.port.out.AnnonceRepositoryPort;
import com.yowyob.hh.application.port.out.Cache;
import com.yowyob.hh.application.port.out.ContributionRepositoryPort;
import com.yowyob.hh.application.port.out.EventPublisher;
import com.yowyob.hh.application.port.out.FileClient;
import com.yowyob.hh.application.port.out.HebergementRepositoryPort;
import com.yowyob.hh.application.port.out.TransactionOperator;
import com.yowyob.hh.config.HhProperties;
import com.yowyob.hh.domain.enums.StatutAnnonce;
import com.yowyob.hh.domain.event.TypeEvenement;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.domain.exception.ConflictException;
import com.yowyob.hh.domain.exception.ForbiddenException;
import com.yowyob.hh.domain.exception.NotFoundException;
import com.yowyob.hh.domain.model.Annonce;
import com.yowyob.hh.domain.model.Hebergement;
import com.yowyob.hh.domain.model.Periode;
import com.yowyob.hh.domain.model.Reservation;
import com.yowyob.hh.domain.service.ContributionFraisStrategy;

/**
 * Annonces : fiche publique (UC2), assistant de création (UC10) et soumission, mes annonces (UC9),
 * archivage (UC11), masquage (UC12), modification (UC20) et photos (UC21). Toute photo passe par la
 * purge EXIF (I6) sur boundedElastic avant d'être envoyée à file-core.
 */
@Service
public class AnnonceService implements ConsulterFicheAnnonceUseCase, CreerAnnonceUseCase, MesAnnoncesUseCase,
        ArchiverAnnonceUseCase, MasquerAnnonceUseCase, ModifierAnnonceUseCase, GererPhotosUseCase {

    /** Statuts depuis lesquels une modification critique renvoie l'annonce en modération (UC20). */
    private static final EnumSet<StatutAnnonce> EN_LIGNE = EnumSet.of(StatutAnnonce.PUBLIEE, StatutAnnonce.MASQUEE,
            StatutAnnonce.SUSPENDUE);

    private final AnnonceRepositoryPort annonces;
    private final AnnonceHebergementRepositoryPort liaisons;
    private final HebergementRepositoryPort hebergements;
    private final ContributionRepositoryPort contributions;
    private final HebergementService hebergementService;
    private final BusinessActorResolver businessActors;
    private final ExifPurgeService exif;
    private final FileClient files;
    private final TransactionOperator tx;
    private final EventPublisher events;
    private final ContributionFraisStrategy strategy;
    private final ReferenceService references;
    private final ReglesPlateforme regles;
    private final Cache cache;
    private final int maxPhotos;

    public AnnonceService(AnnonceRepositoryPort annonces, AnnonceHebergementRepositoryPort liaisons,
            HebergementRepositoryPort hebergements, ContributionRepositoryPort contributions,
            HebergementService hebergementService, BusinessActorResolver businessActors, ExifPurgeService exif,
            FileClient files, TransactionOperator tx, EventPublisher events, ContributionFraisStrategy strategy,
            ReferenceService references, ReglesPlateforme regles, Cache cache, HhProperties properties) {
        this.annonces = annonces;
        this.liaisons = liaisons;
        this.hebergements = hebergements;
        this.contributions = contributions;
        this.hebergementService = hebergementService;
        this.businessActors = businessActors;
        this.exif = exif;
        this.files = files;
        this.tx = tx;
        this.events = events;
        this.strategy = strategy;
        this.references = references;
        this.regles = regles;
        this.cache = cache;
        this.maxPhotos = properties.photos().maxParEnvoi();
    }

    // ------------------------------------------------------------------ UC2

    @Override
    public Mono<FicheAnnonce> fiche(UUID annonceId, LocalDate arrivee, LocalDate depart) {
        Periode periode = arrivee != null && depart != null
                ? new Periode(arrivee, depart)
                : new Periode(regles.aujourdhui().plusDays(1), regles.aujourdhui().plusDays(2));
        return annonces.findById(annonceId)
                .filter(a -> a.statut() == StatutAnnonce.PUBLIEE)
                .switchIfEmpty(Mono.error(new NotFoundException("Annonce introuvable")))
                .flatMap(a -> hebergementDe(a)
                        .zipWith(contributions.findByAnnonceId(a.id()).collectList())
                        .map(t -> {
                            Hebergement h = t.getT1();
                            return new FicheAnnonce(a.id(), a.reference(), a.titre(), a.description(),
                                    a.statut().name(), a.photoRefs(), a.reglesDeVie(),
                                    new FicheAnnonce.HebergementPublic(h.id(), h.type().name(), h.capaciteMax(),
                                            h.donnees().equipements(), h.localisation().ville(),
                                            h.localisation().quartier(),
                                            // RG-13 : jamais la position exacte avant confirmation.
                                            h.localisation().positionPublique(), h.contributionBase()),
                                    t.getT2(), periode.nbNuits(), strategy.calculerParticipation(h, periode, t.getT2()),
                                    Reservation.NATURE, Reservation.MENTION_LEGALE);
                        }));
    }

    // ------------------------------------------------------------------ UC10

    @Override
    public Mono<AnnonceCreee> creer(CreationAnnonce c, List<PhotoBrute> photos, Acteur acteur) {
        List<PhotoBrute> liste = photos == null ? List.of() : photos;
        if (liste.size() > maxPhotos) {
            return Mono.error(new BusinessRuleException("Au plus " + maxPhotos + " photos par annonce."));
        }
        if (c.hebergement() == null || c.hebergement().type() == null) {
            return Mono.error(new BusinessRuleException("Le type d'hébergement est obligatoire."));
        }
        return businessActors.hebergeurOuCreation(acteur)
                .flatMap(ba -> Mono.zip(references.generer("HEB"), references.generer("ANN"),
                                purgerEtEnvoyer(liste))
                        .flatMap(t -> tx.transactional(
                                hebergementService.creer(c.hebergement(), ba, t.getT1())
                                        .flatMap(h -> annonces.save(Annonce.brouillon(ba, t.getT2(), c.titre(),
                                                        c.description(), t.getT3(), c.reglesDeVie()))
                                                .flatMap(a -> liaisons.save(a.id(), h.id())
                                                        .thenReturn(new AnnonceCreee(a, h)))))))
                .flatMap(cree -> events.publish(Evenements.hebergement(TypeEvenement.HebergementCree,
                                cree.hebergement(), null))
                        .then(events.publish(Evenements.annonce(TypeEvenement.AnnonceCreee, cree.annonce(), null)))
                        .then(HebergementDashboardService.invalider(cache, cree.annonce().proprietaireBaId()))
                        .thenReturn(cree));
    }

    /** I6 : purge EXIF (CPU, boundedElastic) puis envoi à file-core, dans l'ordre des photos. */
    private Mono<List<String>> purgerEtEnvoyer(List<PhotoBrute> photos) {
        return Flux.fromIterable(photos)
                .concatMap(p -> Mono.fromCallable(() -> exif.purger(p.contenu()))
                        .subscribeOn(Schedulers.boundedElastic())
                        .flatMap(octets -> files.uploadFichier(new FileClient.Fichier(
                                p.nom() == null ? "photo" : p.nom(),
                                ExifPurgeService.estPng(octets) ? "image/png" : "image/jpeg", octets, true))))
                .collectList();
    }

    @Override
    public Mono<Annonce> soumettre(UUID annonceId, Acteur acteur) {
        return annonceDuProprietaire(annonceId, acteur)
                .flatMap(a -> {
                    a.verifierPublicable();
                    return hebergementDe(a).flatMap(h -> h.contributionBase().signum() <= 0
                            ? Mono.error(new BusinessRuleException(
                                    "Renseignez les charges de l'hébergement avant de soumettre (RG-10)."))
                            : annonces.updateStatut(a.id(), List.of(StatutAnnonce.BROUILLON), StatutAnnonce.SOUMISE));
                })
                .flatMap(n -> n == 1
                        ? annonces.findById(annonceId)
                        : Mono.error(new ConflictException("Seule une annonce en brouillon peut être soumise.")))
                .flatMap(a -> events.publish(Evenements.annonce(TypeEvenement.AnnonceSoumise, a, null)).thenReturn(a));
    }

    // ------------------------------------------------------------------ UC9

    @Override
    public Flux<AnnonceResume> mesAnnonces(Acteur acteur, StatutAnnonce statut) {
        return businessActors.hebergeur(acteur)
                .flatMapMany(annonces::findByProprietaireId)
                .filter(a -> statut == null || a.statut() == statut)
                .concatMap(a -> liaisons.findHebergementIdsByAnnonceId(a.id()).next()
                        .flatMap(hebergements::findById)
                        .map(h -> new AnnonceResume(a, h.id(), h.type().name()))
                        .defaultIfEmpty(new AnnonceResume(a, null, null)));
    }

    // ------------------------------------------------------------------ UC11 / UC12

    @Override
    public Mono<Annonce> archiver(UUID annonceId, Acteur acteur) {
        return transition(annonceId, acteur, EnumSet.complementOf(EnumSet.of(StatutAnnonce.ARCHIVEE)),
                StatutAnnonce.ARCHIVEE, TypeEvenement.AnnonceArchivee, "Cette annonce est déjà archivée.");
    }

    @Override
    public Mono<Annonce> masquer(UUID annonceId, Acteur acteur) {
        return transition(annonceId, acteur, EnumSet.of(StatutAnnonce.PUBLIEE), StatutAnnonce.MASQUEE,
                TypeEvenement.AnnonceMasquee, "Seule une annonce publiée peut être masquée.");
    }

    @Override
    public Mono<Annonce> republier(UUID annonceId, Acteur acteur) {
        return transition(annonceId, acteur, EnumSet.of(StatutAnnonce.MASQUEE), StatutAnnonce.PUBLIEE,
                TypeEvenement.AnnonceRepubliee, "Seule une annonce masquée peut être republiée.");
    }

    private Mono<Annonce> transition(UUID annonceId, Acteur acteur, EnumSet<StatutAnnonce> depuis,
            StatutAnnonce vers, TypeEvenement evenement, String refus) {
        return annonceDuProprietaire(annonceId, acteur)
                .flatMap(a -> annonces.updateStatut(a.id(), depuis, vers))
                .flatMap(n -> n == 1 ? annonces.findById(annonceId) : Mono.error(new ConflictException(refus)))
                .flatMap(a -> events.publish(Evenements.annonce(evenement, a, null))
                        .then(HebergementDashboardService.invalider(cache, a.proprietaireBaId()))
                        .thenReturn(a));
    }

    // ------------------------------------------------------------------ UC20

    @Override
    public Mono<AnnonceModifiee> modifier(UUID annonceId, MiseAJourAnnonce m, Acteur acteur) {
        return annonceDuProprietaire(annonceId, acteur)
                .flatMap(a -> {
                    if (a.statut() == StatutAnnonce.ARCHIVEE) {
                        return Mono.error(new ConflictException("Une annonce archivée ne se modifie plus."));
                    }
                    return hebergementDe(a).flatMap(h -> {
                        boolean critique = change(m.titre(), a.titre()) || change(m.description(), a.description())
                                || (m.type() != null && m.type() != h.type());
                        Annonce contenu = a.avecContenu(m.titre() != null ? m.titre() : a.titre(),
                                m.description() != null ? m.description() : a.description(),
                                m.reglesDeVie() != null ? m.reglesDeVie() : a.reglesDeVie());
                        Hebergement heb = h;
                        if (m.equipements() != null) {
                            heb = heb.avec(heb.donnees().avecEquipements(m.equipements()));
                        }
                        if (m.type() != null && m.type() != h.type()) {
                            heb = Hebergement.reconstituer(m.type(), heb.donnees());
                        }
                        boolean remiseEnModeration = critique && EN_LIGNE.contains(a.statut());
                        StatutAnnonce suivant = remiseEnModeration ? StatutAnnonce.SOUMISE
                                : a.statut() == StatutAnnonce.REJETEE ? StatutAnnonce.BROUILLON : null;
                        Hebergement hebFinal = heb;
                        Mono<Integer> statut = suivant == null ? Mono.just(1)
                                : annonces.updateStatut(a.id(), List.of(a.statut()), suivant);
                        return tx.transactional(annonces.updateContenu(contenu)
                                        .then(hebFinal == h ? Mono.just(1) : hebergements.update(hebFinal))
                                        .then(statut)
                                        .flatMap(n -> n == 1 ? annonces.findById(a.id()) : Mono.error(
                                                new ConflictException("L'annonce vient de changer d'état."))))
                                .flatMap(maj -> events.publish(Evenements.annonce(remiseEnModeration
                                                ? TypeEvenement.AnnonceSoumise : TypeEvenement.AnnonceModifiee, maj, null))
                                        .then(HebergementDashboardService.invalider(cache, maj.proprietaireBaId()))
                                        .thenReturn(new AnnonceModifiee(maj, remiseEnModeration)));
                    });
                });
    }

    private static boolean change(String nouveau, String actuel) {
        return nouveau != null && !Objects.equals(nouveau.trim(), actuel == null ? null : actuel.trim());
    }

    // ------------------------------------------------------------------ UC21

    @Override
    public Mono<Annonce> ajouter(UUID annonceId, List<PhotoBrute> photos, Acteur acteur) {
        if (photos == null || photos.isEmpty()) {
            return Mono.error(new BusinessRuleException("Aucune photo reçue."));
        }
        return modifiable(annonceId, acteur)
                .flatMap(a -> a.photoRefs().size() + photos.size() > maxPhotos
                        ? Mono.error(new BusinessRuleException("Au plus " + maxPhotos + " photos par annonce."))
                        : purgerEtEnvoyer(photos).map(nouvelles -> {
                            List<String> toutes = new ArrayList<>(a.photoRefs());
                            toutes.addAll(nouvelles);
                            return toutes;
                        }))
                .flatMap(refs -> enregistrerPhotos(annonceId, refs));
    }

    @Override
    public Mono<Annonce> supprimer(UUID annonceId, String photoRef, Acteur acteur) {
        return modifiable(annonceId, acteur)
                .flatMap(a -> a.photoRefs().contains(photoRef)
                        ? enregistrerPhotos(annonceId, a.photoRefs().stream().filter(r -> !r.equals(photoRef)).toList())
                        : Mono.error(new NotFoundException("Photo introuvable sur cette annonce")));
    }

    @Override
    public Mono<Annonce> reordonner(UUID annonceId, List<String> ordre, Acteur acteur) {
        return modifiable(annonceId, acteur)
                .flatMap(a -> ordre != null && ordre.size() == a.photoRefs().size()
                        && new HashSet<>(ordre).equals(new HashSet<>(a.photoRefs()))
                        ? enregistrerPhotos(annonceId, ordre)
                        : Mono.error(new BusinessRuleException(
                                "Le nouvel ordre doit contenir exactement les photos actuelles.")));
    }

    private Mono<Annonce> enregistrerPhotos(UUID annonceId, List<String> refs) {
        // Toutes les photos stockées sont passées par la purge : l'attestation I6 reste vraie.
        return annonces.updatePhotos(annonceId, refs, true)
                .then(annonces.findById(annonceId))
                .flatMap(a -> events.publish(Evenements.annonce(TypeEvenement.AnnoncePhotosModifiees, a, null))
                        .thenReturn(a));
    }

    private Mono<Annonce> modifiable(UUID annonceId, Acteur acteur) {
        return annonceDuProprietaire(annonceId, acteur)
                .flatMap(a -> a.statut() == StatutAnnonce.ARCHIVEE
                        ? Mono.error(new ConflictException("Une annonce archivée ne se modifie plus."))
                        : Mono.just(a));
    }

    // ------------------------------------------------------------------ commun

    private Mono<Annonce> annonceDuProprietaire(UUID annonceId, Acteur acteur) {
        return businessActors.hebergeur(acteur)
                .flatMap(ba -> annonces.findById(annonceId)
                        .switchIfEmpty(Mono.error(new NotFoundException("Annonce introuvable")))
                        .flatMap(a -> a.appartientA(ba)
                                ? Mono.just(a)
                                : Mono.error(new ForbiddenException("Cette annonce n'est pas la vôtre."))));
    }

    private Mono<Hebergement> hebergementDe(Annonce a) {
        return liaisons.findHebergementIdsByAnnonceId(a.id()).next()
                .flatMap(hebergements::findById)
                .switchIfEmpty(Mono.error(new NotFoundException("Hébergement de l'annonce introuvable")));
    }
}
