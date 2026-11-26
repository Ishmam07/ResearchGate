
package com.researchconnect.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PrivateVerificationDocumentStorageServiceTest {

    private static final long MAX_UPLOAD_BYTES =
            5L * 1024 * 1024;

    @TempDir
    Path temporaryDirectory;

    private PrivateVerificationDocumentStorageService storageService;

    private Path storageDirectory;

    @BeforeEach
    void setUp() {

        storageDirectory =
                temporaryDirectory.resolve("private-documents");

        storageService =
                new PrivateVerificationDocumentStorageService(
                        storageDirectory.toString()
                );

        storageService.initializeStorage();
    }

    // ==========================================
    // VALID JPEG STORAGE
    // ==========================================

    @Test
    void storesAndReadsValidJpeg() throws IOException {

        byte[] originalImage = createImage(
                "jpeg",
                BufferedImage.TYPE_INT_RGB,
                640,
                480
        );

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "university-id.jpg",
                        "image/jpeg",
                        originalImage
                );

        var storedDocument =
                storageService.store(uploadedFile);

        assertNotNull(storedDocument.storageKey());

        assertEquals(
                "image/jpeg",
                storedDocument.contentType()
        );

        assertTrue(storedDocument.fileSizeBytes() > 0);
        assertNotNull(storedDocument.sha256Hex());

        assertEquals(
                64,
                storedDocument.sha256Hex().length()
        );

        Path storedPath = storageDirectory.resolve(
                storedDocument.storageKey() + ".jpg"
        );

        assertTrue(Files.isRegularFile(storedPath));
        assertFalse(Files.isSymbolicLink(storedPath));

        byte[] storedBytes = storageService.read(
                storedDocument.storageKey(),
                storedDocument.contentType(),
                storedDocument.sha256Hex()
        );

        assertNotNull(storedBytes);
        assertTrue(storedBytes.length > 0);

        assertEquals(
                storedDocument.fileSizeBytes(),
                storedBytes.length
        );

        BufferedImage decodedStoredImage =
                ImageIO.read(
                        new java.io.ByteArrayInputStream(storedBytes)
                );

        assertNotNull(decodedStoredImage);

        assertEquals(640, decodedStoredImage.getWidth());
        assertEquals(480, decodedStoredImage.getHeight());
    }

    // ==========================================
    // VALID PNG STORAGE
    // ==========================================

    @Test
    void storesAndReadsValidPng() throws IOException {

        byte[] originalImage = createImage(
                "png",
                BufferedImage.TYPE_INT_ARGB,
                500,
                350
        );

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "university-id.png",
                        "image/png",
                        originalImage
                );

        var storedDocument =
                storageService.store(uploadedFile);

        assertEquals(
                "image/png",
                storedDocument.contentType()
        );

        Path storedPath = storageDirectory.resolve(
                storedDocument.storageKey() + ".png"
        );

        assertTrue(Files.isRegularFile(storedPath));

        byte[] storedBytes = storageService.read(
                storedDocument.storageKey(),
                storedDocument.contentType(),
                storedDocument.sha256Hex()
        );

        BufferedImage decodedImage = ImageIO.read(
                new java.io.ByteArrayInputStream(storedBytes)
        );

        assertNotNull(decodedImage);

        assertEquals(500, decodedImage.getWidth());
        assertEquals(350, decodedImage.getHeight());
    }

    // ==========================================
    // EMPTY FILE REJECTION
    // ==========================================

    @Test
    void rejectsEmptyFile() {

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "empty.jpg",
                        "image/jpeg",
                        new byte[0]
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(uploadedFile)
        );
    }

    // ==========================================
    // NULL FILE REJECTION
    // ==========================================

    @Test
    void rejectsNullFile() {

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(null)
        );
    }

    // ==========================================
    // OVERSIZED FILE REJECTION
    // ==========================================

    @Test
    void rejectsFileLargerThanFiveMegabytes() {

        byte[] oversizedBytes = new byte[
                (int) MAX_UPLOAD_BYTES + 1
                ];

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "oversized.jpg",
                        "image/jpeg",
                        oversizedBytes
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(uploadedFile)
        );
    }

    // ==========================================
    // UNSUPPORTED CONTENT TYPE
    // ==========================================

    @Test
    void rejectsUnsupportedContentType() {

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "document.pdf",
                        "application/pdf",
                        new byte[]{1, 2, 3, 4}
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(uploadedFile)
        );
    }

    // ==========================================
    // MIME TYPE MISMATCH
    // ==========================================

    @Test
    void rejectsImageWhenDeclaredMimeTypeDoesNotMatchActualFormat()
            throws IOException {

        byte[] pngBytes = createImage(
                "png",
                BufferedImage.TYPE_INT_ARGB,
                100,
                100
        );

        // Actual bytes are PNG, but request declares JPEG.

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "fake.jpg",
                        "image/jpeg",
                        pngBytes
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(uploadedFile)
        );
    }

    // ==========================================
    // MALFORMED IMAGE REJECTION
    // ==========================================

    @Test
    void rejectsMalformedImageBytes() {

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "fake.jpg",
                        "image/jpeg",
                        "This is not an image.".getBytes()
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(uploadedFile)
        );
    }

    // ==========================================
    // IMAGE DIMENSION LIMIT
    // ==========================================

    @Test
    void rejectsImageWithExcessiveDimension()
            throws IOException {

        byte[] oversizedImage = createImage(
                "jpeg",
                BufferedImage.TYPE_INT_RGB,
                8001,
                1
        );

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "large-dimension.jpg",
                        "image/jpeg",
                        oversizedImage
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.store(uploadedFile)
        );
    }

    // ==========================================
    // CHECKSUM / TAMPERING DETECTION
    // ==========================================

    @Test
    void detectsModifiedStoredImage() throws IOException {

        byte[] imageBytes = createImage(
                "jpeg",
                BufferedImage.TYPE_INT_RGB,
                100,
                100
        );

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "id-card.jpg",
                        "image/jpeg",
                        imageBytes
                );

        var storedDocument =
                storageService.store(uploadedFile);

        Path storedPath = storageDirectory.resolve(
                storedDocument.storageKey() + ".jpg"
        );

        // Simulate unauthorized modification of stored data.

        Files.write(
                storedPath,
                new byte[]{1, 2, 3, 4, 5}
        );

        assertThrows(
                IllegalStateException.class,
                () -> storageService.read(
                        storedDocument.storageKey(),
                        storedDocument.contentType(),
                        storedDocument.sha256Hex()
                )
        );
    }

    // ==========================================
    // DOCUMENT DELETION
    // ==========================================

    @Test
    void deletesStoredImage() throws IOException {

        byte[] imageBytes = createImage(
                "jpeg",
                BufferedImage.TYPE_INT_RGB,
                100,
                100
        );

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "id-card.jpg",
                        "image/jpeg",
                        imageBytes
                );

        var storedDocument =
                storageService.store(uploadedFile);

        Path storedPath = storageDirectory.resolve(
                storedDocument.storageKey() + ".jpg"
        );

        assertTrue(Files.exists(storedPath));

        storageService.delete(
                storedDocument.storageKey(),
                storedDocument.contentType()
        );

        // Repeated deletion is safe. This supports retry after a database
        // transaction fails after the physical file has already been removed.
        storageService.delete(
                storedDocument.storageKey(),
                storedDocument.contentType()
        );

        assertFalse(Files.exists(storedPath));

        assertThrows(
                IllegalStateException.class,
                () -> storageService.read(
                        storedDocument.storageKey(),
                        storedDocument.contentType(),
                        storedDocument.sha256Hex()
                )
        );
    }

    // ==========================================
    // UUID-BASED STORAGE KEYS
    // ==========================================

    @Test
    void generatesRandomStorageKeyInsteadOfUsingOriginalFilename()
            throws IOException {

        byte[] imageBytes = createImage(
                "jpeg",
                BufferedImage.TYPE_INT_RGB,
                100,
                100
        );

        MockMultipartFile uploadedFile =
                new MockMultipartFile(
                        "document",
                        "../../secret/application.properties",
                        "image/jpeg",
                        imageBytes
                );

        var storedDocument =
                storageService.store(uploadedFile);

        assertDoesNotThrow(
                () -> UUID.fromString(
                        storedDocument.storageKey().toString()
                )
        );

        assertTrue(
                Files.isRegularFile(
                        storageDirectory.resolve(
                                storedDocument.storageKey() + ".jpg"
                        )
                )
        );

        assertFalse(
                Files.exists(
                        temporaryDirectory.resolve(
                                "secret/application.properties"
                        )
                )
        );
    }

    // ==========================================
    // INVALID STORAGE CONTENT TYPE
    // ==========================================

    @Test
    void rejectsInvalidContentTypeDuringRead() {

        UUID storageKey = UUID.randomUUID();

        assertThrows(
                IllegalArgumentException.class,
                () -> storageService.read(
                        storageKey,
                        "application/pdf",
                        "0".repeat(64)
                )
        );
    }

    // ==========================================
    // IMAGE GENERATION HELPER
    // ==========================================

    private byte[] createImage(
            String format,
            int imageType,
            int width,
            int height
    ) throws IOException {

        BufferedImage image = new BufferedImage(
                width,
                height,
                imageType
        );

        // Fill image with visible pixel data.

        for (int y = 0; y < height; y++) {

            for (int x = 0; x < width; x++) {

                image.setRGB(
                        x,
                        y,
                        imageType == BufferedImage.TYPE_INT_RGB
                                ? 0xFF336699
                                : 0x80336699
                );
            }
        }

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        boolean written = ImageIO.write(
                image,
                format,
                output
        );

        assertTrue(
                written,
                "Test image encoder must support " + format
        );

        return output.toByteArray();
    }
}
