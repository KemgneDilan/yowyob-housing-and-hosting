package com.yowyob.hh.it;

import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.GpsDirectory;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.yowyob.hh.support.ImagesDeTest;

/**
 * I6 — une photo portant des coordonnées GPS est envoyée via l'API (UC21) : le fichier qui arrive
 * dans file-core (Kernel simulé) ne contient plus aucune métadonnée GPS.
 */
class ExifPurgeIT extends AbstractIT {

    @Test
    void photoAvecGps_arriveSansGpsDansFileCore() throws Exception {
        byte[] photo = ImagesDeTest.jpegAvecGps();
        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(photo))
                .containsDirectoryOfType(GpsDirectory.class)).as("précondition : la photo porte du GPS").isTrue();

        UUID annonce = db.sql("SELECT annonce_id FROM annonce_hebergement WHERE hebergement_id = :h")
                .bind("h", hebergementPublie()).map(row -> row.get("annonce_id", UUID.class)).one().block();

        String frontiere = "hh-" + UUID.randomUUID();
        byte[] corps = multipart(frontiere, photo);
        HttpResponse<String> r = http.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/api/annonces/" + annonce + "/photos"))
                .header("Authorization", "Bearer " + JETON_HOTE)
                .header("Content-Type", "multipart/form-data; boundary=" + frontiere)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corps)).build(), HttpResponse.BodyHandlers.ofString());

        assertThat(r.statusCode()).isEqualTo(200);
        assertThat(r.body()).contains("\"exifPurged\":true");
        List<LoggedRequest> envois = KERNEL.findAll(postRequestedFor(urlPathEqualTo("/api/files")));
        assertThat(envois).hasSize(1);
        byte[] recu = envois.get(0).getPart("file").getBody().asBytes();
        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(recu))
                .containsDirectoryOfType(GpsDirectory.class)).isFalse();
        assertThat(recu.length).isLessThan(photo.length);
    }

    private static byte[] multipart(String frontiere, byte[] photo) {
        String entete = "--" + frontiere + "\r\nContent-Disposition: form-data; name=\"photos\"; filename=\"gps.jpg\""
                + "\r\nContent-Type: image/jpeg\r\n\r\n";
        String fin = "\r\n--" + frontiere + "--\r\n";
        byte[] a = entete.getBytes(StandardCharsets.UTF_8);
        byte[] c = fin.getBytes(StandardCharsets.UTF_8);
        byte[] tout = new byte[a.length + photo.length + c.length];
        System.arraycopy(a, 0, tout, 0, a.length);
        System.arraycopy(photo, 0, tout, a.length, photo.length);
        System.arraycopy(c, 0, tout, a.length + photo.length, c.length);
        return tout;
    }
}
