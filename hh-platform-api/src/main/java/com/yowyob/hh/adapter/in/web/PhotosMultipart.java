package com.yowyob.hh.adapter.in.web;

import java.util.List;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.hh.application.port.in.PhotoBrute;
import com.yowyob.hh.config.HhProperties;

/**
 * Lecture des photos multipart : le contenu arrive en flux de {@link DataBuffer}, rassemblé avec un
 * plafond strict (5 Mo) — au-delà, DataBufferLimitException → 413 — puis libéré aussitôt.
 */
@Component
public class PhotosMultipart {

    private final int maxOctets;

    public PhotosMultipart(HhProperties properties) {
        this.maxOctets = (int) properties.photos().maxOctets();
    }

    public Mono<List<PhotoBrute>> lire(Flux<FilePart> parts) {
        if (parts == null) {
            return Mono.just(List.of());
        }
        return parts.concatMap(part -> DataBufferUtils.join(part.content(), maxOctets)
                        .map(buffer -> {
                            try {
                                byte[] octets = new byte[buffer.readableByteCount()];
                                buffer.read(octets);
                                return new PhotoBrute(part.filename(),
                                        part.headers().getContentType() == null ? null
                                                : part.headers().getContentType().toString(), octets);
                            } finally {
                                DataBufferUtils.release(buffer);
                            }
                        }))
                .collectList();
    }
}
