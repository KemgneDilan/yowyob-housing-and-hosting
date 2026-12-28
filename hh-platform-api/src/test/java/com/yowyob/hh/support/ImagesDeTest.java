package com.yowyob.hh.support;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.imageio.ImageIO;

/** Images de test : un vrai JPEG auquel on ajoute un segment EXIF portant des coordonnées GPS. */
public final class ImagesDeTest {

    private ImagesDeTest() {
    }

    public static byte[] jpegAvecGps() throws Exception {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 32; x++) {
            for (int y = 0; y < 32; y++) {
                image.setRGB(x, y, (x * 8) << 16 | (y * 8) << 8 | 128);
            }
        }
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(image, "jpg", jpeg);
        byte[] base = jpeg.toByteArray();

        byte[] exif = exifGps();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(base, 0, 2);                       // SOI
        out.write(0xFF);
        out.write(0xE1);                             // APP1
        int longueur = exif.length + 2;
        out.write(longueur >> 8);
        out.write(longueur & 0xFF);
        out.write(exif);
        out.write(base, 2, base.length - 2);
        return out.toByteArray();
    }

    /** "Exif\0\0" + TIFF little-endian : IFD0 → GPS IFD (GPSLatitudeRef = N, GPSLatitude = 4°3'0"). */
    private static byte[] exifGps() {
        ByteBuffer b = ByteBuffer.allocate(6 + 80).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[] {'E', 'x', 'i', 'f', 0, 0});
        b.put(new byte[] {'I', 'I'}).putShort((short) 42).putInt(8);
        b.putShort((short) 1);                                       // IFD0 : 1 entrée
        b.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(26);   // GPSInfo → 26
        b.putInt(0);
        b.putShort((short) 2);                                       // GPS IFD : 2 entrées
        b.putShort((short) 0x0001).putShort((short) 2).putInt(2).put(new byte[] {'N', 0, 0, 0});
        b.putShort((short) 0x0002).putShort((short) 5).putInt(3).putInt(56);   // GPSLatitude → 56
        b.putInt(0);
        b.putInt(4).putInt(1).putInt(3).putInt(1).putInt(0).putInt(1);
        byte[] r = new byte[b.position()];
        b.flip();
        b.get(r);
        return r;
    }
}
