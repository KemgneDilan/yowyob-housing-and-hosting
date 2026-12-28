package com.yowyob.hh.adapter.out.kernel;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import com.yowyob.hh.application.port.out.FileClient;
import com.yowyob.hh.domain.exception.ServiceUnavailableException;

/**
 * Adaptateur file-core, bâti sur le client généré {@link FileKernelClient} (non modifié) : son
 * {@code post} accepte un corps multipart, que WebClient encode en multipart/form-data.
 */
@Component
@ConditionalOnProperty(name = "hh.kernel.stub-enabled", havingValue = "false", matchIfMissing = true)
public class RTComopsFileClient implements FileClient {

    private final FileKernelClient client;
    private final KernelCircuitBreaker circuitBreaker;
    private final KernelReponse reponse;

    public RTComopsFileClient(FileKernelClient client, KernelCircuitBreaker circuitBreaker, KernelReponse reponse) {
        this.client = client;
        this.circuitBreaker = circuitBreaker;
        this.reponse = reponse;
    }

    @Override
    public Mono<String> uploadFichier(Fichier fichier) {
        MultipartBodyBuilder corps = new MultipartBodyBuilder();
        corps.part("file", new ByteArrayResource(fichier.contenu()) {
                    @Override
                    public String getFilename() {
                        return fichier.nom();
                    }
                })
                .contentType(MediaType.parseMediaType(fichier.contentType()));
        String chemin = "/api/files?public=" + fichier.publique() + "&documentType=LISTING_PHOTO";
        return circuitBreaker.call(client.post(chemin, corps.build()))
                .map(r -> identifiant(reponse.data(r)));
    }

    @Override
    public Mono<String> downloadFichier(String reference) {
        return circuitBreaker.call(client.get("/" + reference + "/signed-url"))
                .map(r -> {
                    JsonNode data = reponse.data(r);
                    String url = data.isString() ? data.asString() : reponse.texte(data, "url", "signedUrl");
                    if (url == null) {
                        throw new ServiceUnavailableException("file-core n'a pas renvoyé d'URL signée.");
                    }
                    return url;
                });
    }

    @Override
    public Mono<Void> rattacher(String reference, String cibleType, String cibleId) {
        return circuitBreaker.call(client.post("/api/document-hub/links",
                Map.of("fileId", reference, "targetType", cibleType, "targetId", cibleId))).then();
    }

    private String identifiant(JsonNode data) {
        String id = reponse.texte(data, "id", "fileId");
        if (id == null) {
            throw new ServiceUnavailableException("file-core n'a pas renvoyé d'identifiant de fichier.");
        }
        return id;
    }
}
