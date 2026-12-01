package io.picstr.app.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.lang.GeoLocation;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.GpsDirectory;
import tools.jackson.databind.json.JsonMapper;

/** What is read from an image file's metadata: GPS position, capture time and all tags as JSON. */
record ImageMetadata(GeoLocation location, LocalDateTime takenAt, String json) {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final DateTimeFormatter EXIF_DATE = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");

    static ImageMetadata read(byte[] image) throws ImageProcessingException, IOException {
        var metadata = ImageMetadataReader.readMetadata(new ByteArrayInputStream(image));

        GeoLocation location = null;
        var gps = metadata.getFirstDirectoryOfType(GpsDirectory.class);
        if (gps != null && gps.containsTag(GpsDirectory.TAG_LATITUDE)) {
            location = gps.getGeoLocation();
        }

        var exif = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);
        var takenAt = exif == null ? null : parseExifDate(exif.getString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL));

        var tags = new LinkedHashMap<String, Map<String, String>>();
        for (var directory : metadata.getDirectories()) {
            var values = new LinkedHashMap<String, String>();
            for (var tag : directory.getTags()) {
                // PostgreSQL's jsonb rejects NUL characters, which EXIF strings often end with
                var description = tag.getDescription() == null ? "" : tag.getDescription().replace("\u0000", "").strip();
                if (!description.isEmpty()) {
                    values.put(tag.getTagName(), description);
                }
            }
            if (!values.isEmpty()) {
                tags.merge(directory.getName(), values, (a, b) -> {
                    a.putAll(b);
                    return a;
                });
            }
        }
        return new ImageMetadata(location, takenAt, tags.isEmpty() ? null : JSON.writeValueAsString(tags));
    }

    /** EXIF dates look like "2024:05:17 14:30:00" without a time zone; unset ones are "0000:00:00 00:00:00". */
    static LocalDateTime parseExifDate(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.strip(), EXIF_DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
