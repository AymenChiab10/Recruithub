package tn.iit.recruithub.recruitment.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tn.iit.recruithub.recruitment.dto.NewsUpsertRequest;
import tn.iit.recruithub.recruitment.exception.UnsafeNewsContentException;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;

class NewsContentPolicyTest {
    private final NewsContentPolicy policy = new NewsContentPolicy();

    @org.junit.jupiter.api.Test
    void allowsMarkdownWithoutHtmlTagsOrScriptUrls() {
        assertDoesNotThrow(() -> policy.validate(new NewsUpsertRequest("Titre valide",
                "Résumé suffisamment long.", "## Titre\n\nUn **texte Markdown**.", Category.PLATEFORME, false)));
    }

    @ParameterizedTest
    @MethodSource("unsafeValues")
    void rejectsHtmlAndJavascriptUrlsInEveryTextField(String value, int field) {
        String title = field == 0 ? value : "Bienvenue sur RecruitHub";
        String summary = field == 1 ? value : "Une présentation utile de la plateforme.";
        String content = field == 2 ? value : "Contenu sans balise ni URL active.";
        assertThrows(UnsafeNewsContentException.class, () -> policy.validate(
                new NewsUpsertRequest(title, summary, content, Category.PLATEFORME, false)));
    }

    private static Stream<Object[]> unsafeValues() {
        return Stream.of(
                new Object[]{"<script>alert(1)</script>", 0},
                new Object[]{"[lien](javascript:alert(1))", 0},
                new Object[]{"<script>alert(1)</script>", 1},
                new Object[]{"[lien](javascript:alert(1))", 1},
                new Object[]{"<script>alert(1)</script>", 2},
                new Object[]{"[lien](javascript:alert(1))", 2});
    }
}
