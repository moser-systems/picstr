package io.picstr.app.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

class ImageMetadataTest {

    @Test
    void readsCaptureTimeAndAllTagsAsJson() throws Exception {
        var metadata = ImageMetadata.read(jpegWithDateTimeOriginal("2024:05:17 14:30:00"));

        assertThat(metadata.takenAt()).isEqualTo(LocalDateTime.of(2024, 5, 17, 14, 30));
        assertThat(metadata.location()).isNull();
        assertThat(metadata.json())
                .contains("\"Exif SubIFD\"")
                .contains("\"Date/Time Original\":\"2024:05:17 14:30:00\"")
                .doesNotContain("\\u0000");
    }

    @Test
    void imageWithoutExifHasNoCaptureTime() throws Exception {
        var metadata = ImageMetadata.read(tinyJpeg());

        assertThat(metadata.takenAt()).isNull();
        assertThat(metadata.location()).isNull();
    }

    @Test
    void unsetOrMalformedExifDatesAreIgnored() {
        assertThat(ImageMetadata.parseExifDate("0000:00:00 00:00:00")).isNull();
        assertThat(ImageMetadata.parseExifDate("    :  :     :  :  ")).isNull();
        assertThat(ImageMetadata.parseExifDate(null)).isNull();
        assertThat(ImageMetadata.parseExifDate("2024:05:17 14:30:00 ")).isEqualTo(LocalDateTime.of(2024, 5, 17, 14, 30));
    }

    /**
     * A tiny JPEG with an APP1 Exif segment holding only IFD0 -> Exif SubIFD -> DateTimeOriginal (big-endian TIFF).
     */
    static byte[] jpegWithDateTimeOriginal(String date) throws IOException {
        var tiff = ByteBuffer.allocate(64);
        tiff.put("MM".getBytes(StandardCharsets.US_ASCII)).putShort((short) 42).putInt(8);
        // IFD0 at 8: one entry, ExifIFDPointer (0x8769, LONG) -> 26
        tiff.putShort((short) 1).putShort((short) 0x8769).putShort((short) 4).putInt(1).putInt(26).putInt(0);
        // Exif SubIFD at 26: one entry, DateTimeOriginal (0x9003, ASCII, 20 bytes) -> 44
        tiff.putShort((short) 1).putShort((short) 0x9003).putShort((short) 2).putInt(20).putInt(44).putInt(0);
        tiff.put((date + "\0").getBytes(StandardCharsets.US_ASCII));

        var jpeg = tinyJpeg();
        var out = new ByteArrayOutputStream();
        out.write(jpeg, 0, 2); // SOI
        var length = 2 + 6 + tiff.capacity();
        out.write(new byte[] {(byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length});
        out.write("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        out.write(tiff.array());
        out.write(jpeg, 2, jpeg.length - 2);
        return out.toByteArray();
    }

    static byte[] tinyJpeg() throws IOException {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "jpg", out);
        return out.toByteArray();
    }
}
