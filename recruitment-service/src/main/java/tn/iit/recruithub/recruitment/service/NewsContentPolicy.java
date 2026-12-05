package tn.iit.recruithub.recruitment.service;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tn.iit.recruithub.recruitment.dto.NewsUpsertRequest;
import tn.iit.recruithub.recruitment.exception.UnsafeNewsContentException;

@Component
public class NewsContentPolicy {
    private static final Pattern HTML_TAG = Pattern.compile("(?is)<\\s*/?\\s*[a-z][^>]*>");
    private static final Pattern JAVASCRIPT_URL = Pattern.compile("(?i)javascript\\s*:");

    public void validate(NewsUpsertRequest request) {
        List.of(
                new Field("titre", request.title()),
                new Field("résumé", request.summary()),
                new Field("contenu", request.content()))
                .forEach(field -> {
                    if (HTML_TAG.matcher(field.value()).find() || JAVASCRIPT_URL.matcher(field.value()).find()) {
                        throw new UnsafeNewsContentException(field.name());
                    }
                });
    }

    private record Field(String name, String value) { }
}
