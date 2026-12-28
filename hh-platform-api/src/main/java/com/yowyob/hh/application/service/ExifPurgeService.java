package com.yowyob.hh.application.service;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.GpsDirectory;
import com.drew.metadata.iptc.IptcDirectory;
import com.drew.metadata.xmp.XmpDirectory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.springframework.stereotype.Service;
import com.yowyob.hh.domain.exception.BusinessRuleException;

/**
 * Invariant I6 : retire les métadonnées (EXIF, GPS, XMP, IPTC, commentaires) d'une photo avant
 * qu'elle ne quitte le serveur. Purge SANS PERTE : les segments de métadonnées sont supprimés, les
 * données d'image restent identiques octet pour octet (pas de recompression). JPEG et PNG.
 * Opération purement CPU : l'appelant l'exécute sur {@code Schedulers.boundedElastic()}.
 * La vérification finale relit l'image avec metadata-extractor : une photo encore porteuse de
 * coordonnées GPS n'est jamais renvoyée.
 */
@Service
public class ExifPurgeService {

    private static final Set<String> CHUNKS_PNG_RETIRES = Set.of("eXIf", "tEXt", "zTXt", "iTXt", "tIME");

    public byte[] purger(byte[] photoBytes) {
        if (photoBytes == null || photoBytes.length < 8) {
            throw new BusinessRuleException("Photo vide ou illisible.");
        }
        byte[] purgee;
        if (estJpeg(photoBytes)) {
            purgee = purgerJpeg(photoBytes);
        } else if (estPng(photoBytes)) {
            purgee = purgerPng(photoBytes);
        } else {
            throw new BusinessRuleException("Format de photo non pris en charge : JPEG ou PNG uniquement.");
        }
        verifierSansMetadonnees(purgee);
        return purgee;
    }

    public static boolean estJpeg(byte[] b) {
        return (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8;
    }

    public static boolean estPng(byte[] b) {
        return (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }

    /**
     * Parcourt les segments jusqu'au début des données compressées (SOS) : APP1..APP15 (EXIF, XMP,
     * IPTC…) et COM sont omis ; APP0 (JFIF) et les tables nécessaires au décodage sont conservés.
     */
    private byte[] purgerJpeg(byte[] in) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(0xFF);
        out.write(0xD8);
        int i = 2;
        while (i < in.length) {
            if ((in[i] & 0xFF) != 0xFF) {
                throw new BusinessRuleException("Fichier JPEG corrompu.");
            }
            int marker = in[i + 1] & 0xFF;
            if (marker == 0xFF) {            // octet de bourrage
                i++;
                continue;
            }
            if (marker == 0xD9) {            // fin d'image sans données : on recopie et on s'arrête
                out.write(in, i, 2);
                break;
            }
            if (marker >= 0xD0 && marker <= 0xD7 || marker == 0x01) {   // marqueurs sans longueur
                out.write(in, i, 2);
                i += 2;
                continue;
            }
            int longueur = ((in[i + 2] & 0xFF) << 8) | (in[i + 3] & 0xFF);
            int fin = i + 2 + longueur;
            if (longueur < 2 || fin > in.length) {
                throw new BusinessRuleException("Fichier JPEG corrompu.");
            }
            boolean metadonnee = (marker >= 0xE1 && marker <= 0xEF) || marker == 0xFE;
            if (!metadonnee) {
                out.write(in, i, fin - i);
            }
            if (marker == 0xDA) {            // SOS : le reste est l'image compressée, recopiée telle quelle
                out.write(in, fin, in.length - fin);
                break;
            }
            i = fin;
        }
        return out.toByteArray();
    }

    /** PNG : chunks de texte, d'horodatage et EXIF omis, les autres recopiés avec leur CRC. */
    private byte[] purgerPng(byte[] in) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(in, 0, 8);
        int i = 8;
        while (i + 8 <= in.length) {
            int longueur = ((in[i] & 0xFF) << 24) | ((in[i + 1] & 0xFF) << 16) | ((in[i + 2] & 0xFF) << 8)
                    | (in[i + 3] & 0xFF);
            int fin = i + 12 + longueur;
            if (longueur < 0 || fin > in.length) {
                throw new BusinessRuleException("Fichier PNG corrompu.");
            }
            String type = new String(in, i + 4, 4, StandardCharsets.US_ASCII);
            if (!CHUNKS_PNG_RETIRES.contains(type)) {
                out.write(in, i, fin - i);
            }
            i = fin;
            if ("IEND".equals(type)) {
                break;
            }
        }
        return out.toByteArray();
    }

    private void verifierSansMetadonnees(byte[] image) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(image), image.length);
            boolean reste = metadata.containsDirectoryOfType(GpsDirectory.class)
                    || metadata.containsDirectoryOfType(ExifIFD0Directory.class)
                    || metadata.containsDirectoryOfType(ExifSubIFDDirectory.class)
                    || metadata.containsDirectoryOfType(XmpDirectory.class)
                    || metadata.containsDirectoryOfType(IptcDirectory.class);
            if (reste) {
                throw new BusinessRuleException("Impossible de retirer les métadonnées de cette photo.");
            }
        } catch (BusinessRuleException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessRuleException("Photo illisible après nettoyage.", e);
        }
    }
}
