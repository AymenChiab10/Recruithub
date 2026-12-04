package tn.iit.recruithub.document.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DocumentFileValidator {
    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;
    private static final String PDF_TYPE = "application/pdf";
    private static final String DOCX_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    public String validate(String fileName, String contentType, byte[] bytes) {
        if (fileName == null || fileName.isBlank() || bytes == null || bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An empty file is not allowed");
        }
        if (bytes.length > MAX_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File size must not exceed 10 MiB");
        }
        String normalizedName = fileName.replace('\\', '/');
        int separator = normalizedName.lastIndexOf('/');
        String extension = (separator >= 0 ? normalizedName.substring(separator + 1) : normalizedName)
                .toLowerCase(Locale.ROOT);
        String mime = contentType == null ? "" : contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);

        if (extension.endsWith(".pdf") && PDF_TYPE.equals(mime) && hasPdfSignature(bytes)) {
            return PDF_TYPE;
        }
        if (extension.endsWith(".docx") && DOCX_TYPE.equals(mime) && hasDocxPackage(bytes)) {
            return DOCX_TYPE;
        }
        throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Only valid PDF and DOCX files with matching MIME types are accepted");
    }

    private boolean hasPdfSignature(byte[] bytes) {
        return bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P'
                && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
    }

    private boolean hasDocxPackage(byte[] bytes) {
        if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
            return false;
        }
        boolean contentTypes = false;
        boolean document = false;
        long expandedBytes = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            java.util.zip.ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                contentTypes |= "[Content_Types].xml".equals(name);
                document |= "word/document.xml".equals(name);
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    expandedBytes += read;
                    if (expandedBytes > 30L * 1024 * 1024) {
                        return false;
                    }
                }
                zip.closeEntry();
            }
        } catch (IOException exception) {
            return false;
        }
        return contentTypes && document;
    }
}
