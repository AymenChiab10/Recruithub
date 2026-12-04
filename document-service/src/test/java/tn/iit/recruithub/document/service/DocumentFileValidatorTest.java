package tn.iit.recruithub.document.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DocumentFileValidatorTest {
    private final DocumentFileValidator validator = new DocumentFileValidator();

    @Test
    void acceptsPdfOnlyWhenExtensionMimeAndMagicBytesAgree() {
        assertEquals("application/pdf", validator.validate("cv.pdf", "application/pdf",
                "%PDF-1.7\ncontent".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                "cv.pdf", "text/plain", "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                "cv.pdf", "application/pdf", "not a pdf".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void acceptsDocxPackagesAndRejectsOtherZipFiles() throws Exception {
        String docxMime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        assertEquals(docxMime, validator.validate("cv.docx", docxMime, zipPackage(true)));
        assertThrows(ResponseStatusException.class,
                () -> validator.validate("archive.docx", docxMime, zipPackage(false)));
    }

    @Test
    void enforcesTenMebibyteLimit() {
        assertThrows(ResponseStatusException.class, () -> validator.validate(
                "large.pdf", "application/pdf", new byte[(int) DocumentFileValidator.MAX_SIZE_BYTES + 1]));
    }

    private byte[] zipPackage(boolean includeWordDocument) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zip.closeEntry();
            if (includeWordDocument) {
                zip.putNextEntry(new ZipEntry("word/document.xml"));
                zip.write("<document/>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
