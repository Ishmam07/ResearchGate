
package com.researchconnect.service.impl;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PrivateVerificationDocumentStorageService {

    private static final long MAX_UPLOAD_BYTES =
            5L * 1024 * 1024;

    private static final long MAX_IMAGE_PIXELS =
            12_000_000L;

    private static final int MAX_IMAGE_DIMENSION = 8000;

    private static final Set<String> ALLOWED_CONTENT_TYPES =
            Set.of(
                    "image/jpeg",
                    "image/png"
            );

    private final String configuredDirectory;

    private Path storageRoot;

    public PrivateVerificationDocumentStorageService(
            @Value(
                    "${researchconnect.storage.private-document-directory}"
            )
            String configuredDirectory
    ) {
        this.configuredDirectory = configuredDirectory;
    }

    // ==========================================
    // INITIALIZE PRIVATE STORAGE
    // ==========================================

    @PostConstruct
    public void initializeStorage() {

        try {

            Path configuredPath = Path
                    .of(configuredDirectory)
                    .toAbsolutePath()
                    .normalize();

            // Reject a symbolic link at the storage root.

            if (Files.isSymbolicLink(configuredPath)) {

                throw new IllegalStateException(
                        "Private document storage cannot be a symbolic link."
                );
            }

            Files.createDirectories(configuredPath);

            if (Files.isSymbolicLink(configuredPath)
                    || !Files.isDirectory(
                    configuredPath,
                    LinkOption.NOFOLLOW_LINKS
            )) {

                throw new IllegalStateException(
                        "Private document storage directory is invalid."
                );
            }

            storageRoot = configuredPath.toRealPath(
                    LinkOption.NOFOLLOW_LINKS
            );

            // On POSIX systems, owner access only.

            restrictPermissions(
                    storageRoot,
                    Set.of(
                            PosixFilePermission.OWNER_READ,
                            PosixFilePermission.OWNER_WRITE,
                            PosixFilePermission.OWNER_EXECUTE
                    )
            );

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to initialize private document storage.",
                    exception
            );
        }
    }

    // ==========================================
    // STORE A VALIDATED IMAGE
    // ==========================================

    public StoredDocument store(MultipartFile file) {

        validateStorageInitialized();

        if (file == null || file.isEmpty()) {

            throw new IllegalArgumentException(
                    "An ID-card image is required."
            );
        }

        if (file.getSize() <= 0
                || file.getSize() > MAX_UPLOAD_BYTES) {

            throw new IllegalArgumentException(
                    "ID-card image must not exceed 5 MB."
            );
        }

        String declaredContentType = file.getContentType();

        if (declaredContentType == null
                || !ALLOWED_CONTENT_TYPES.contains(
                declaredContentType
                        .strip()
                        .toLowerCase(Locale.ROOT)
        )) {

            throw new IllegalArgumentException(
                    "Only JPEG and PNG ID-card images are accepted."
            );
        }

        final byte[] originalBytes;

        try {

            originalBytes = file.getBytes();

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to read uploaded ID-card image.",
                    exception
            );
        }

        if (originalBytes.length == 0
                || originalBytes.length > MAX_UPLOAD_BYTES) {

            throw new IllegalArgumentException(
                    "Invalid ID-card image size."
            );
        }

        NormalizedImage normalizedImage =
                normalizeImage(
                        originalBytes,
                        declaredContentType
                );

        byte[] storedBytes = normalizedImage.bytes();

        if (storedBytes.length == 0
                || storedBytes.length > MAX_UPLOAD_BYTES) {

            throw new IllegalArgumentException(
                    "Processed ID-card image exceeds the allowed size."
            );
        }

        UUID storageKey = UUID.randomUUID();

        Path destination = resolveStoragePath(
                storageKey,
                normalizedImage.contentType()
        );

        String sha256Hex = calculateSha256(storedBytes);

        try {

            // CREATE_NEW prevents accidental file replacement.

            try (OutputStream outputStream =
                         Files.newOutputStream(
                                 destination,
                                 StandardOpenOption.CREATE_NEW,
                                 StandardOpenOption.WRITE
                         )) {

                outputStream.write(storedBytes);
            }

            // Restrict the stored image to owner access.

            restrictPermissions(
                    destination,
                    Set.of(
                            PosixFilePermission.OWNER_READ,
                            PosixFilePermission.OWNER_WRITE
                    )
            );

            return new StoredDocument(
                    storageKey,
                    normalizedImage.contentType(),
                    storedBytes.length,
                    sha256Hex
            );

        } catch (IOException exception) {

            // Remove a partially written file.

            try {
                Files.deleteIfExists(destination);
            } catch (IOException cleanupFailure) {
                exception.addSuppressed(cleanupFailure);
            }

            throw new IllegalStateException(
                    "Unable to store private ID-card image.",
                    exception
            );
        }
    }

    // ==========================================
    // READ A PRIVATE IMAGE
    // ==========================================

    /*
     * Authorization must be completed by the calling service
     * before this method is invoked.
     *
     * This method only reads the requested private file
     * and checks its integrity.
     */

    public byte[] read(
            UUID storageKey,
            String contentType,
            String expectedSha256Hex
    ) {

        validateStorageInitialized();

        Path source = resolveStoragePath(
                storageKey,
                contentType
        );

        if (Files.isSymbolicLink(source)
                || !Files.isRegularFile(
                source,
                LinkOption.NOFOLLOW_LINKS
        )) {

            throw new IllegalStateException(
                    "Private verification document is unavailable."
            );
        }

        try {

            long fileSize = Files.size(source);

            if (fileSize <= 0 || fileSize > MAX_UPLOAD_BYTES) {

                throw new IllegalStateException(
                        "Stored verification document has an invalid size."
                );
            }

            byte[] bytes = Files.readAllBytes(source);

            String actualChecksum = calculateSha256(bytes);

            if (expectedSha256Hex == null
                    || !MessageDigest.isEqual(
                    actualChecksum.getBytes(StandardCharsets.US_ASCII),
                    expectedSha256Hex
                            .getBytes(StandardCharsets.US_ASCII)
            )) {

                throw new IllegalStateException(
                        "Private verification document integrity check failed."
                );
            }

            return bytes;

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to read private verification document.",
                    exception
            );
        }
    }

    // ==========================================
    // DELETE A PRIVATE IMAGE
    // ==========================================

    public void delete(
            UUID storageKey,
            String contentType
    ) {

        validateStorageInitialized();

        Path target = resolveStoragePath(
                storageKey,
                contentType
        );

        if (Files.isSymbolicLink(target)) {

            throw new IllegalStateException(
                    "Refusing to delete a symbolic link."
            );
        }

        try {

            Files.deleteIfExists(target);

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to delete private verification document.",
                    exception
            );
        }
    }

    // ==========================================
    // NORMALIZE AND INSPECT IMAGE
    // ==========================================

    private NormalizedImage normalizeImage(
            byte[] originalBytes,
            String declaredContentType
    ) {

        try (
                ImageInputStream imageInput =
                        ImageIO.createImageInputStream(
                                new ByteArrayInputStream(originalBytes)
                        )
        ) {

            if (imageInput == null) {

                throw invalidImage();
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(imageInput);

            if (!readers.hasNext()) {

                throw invalidImage();
            }

            ImageReader reader = readers.next();

            try {

                reader.setInput(
                        imageInput,
                        true,
                        true
                );

                String actualFormat = reader
                        .getFormatName()
                        .toLowerCase(Locale.ROOT);

                String actualContentType = switch (actualFormat) {

                    case "jpg", "jpeg" -> "image/jpeg";

                    case "png" -> "image/png";

                    default -> throw invalidImage();
                };

                // Declared and actual formats must match.

                if (!actualContentType.equalsIgnoreCase(
                        declaredContentType.strip()
                )) {

                    throw invalidImage();
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0
                        || height <= 0
                        || width > MAX_IMAGE_DIMENSION
                        || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS) {

                    throw new IllegalArgumentException(
                            "ID-card image dimensions are not allowed."
                    );
                }

                BufferedImage decodedImage = reader.read(0);

                if (decodedImage == null
                        || decodedImage.getWidth() != width
                        || decodedImage.getHeight() != height) {

                    throw invalidImage();
                }

                BufferedImage normalizedImage =
                        createCleanImage(
                                decodedImage,
                                actualContentType
                        );

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream();

                String outputFormat =
                        actualContentType.equals("image/jpeg")
                                ? "jpeg"
                                : "png";

                boolean written = ImageIO.write(
                        normalizedImage,
                        outputFormat,
                        output
                );

                if (!written) {

                    throw invalidImage();
                }

                return new NormalizedImage(
                        actualContentType,
                        output.toByteArray()
                );

            } finally {

                reader.dispose();
            }

        } catch (IOException exception) {

            throw invalidImage();
        }
    }

    // ==========================================
    // CREATE A CLEAN IMAGE WITHOUT SOURCE METADATA
    // ==========================================

    private BufferedImage createCleanImage(
            BufferedImage source,
            String contentType
    ) {

        boolean jpeg = "image/jpeg".equals(contentType);

        int imageType = jpeg
                ? BufferedImage.TYPE_INT_RGB
                : source.getColorModel().hasAlpha()
                ? BufferedImage.TYPE_INT_ARGB
                : BufferedImage.TYPE_INT_RGB;

        BufferedImage cleanImage = new BufferedImage(
                source.getWidth(),
                source.getHeight(),
                imageType
        );

        Graphics2D graphics = cleanImage.createGraphics();

        try {

            if (jpeg) {

                // JPEG does not support transparency.

                graphics.setColor(Color.WHITE);

                graphics.fillRect(
                        0,
                        0,
                        cleanImage.getWidth(),
                        cleanImage.getHeight()
                );
            }

            graphics.drawImage(
                    source,
                    0,
                    0,
                    null
            );

        } finally {

            graphics.dispose();
        }

        return cleanImage;
    }

    // ==========================================
    // SAFE STORAGE PATH RESOLUTION
    // ==========================================

    private Path resolveStoragePath(
            UUID storageKey,
            String contentType
    ) {

        if (storageKey == null) {

            throw new IllegalArgumentException(
                    "Storage key is required."
            );
        }

        String extension = switch (contentType == null
                ? ""
                : contentType.toLowerCase(Locale.ROOT)) {

            case "image/jpeg" -> ".jpg";

            case "image/png" -> ".png";

            default -> throw new IllegalArgumentException(
                    "Unsupported stored document type."
            );
        };

        Path resolved = storageRoot
                .resolve(storageKey + extension)
                .normalize();

        if (!resolved.startsWith(storageRoot)) {

            throw new IllegalStateException(
                    "Invalid private storage path."
            );
        }

        return resolved;
    }

    // ==========================================
    // POSIX FILE PERMISSIONS
    // ==========================================

    private void restrictPermissions(
            Path path,
            Set<PosixFilePermission> permissions
    ) throws IOException {

        try {

            Files.setPosixFilePermissions(
                    path,
                    permissions
            );

        } catch (UnsupportedOperationException ignored) {

            // Some operating systems do not support POSIX permissions.
            // The storage directory must still remain outside public web roots.
        }
    }

    // ==========================================
    // SHA-256 CHECKSUM
    // ==========================================

    private String calculateSha256(byte[] bytes) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(bytes)
            );

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 is not available.",
                    exception
            );
        }
    }

    // ==========================================
    // VALIDATION HELPERS
    // ==========================================

    private IllegalArgumentException invalidImage() {

        return new IllegalArgumentException(
                "Uploaded file is not a valid JPEG or PNG image."
        );
    }

    private void validateStorageInitialized() {

        if (storageRoot == null) {

            throw new IllegalStateException(
                    "Private document storage has not been initialized."
            );
        }
    }

    // ==========================================
    // STORAGE RESULT
    // ==========================================

    public record StoredDocument(
            UUID storageKey,
            String contentType,
            long fileSizeBytes,
            String sha256Hex
    ) {
    }

    private record NormalizedImage(
            String contentType,
            byte[] bytes
    ) {
    }
}
