package com.yowyob.hh.adapter.in.web;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.adapter.in.web.dto.AnnonceCreeeResponse;
import com.yowyob.hh.adapter.in.web.dto.AnnonceResponse;
import com.yowyob.hh.adapter.in.web.dto.AnnonceUpdateRequest;
import com.yowyob.hh.adapter.in.web.dto.CreationAnnonceRequest;
import com.yowyob.hh.adapter.in.web.dto.FicheAnnonceResponse;
import com.yowyob.hh.adapter.in.web.dto.HebergementResponse;
import com.yowyob.hh.adapter.in.web.dto.PhotosOrdreRequest;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.application.port.in.ArchiverAnnonceUseCase;
import com.yowyob.hh.application.port.in.ConsulterFicheAnnonceUseCase;
import com.yowyob.hh.application.port.in.CreerAnnonceUseCase;
import com.yowyob.hh.application.port.in.GererPhotosUseCase;
import com.yowyob.hh.application.port.in.MasquerAnnonceUseCase;
import com.yowyob.hh.application.port.in.MesAnnoncesUseCase;
import com.yowyob.hh.application.port.in.PhotoBrute;
import com.yowyob.hh.application.port.in.ModifierAnnonceUseCase;
import com.yowyob.hh.domain.enums.StatutAnnonce;

/** UC2, UC9, UC10, UC11, UC12, UC20, UC21. */
@RestController
@RequestMapping("/api/annonces")
public class AnnonceController {

    private final ConsulterFicheAnnonceUseCase fiche;
    private final CreerAnnonceUseCase creer;
    private final MesAnnoncesUseCase mesAnnonces;
    private final ArchiverAnnonceUseCase archiver;
    private final MasquerAnnonceUseCase masquer;
    private final ModifierAnnonceUseCase modifier;
    private final GererPhotosUseCase photos;
    private final PhotosMultipart multipart;

    public AnnonceController(ConsulterFicheAnnonceUseCase fiche, CreerAnnonceUseCase creer,
            MesAnnoncesUseCase mesAnnonces, ArchiverAnnonceUseCase archiver, MasquerAnnonceUseCase masquer,
            ModifierAnnonceUseCase modifier, GererPhotosUseCase photos, PhotosMultipart multipart) {
        this.fiche = fiche;
        this.creer = creer;
        this.mesAnnonces = mesAnnonces;
        this.archiver = archiver;
        this.masquer = masquer;
        this.modifier = modifier;
        this.photos = photos;
        this.multipart = multipart;
    }

    /** UC10 en multipart : partie JSON « annonce » + parties fichiers « photos ». */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<AnnonceCreeeResponse>> creer(@Valid @RequestPart("annonce") CreationAnnonceRequest req,
            @RequestPart(name = "photos", required = false) Flux<FilePart> fichiers,
            @AuthenticationPrincipal Acteur acteur) {
        return multipart.lire(fichiers).flatMap(liste -> creerAvec(req, liste, acteur));
    }

    /** UC10 sans photo (JSON seul) : les photos s'ajoutent ensuite (UC21). */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<AnnonceCreeeResponse>> creerJson(@Valid @RequestBody CreationAnnonceRequest req,
            @AuthenticationPrincipal Acteur acteur) {
        return creerAvec(req, List.of(), acteur);
    }

    private Mono<ResponseEntity<AnnonceCreeeResponse>> creerAvec(CreationAnnonceRequest req,
            List<PhotoBrute> liste, Acteur acteur) {
        return creer.creer(req.toCommande(), liste, acteur)
                .map(c -> ResponseEntity.status(HttpStatus.CREATED).body(new AnnonceCreeeResponse(
                        AnnonceResponse.from(c.annonce(), c.hebergement().id(), c.hebergement().type().name()),
                        HebergementResponse.from(c.hebergement()))));
    }

    /** UC10 — soumission à la modération : 202 (traitement par l'administrateur). */
    @PostMapping("/{id}/soumettre")
    public Mono<ResponseEntity<AnnonceResponse>> soumettre(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return creer.soumettre(id, acteur).map(a -> ResponseEntity.accepted().body(AnnonceResponse.from(a)));
    }

    /** UC20 — 202 si la modification renvoie l'annonce en modération, 200 sinon. */
    @PatchMapping("/{id}")
    public Mono<ResponseEntity<AnnonceResponse>> modifier(@PathVariable UUID id,
            @Valid @RequestBody AnnonceUpdateRequest req, @AuthenticationPrincipal Acteur acteur) {
        return modifier.modifier(id, req.toCommande(), acteur)
                .map(m -> ResponseEntity.status(m.remiseEnModeration() ? HttpStatus.ACCEPTED : HttpStatus.OK)
                        .body(AnnonceResponse.from(m.annonce())));
    }

    @PatchMapping("/{id}/archiver")
    public Mono<ResponseEntity<AnnonceResponse>> archiver(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return archiver.archiver(id, acteur).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    @PatchMapping("/{id}/masquer")
    public Mono<ResponseEntity<AnnonceResponse>> masquer(@PathVariable UUID id, @AuthenticationPrincipal Acteur acteur) {
        return masquer.masquer(id, acteur).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    @PatchMapping("/{id}/republier")
    public Mono<ResponseEntity<AnnonceResponse>> republier(@PathVariable UUID id,
            @AuthenticationPrincipal Acteur acteur) {
        return masquer.republier(id, acteur).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    /** UC2 — public. Dates facultatives : participation estimée sur ces dates (sinon pour une nuit). */
    @GetMapping("/{id}")
    public Mono<ResponseEntity<FicheAnnonceResponse>> fiche(@PathVariable UUID id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arrivee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depart) {
        return fiche.fiche(id, arrivee, depart).map(f -> ResponseEntity.ok(FicheAnnonceResponse.from(f)));
    }

    @GetMapping("/mes-annonces")
    public Mono<ResponseEntity<List<AnnonceResponse>>> mesAnnonces(
            @RequestParam(required = false) StatutAnnonce statut, @AuthenticationPrincipal Acteur acteur) {
        return mesAnnonces.mesAnnonces(acteur, statut)
                .map(r -> AnnonceResponse.from(r.annonce(), r.hebergementId(), r.typeHebergement()))
                .collectList().map(ResponseEntity::ok);
    }

    /** UC21 — ajouter des photos (purge EXIF puis file-core). */
    @PostMapping(path = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<ResponseEntity<AnnonceResponse>> ajouterPhotos(@PathVariable UUID id,
            @RequestPart("photos") Flux<FilePart> fichiers, @AuthenticationPrincipal Acteur acteur) {
        return multipart.lire(fichiers).flatMap(liste -> photos.ajouter(id, liste, acteur))
                .map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    /** UC21 — réordonner les photos. */
    @PatchMapping("/{id}/photos")
    public Mono<ResponseEntity<AnnonceResponse>> reordonnerPhotos(@PathVariable UUID id,
            @Valid @RequestBody PhotosOrdreRequest req, @AuthenticationPrincipal Acteur acteur) {
        return photos.reordonner(id, req.ordre(), acteur).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }

    /** UC21 — supprimer une photo : /api/annonces/{id}/photos?ref={identifiant file-core}. */
    @DeleteMapping("/{id}/photos")
    public Mono<ResponseEntity<AnnonceResponse>> supprimerPhoto(@PathVariable UUID id, @RequestParam String ref,
            @AuthenticationPrincipal Acteur acteur) {
        return photos.supprimer(id, ref, acteur).map(a -> ResponseEntity.ok(AnnonceResponse.from(a)));
    }
}
