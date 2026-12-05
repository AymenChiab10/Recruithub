package tn.iit.recruithub.recruitment.service;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.iit.recruithub.recruitment.dto.NewsManagementResponse;
import tn.iit.recruithub.recruitment.dto.NewsUpsertRequest;
import tn.iit.recruithub.recruitment.dto.PublicNewsPageResponse;
import tn.iit.recruithub.recruitment.dto.PublicNewsPostResponse;
import tn.iit.recruithub.recruitment.exception.ConflictException;
import tn.iit.recruithub.recruitment.exception.ResourceNotFoundException;
import tn.iit.recruithub.recruitment.model.NewsPost;
import tn.iit.recruithub.recruitment.model.NewsPost.Category;
import tn.iit.recruithub.recruitment.model.NewsPost.Status;
import tn.iit.recruithub.recruitment.repository.NewsPostRepository;

@Service
@Transactional
public class NewsService {
    private final NewsPostRepository repository;
    private final NewsContentPolicy contentPolicy;

    public NewsService(NewsPostRepository repository, NewsContentPolicy contentPolicy) {
        this.repository = repository;
        this.contentPolicy = contentPolicy;
    }

    @Transactional(readOnly = true)
    public PublicNewsPageResponse findPublished(int page, int size, Category category, String query) {
        if (page < 0) throw badRequest("page doit être supérieur ou égal à 0");
        if (size < 1 || size > 20) throw badRequest("size doit être compris entre 1 et 20");
        if (query != null && query.length() > 200) throw badRequest("q ne peut pas dépasser 200 caractères");
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        Sort sort = Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
        Page<NewsPost> result = repository.findPublished(Status.PUBLISHED, category, normalizedQuery,
                PageRequest.of(page, size, sort));
        List<PublicNewsPostResponse> content = result.getContent().stream().map(this::toPublic).toList();
        return new PublicNewsPageResponse(content, page, size, result.getTotalElements(),
                result.getTotalPages(), result.hasNext());
    }

    @Transactional(readOnly = true)
    public PublicNewsPostResponse findPublished(Long id) {
        return repository.findByIdAndStatus(id, Status.PUBLISHED).map(this::toPublic)
                .orElseThrow(() -> new ResourceNotFoundException("Actualité introuvable"));
    }

    @Transactional(readOnly = true)
    public List<NewsManagementResponse> findForManagement(Status status, Category category,
                                                           String authorId, boolean admin) {
        return repository.findForManagement(status, category, admin, authorId).stream()
                .map(this::toManagement).toList();
    }

    @Transactional(readOnly = true)
    public NewsManagementResponse findForManagement(Long id, String authorId, boolean admin) {
        return toManagement(manageablePost(id, authorId, admin));
    }

    public NewsManagementResponse create(NewsUpsertRequest request, String authorId, String authorName) {
        contentPolicy.validate(request);
        NewsPost post = new NewsPost();
        post.setAuthorId(authorId);
        post.setAuthorName(authorName);
        apply(post, request);
        post.setStatus(Status.DRAFT);
        return toManagement(repository.save(post));
    }

    public NewsManagementResponse update(Long id, NewsUpsertRequest request, String authorId, boolean admin) {
        NewsPost post = manageablePost(id, authorId, admin);
        contentPolicy.validate(request);
        apply(post, request);
        return toManagement(repository.save(post));
    }

    public NewsManagementResponse publish(Long id, String authorId, boolean admin) {
        NewsPost post = manageablePost(id, authorId, admin);
        if (post.getStatus() != Status.DRAFT) throw new ConflictException("Cette actualité est déjà publiée");
        post.setStatus(Status.PUBLISHED);
        if (post.getPublishedAt() == null) post.setPublishedAt(Instant.now());
        return toManagement(repository.save(post));
    }

    public NewsManagementResponse unpublish(Long id, String authorId, boolean admin) {
        NewsPost post = manageablePost(id, authorId, admin);
        if (post.getStatus() != Status.PUBLISHED) throw new ConflictException("Cette actualité est déjà en brouillon");
        post.setStatus(Status.DRAFT);
        return toManagement(repository.save(post));
    }

    public void delete(Long id, String authorId, boolean admin) {
        repository.delete(manageablePost(id, authorId, admin));
    }

    private NewsPost manageablePost(Long id, String authorId, boolean admin) {
        NewsPost post = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Actualité introuvable"));
        if (!admin && !post.getAuthorId().equals(authorId)) {
            throw new AccessDeniedException("Un recruteur ne peut gérer que ses propres actualités");
        }
        return post;
    }

    private void apply(NewsPost post, NewsUpsertRequest request) {
        post.setTitle(request.title().trim());
        post.setSummary(request.summary().trim());
        post.setContent(request.content());
        post.setCategory(request.category());
        post.setPinned(request.pinned());
    }

    private PublicNewsPostResponse toPublic(NewsPost post) {
        return new PublicNewsPostResponse(post.getId(), post.getTitle(), post.getSummary(), post.getContent(),
                post.getCategory(), post.isPinned(), post.getPublishedAt(), post.getAuthorName());
    }

    private NewsManagementResponse toManagement(NewsPost post) {
        return new NewsManagementResponse(post.getId(), post.getTitle(), post.getSummary(), post.getContent(),
                post.getCategory(), post.getStatus(), post.isPinned(), post.getPublishedAt(), post.getCreatedAt(),
                post.getUpdatedAt(), post.getAuthorId(), post.getAuthorName());
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
