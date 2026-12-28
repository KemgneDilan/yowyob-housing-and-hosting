package com.yowyob.hh.it;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.any;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Socle des tests d'intégration : vrais PostgreSQL/PostGIS, Redis et Kafka (Testcontainers),
 * Kernel simulé par WireMock (les VRAIS adaptateurs RT-Comops sont utilisés), JWT RS256 signés
 * par une clé de test dont la clé publique est donnée à l'API. Conteneurs et contexte Spring sont
 * partagés par toutes les classes de test. Désactivé automatiquement sans Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIT {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("postgis/postgis:16-3.5-alpine").asCompatibleSubstituteFor("postgres"));
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.1");
    static final WireMockServer KERNEL = new WireMockServer(wireMockConfig().dynamicPort());
    static final KeyPair CLES;
    static final Path CLE_PUBLIQUE;

    /** L'hôte des tests : son BusinessActor est approuvé dans le Kernel simulé. */
    protected static final UUID HOTE = UUID.fromString("aaaaaaaa-0000-0000-0000-00000000000a");
    protected static final UUID BA_HOTE = UUID.fromString("bbbbbbbb-0000-0000-0000-00000000000b");
    protected static final String TENANT = "11111111-1111-1111-1111-111111111111";
    protected static final String JETON_HOTE;

    static {
        try {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
            g.initialize(2048);
            CLES = g.generateKeyPair();
            CLE_PUBLIQUE = Files.createTempFile("hh-test-jwt", ".pem");
            Files.writeString(CLE_PUBLIQUE, "-----BEGIN PUBLIC KEY-----\n"
                    + Base64.getMimeEncoder().encodeToString(CLES.getPublic().getEncoded())
                    + "\n-----END PUBLIC KEY-----\n");
            JETON_HOTE = jeton(HOTE, List.of());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void proprietes(DynamicPropertyRegistry r) {
        if (!POSTGRES.isRunning()) {
            POSTGRES.start();
            REDIS.start();
            KAFKA.start();
            KERNEL.start();
        }
        String hote = POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/" + POSTGRES.getDatabaseName();
        r.add("spring.r2dbc.url", () -> "r2dbc:postgresql://" + hote);
        r.add("spring.r2dbc.username", POSTGRES::getUsername);
        r.add("spring.r2dbc.password", POSTGRES::getPassword);
        r.add("spring.liquibase.url", () -> "jdbc:postgresql://" + hote);
        r.add("spring.liquibase.user", POSTGRES::getUsername);
        r.add("spring.liquibase.password", POSTGRES::getPassword);
        r.add("spring.data.redis.host", REDIS::getHost);
        r.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        r.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        r.add("yowyob.kernel.base-url", KERNEL::baseUrl);
        r.add("yowyob.kernel.tenant-id", () -> TENANT);
        r.add("hh.security.public-key-location", () -> "file:" + CLE_PUBLIQUE);
        r.add("hh.kernel.stub-enabled", () -> "false");
        r.add("hh.workers.schedulers-enabled", () -> "false");
    }

    @LocalServerPort
    protected int port;

    @Autowired
    protected DatabaseClient db;

    protected final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    /** Kernel simulé par défaut : seul l'hôte a un BusinessActor ; fichiers acceptés ; settings absents. */
    @BeforeEach
    void kernelParDefaut() {
        KERNEL.resetAll();
        KERNEL.stubFor(any(anyUrl()).atPriority(10).willReturn(aResponse().withStatus(404)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"success\":false,\"data\":null,\"message\":\"Not found\",\"errorCode\":\"NOT_FOUND\"}")));
        KERNEL.stubFor(get(urlPathEqualTo("/api/actors/me")).atPriority(1)
                .withHeader("Authorization", equalTo("Bearer " + JETON_HOTE))
                .willReturn(aResponse().withHeader("Content-Type", "application/json").withBody(
                        "{\"success\":true,\"data\":{\"id\":\"" + BA_HOTE
                                + "\",\"governanceStatus\":\"APPROVED\",\"isActive\":true}}")));
        KERNEL.stubFor(post(urlPathEqualTo("/api/files")).atPriority(1)
                .willReturn(aResponse().withHeader("Content-Type", "application/json")
                        .withBody("{\"success\":true,\"data\":{\"id\":\"file-" + UUID.randomUUID() + "\"}}")));
        KERNEL.stubFor(post(urlPathMatching("/api/administration/.*")).atPriority(1)
                .willReturn(aResponse().withHeader("Content-Type", "application/json")
                        .withBody("{\"success\":true,\"data\":{}}")));
    }

    /** JWT RS256 aux claims du Kernel. */
    protected static String jeton(UUID userId, List<String> permissions) {
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .issuer("kernel-core").subject(userId.toString())
                    .claim("actorId", userId.toString()).claim("principal", "test-" + userId)
                    .claim("tid", TENANT).claim("permissions", permissions).claim("roles", List.of())
                    .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(3600)))
                    .build();
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            jwt.sign(new RSASSASigner(CLES.getPrivate()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected HttpResponse<String> appel(String methode, String chemin, String jeton, String json, String... entetes) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin))
                    .timeout(Duration.ofSeconds(30))
                    .method(methode, json == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(json))
                    .header("Content-Type", "application/json");
            if (jeton != null) {
                b.header("Authorization", "Bearer " + jeton);
            }
            for (int i = 0; i + 1 < entetes.length; i += 2) {
                b.header(entetes[i], entetes[i + 1]);
            }
            return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Hébergement ACTIF de l'hôte, avec son annonce PUBLIEE (contribution de base 3 000 XAF). */
    protected UUID hebergementPublie() {
        UUID heb = UUID.randomUUID();
        UUID ann = UUID.randomUUID();
        db.sql("INSERT INTO hebergement (id, proprietaire_ba_id, type, capacite_max, ville, latitude, longitude, "
                        + "charges_eau, nuits_ouvrables, contribution_base) "
                        + "VALUES (:id, :ba, 'MAISON_ENTIERE', 4, 'Douala', 4.03, 9.70, 60000, 20, 3000)")
                .bind("id", heb).bind("ba", BA_HOTE).then().block();
        db.sql("INSERT INTO annonce (id, proprietaire_ba_id, titre, description, statut, exif_purged) "
                        + "VALUES (:id, :ba, 'Villa test', 'Description', 'PUBLIEE', TRUE)")
                .bind("id", ann).bind("ba", BA_HOTE).then().block();
        db.sql("INSERT INTO annonce_hebergement (annonce_id, hebergement_id) VALUES (:a, :h)")
                .bind("a", ann).bind("h", heb).then().block();
        return heb;
    }

    protected static String demande(UUID hebergementId, LocalDate arrivee, LocalDate depart) {
        return "{\"hebergementId\":\"" + hebergementId + "\",\"dateArrivee\":\"" + arrivee + "\",\"dateDepart\":\""
                + depart + "\",\"nbPersonnes\":2}";
    }

    protected static String champ(String json, String nom) {
        int i = json.indexOf("\"" + nom + "\":\"");
        if (i < 0) {
            return null;
        }
        int debut = i + nom.length() + 4;
        return json.substring(debut, json.indexOf('"', debut));
    }
}
