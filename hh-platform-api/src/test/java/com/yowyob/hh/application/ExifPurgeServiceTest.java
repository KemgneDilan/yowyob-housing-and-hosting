package com.yowyob.hh.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.GpsDirectory;
import java.io.ByteArrayInputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import com.yowyob.hh.application.service.ExifPurgeService;
import com.yowyob.hh.domain.exception.BusinessRuleException;
import com.yowyob.hh.support.ImagesDeTest;

class ExifPurgeServiceTest {

    private final ExifPurgeService service = new ExifPurgeService();

    @Test
    void jpegAvecGps_purgeSansPerte() throws Exception {
        byte[] origine = ImagesDeTest.jpegAvecGps();
        byte[] purgee = service.purger(origine);

        assertThat(ImageMetadataReader.readMetadata(new ByteArrayInputStream(purgee))
                .containsDirectoryOfType(GpsDirectory.class)).isFalse();
        // L'image reste lisible et identique en dimensions (pas de recompression).
        var image = ImageIO.read(new ByteArrayInputStream(purgee));
        assertThat(image.getWidth()).isEqualTo(32);
        // Les données compressées (après SOS) sont recopiées octet pour octet.
        assertThat(Arrays.copyOfRange(purgee, purgee.length - 64, purgee.length))
                .isEqualTo(Arrays.copyOfRange(origine, origine.length - 64, origine.length));
    }

    @Test
    void formatInconnu_refuse() {
        assertThatThrownBy(() -> service.purger("GIF89a-pas-une-photo".getBytes()))
                .isInstanceOf(BusinessRuleException.class);
    }
}
