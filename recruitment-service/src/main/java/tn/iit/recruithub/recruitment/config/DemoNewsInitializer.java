package tn.iit.recruithub.recruitment.config;

import java.time.Instant;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.iit.recruithub.recruitment.model.NewsPost;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;
import tn.iit.recruithub.recruitment.model.NewsPost.Status;
import tn.iit.recruithub.recruitment.repository.NewsPostRepository;

@Component
@Profile({"dev", "demo"})
public class DemoNewsInitializer implements CommandLineRunner {
    private static final String DEMO_AUTHOR = "Contenu de démonstration RecruitHub";
    private final NewsPostRepository repository;

    public DemoNewsInitializer(NewsPostRepository repository) { this.repository = repository; }

    @Override
    @Transactional
    public void run(String... args) {
        Instant now = Instant.now();
        List<Seed> seeds = List.of(
                new Seed("Bienvenue sur RecruitHub", "Une présentation du parcours de recrutement RecruitHub.",
                        "RecruitHub réunit la publication des offres, le suivi des candidatures et les échanges entre candidats et recruteurs. Les étapes du dossier restent consultables dans l’espace personnel.",
                        Category.PLATEFORME, true),
                new Seed("Comment fonctionne le classement des candidatures",
                        "Le classement s’appuie sur les compétences et l’expérience, avec une vérification distincte du diplôme.",
                        "Le service Matching calcule un score sur 100 à partir des compétences et de l’expérience renseignées. La vérification du diplôme est réalisée séparément par le registre. Le classement affiche les scores confirmés par le service de recrutement.",
                        Category.CONSEIL, false),
                new Seed("Suivi en temps réel et notifications par e-mail",
                        "Les changements importants du parcours sont visibles dans l’espace de candidature.",
                        "RecruitHub actualise les candidatures en attente et envoie des notifications par e-mail lors des principales étapes du parcours, notamment à la réception de la candidature, après le traitement et lors d’une décision.",
                        Category.ANNONCE, false));

        for (Seed seed : seeds) {
            if (repository.existsByTitle(seed.title())) continue;
            NewsPost post = new NewsPost();
            post.setTitle(seed.title());
            post.setSummary(seed.summary());
            post.setContent(seed.content());
            post.setCategory(seed.category());
            post.setPinned(seed.pinned());
            post.setStatus(Status.PUBLISHED);
            post.setPublishedAt(now);
            post.setAuthorId("recruithub-demo");
            post.setAuthorName(DEMO_AUTHOR);
            repository.save(post);
        }
    }

    private record Seed(String title, String summary, String content, Category category, boolean pinned) { }
}
