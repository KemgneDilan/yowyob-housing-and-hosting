package com.yowyob.hh.adapter.in.web.security;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.Acteur;
import com.yowyob.hh.config.HhProperties;

/**
 * Valide un JWT RS256 émis par le Kernel (auth-core) : signature par la clé publique publiée dans
 * le JWKS du Kernel (ou une clé PEM locale en développement), expiration, émetteur « kernel-core ».
 * L'API n'émet jamais de jeton : elle est serveur de ressources. Les claims suivent ceux observés
 * sur les projets Yowyob : sub, principal, tid (tenant), oid (organisation), actorId / actor,
 * permissions, roles.
 */
public class JwtRS256Validator {

    private final NimbusReactiveJwtDecoder decoder;

    public JwtRS256Validator(HhProperties.Security security) {
        this.decoder = security.publicKeyLocation() != null && !security.publicKeyLocation().isBlank()
                ? NimbusReactiveJwtDecoder.withPublicKey(cle(security.publicKeyLocation()))
                        .signatureAlgorithm(SignatureAlgorithm.RS256).build()
                : NimbusReactiveJwtDecoder.withJwkSetUri(security.jwksUri())
                        .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        OAuth2TokenValidator<Jwt> validateur = security.issuer() == null || security.issuer().isBlank()
                ? JwtValidators.createDefault()
                : JwtValidators.createDefaultWithIssuer(security.issuer());
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validateur));
    }

    public Mono<Jwt> valider(String jwt) {
        return decoder.decode(jwt);
    }

    /** Utilisateur décrit par le jeton. Autorités = permissions + rôles (et ROLE_ + rôle). */
    public static Acteur acteur(Jwt jwt) {
        UUID userId = uuid(jwt.getSubject());
        String actor = jwt.hasClaim("actorId") ? jwt.getClaimAsString("actorId") : jwt.getClaimAsString("actor");
        Set<String> autorites = new HashSet<>(liste(jwt.getClaim("permissions")));
        for (String role : liste(jwt.getClaim("roles"))) {
            autorites.add(role);
            autorites.add("ROLE_" + role);
        }
        return new Acteur(userId, actor == null || actor.isBlank() ? userId : uuid(actor),
                jwt.getClaimAsString("principal"), autorites);
    }

    /** Identifiant tel quel s'il s'agit d'un UUID ; sinon UUID stable dérivé (sujets non-UUID). */
    static UUID uuid(String valeur) {
        try {
            return UUID.fromString(valeur);
        } catch (IllegalArgumentException e) {
            return UUID.nameUUIDFromBytes(valeur.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static List<String> liste(Object claim) {
        if (claim instanceof Collection<?> c) {
            return c.stream().map(Object::toString).toList();
        }
        if (claim instanceof String s && !s.isBlank()) {
            return List.of(s.split("[ ,]+"));
        }
        return List.of();
    }

    private static RSAPublicKey cle(String location) {
        try (var in = new DefaultResourceLoader().getResource(location).getInputStream()) {
            String pem = new String(in.readAllBytes(), StandardCharsets.US_ASCII)
                    .replaceAll("-----(BEGIN|END) PUBLIC KEY-----", "").replaceAll("\\s", "");
            return (RSAPublicKey) KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(pem)));
        } catch (Exception e) {
            throw new IllegalStateException("Clé publique JWT illisible : " + location, e);
        }
    }
}
