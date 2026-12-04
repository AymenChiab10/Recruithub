package tn.iit.recruithub.recruitment.service;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import tn.iit.recruithub.matching.grpc.RankedApplication;
import tn.iit.recruithub.recruitment.dto.ApplicationRequest;
import tn.iit.recruithub.recruitment.dto.ApplicationResponse;
import tn.iit.recruithub.recruitment.dto.CandidateRequest;
import tn.iit.recruithub.recruitment.dto.CandidateResponse;
import tn.iit.recruithub.recruitment.dto.DecisionRequest;
import tn.iit.recruithub.recruitment.dto.OfferRequest;
import tn.iit.recruithub.recruitment.dto.OfferResponse;
import tn.iit.recruithub.recruitment.dto.RankedApplicationResponse;
import tn.iit.recruithub.recruitment.events.ApplicationOutboxWriter;
import tn.iit.recruithub.recruitment.events.DomainEvent;
import tn.iit.recruithub.recruitment.exception.DuplicateResourceException;
import tn.iit.recruithub.recruitment.exception.ConflictException;
import tn.iit.recruithub.recruitment.exception.ResourceNotFoundException;
import tn.iit.recruithub.recruitment.integration.ResilientRemoteClients;
import tn.iit.recruithub.recruitment.model.Candidate;
import tn.iit.recruithub.recruitment.model.JobApplication;
import tn.iit.recruithub.recruitment.model.Offer;
import tn.iit.recruithub.recruitment.metrics.RecruitmentMetrics;
import tn.iit.recruithub.recruitment.repository.ApplicationRepository;
import tn.iit.recruithub.recruitment.repository.CandidateRepository;
import tn.iit.recruithub.recruitment.repository.OfferRepository;

import java.util.ArrayList;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class RecruitmentService {
    private final CandidateRepository candidateRepository;
    private final OfferRepository offerRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationProcessingService processingService;
    private final ResilientRemoteClients remoteClients;
    private final ApplicationOutboxWriter outboxWriter;
    private RecruitmentMetrics metrics;

    public RecruitmentService(CandidateRepository candidateRepository,
                              OfferRepository offerRepository,
                              ApplicationRepository applicationRepository,
                              ApplicationProcessingService processingService,
                              ResilientRemoteClients remoteClients,
                              ApplicationOutboxWriter outboxWriter) {
        this.candidateRepository = candidateRepository;
        this.offerRepository = offerRepository;
        this.applicationRepository = applicationRepository;
        this.processingService = processingService;
        this.remoteClients = remoteClients;
        this.outboxWriter = outboxWriter;
    }

    @Autowired
    public void setMetrics(RecruitmentMetrics metrics) { this.metrics = metrics; }

    public CandidateResponse createCandidate(CandidateRequest request) {
        if (candidateRepository.findByEmail(request.email()).isPresent()) {
            throw new DuplicateResourceException("A candidate with this email already exists");
        }
        Candidate candidate = new Candidate();
        apply(candidate, request);
        return toCandidate(candidateRepository.save(candidate));
    }

    @Transactional(readOnly = true)
    public List<CandidateResponse> findCandidates() {
        return candidateRepository.findAll().stream().map(this::toCandidate).toList();
    }

    @Transactional(readOnly = true)
    public CandidateResponse findCandidate(Long id) {
        return toCandidate(getCandidate(id));
    }

    public CandidateResponse updateCandidate(Long id, CandidateRequest request) {
        Candidate candidate = getCandidate(id);
        candidateRepository.findByEmail(request.email())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("A candidate with this email already exists");
                });
        apply(candidate, request);
        return toCandidate(candidateRepository.save(candidate));
    }

    public void deleteCandidate(Long id) {
        candidateRepository.delete(getCandidate(id));
    }

    public OfferResponse createOffer(OfferRequest request) {
        Offer offer = new Offer();
        apply(offer, request);
        return toOffer(offerRepository.save(offer));
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> findOffers() {
        return offerRepository.findAll().stream().map(this::toOffer).toList();
    }

    @Transactional(readOnly = true)
    public OfferResponse findOffer(Long id) {
        return toOffer(getOffer(id));
    }

    public OfferResponse updateOffer(Long id, OfferRequest request) {
        Offer offer = getOffer(id);
        apply(offer, request);
        return toOffer(offerRepository.save(offer));
    }

    public void deleteOffer(Long id) {
        offerRepository.delete(getOffer(id));
    }

    public ApplicationResponse createApplication(ApplicationRequest request) {
        Candidate candidate = getCandidate(request.candidateId());
        Offer offer = getOffer(request.offerId());
        applicationRepository.findByCandidateIdAndOfferId(candidate.getId(), offer.getId())
                .ifPresent(application -> {
                    throw new DuplicateResourceException("This candidate has already applied to this offer");
                });

        JobApplication application = new JobApplication();
        application.setCandidate(candidate);
        application.setOffer(offer);
        application.setStatus(JobApplication.ApplicationStatus.RECEIVED);
        JobApplication saved = applicationRepository.save(application);
        if (metrics != null) metrics.applicationCreated();
        outboxWriter.enqueue(new DomainEvent(UUID.randomUUID().toString(), "application.created",
                Instant.now(), saved.getId(), null, candidate.getEmail(), "Candidature reçue",
                "Votre candidature pour l'offre « " + offer.getTitle() + " » a bien été reçue."),
                saved.getId().toString());
        return processingService.process(saved.getId());
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> findApplications() {
        return applicationRepository.findAll().stream().map(this::toApplication).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse findApplication(Long id) {
        JobApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
        return toApplication(application);
    }

    public ApplicationResponse decideApplication(Long id, DecisionRequest request, String decidedBy) {
        JobApplication application = applicationRepository.findByIdForDecision(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
        if (application.getStatus() == JobApplication.ApplicationStatus.ACCEPTED
                || application.getStatus() == JobApplication.ApplicationStatus.REJECTED) {
            throw new ConflictException("This application has already been decided");
        }
        if (!application.isScoringCompleted()
                || (application.getStatus() != JobApplication.ApplicationStatus.SCORED
                && application.getStatus() != JobApplication.ApplicationStatus.DIPLOMA_NOT_FOUND)) {
            throw new ConflictException("The application can be decided only after scoring is complete");
        }

        Instant decidedAt = Instant.now();
        String comment = request.comment() == null || request.comment().isBlank()
                ? null : request.comment().trim();
        JobApplication.ApplicationStatus decisionStatus =
                JobApplication.ApplicationStatus.valueOf(request.decision().name());
        application.setStatus(decisionStatus);
        application.setDecidedAt(decidedAt);
        application.setDecidedBy(decidedBy);
        application.setDecisionComment(comment);
        JobApplication saved = applicationRepository.save(application);

        String decision = request.decision().name();
        outboxWriter.enqueue(new DomainEvent(
                UUID.randomUUID().toString(),
                "ApplicationDecided",
                decidedAt,
                saved.getId(),
                null,
                saved.getCandidate().getEmail(),
                "Décision concernant votre candidature",
                "Votre candidature a été " + (decision.equals("ACCEPTED") ? "acceptée." : "refusée."),
                saved.getOffer().getId(),
                saved.getCandidate().getId(),
                decision,
                comment,
                decidedBy,
                decidedAt),
                saved.getId().toString());
        return toApplication(saved);
    }

    public void deleteApplication(Long id) {
        JobApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
        applicationRepository.delete(application);
    }

    @Transactional(readOnly = true)
    public List<RankedApplicationResponse> rankApplications(Long offerId) {
        getOffer(offerId);
        Set<Long> scoredApplicationIds = applicationRepository.findByOfferId(offerId).stream()
                .filter(JobApplication::isScoringCompleted)
                .map(JobApplication::getId)
                .collect(Collectors.toSet());
        List<RankedApplicationResponse> ranking = new ArrayList<>();
        for (RankedApplication application : remoteClients.rankApplications(offerId)) {
            if (scoredApplicationIds.contains(application.getApplicationId())) {
                ranking.add(new RankedApplicationResponse(
                        application.getApplicationId(), application.getScore(), ranking.size() + 1));
            }
        }
        return List.copyOf(ranking);
    }

    private Candidate getCandidate(Long id) {
        return candidateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found: " + id));
    }

    private Offer getOffer(Long id) {
        return offerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Offer not found: " + id));
    }

    private void apply(Candidate candidate, CandidateRequest request) {
        candidate.setFirstName(request.firstName().trim());
        candidate.setLastName(request.lastName().trim());
        candidate.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        candidate.setSkills(normalize(request.skills()));
        candidate.setExperienceYears(request.experienceYears());
        candidate.setDiplomaTitle(normalizeText(request.diplomaTitle()));
        candidate.setDiplomaInstitution(normalizeText(request.diplomaInstitution()));
        candidate.setDiplomaYear(request.diplomaYear());
    }

    private void apply(Offer offer, OfferRequest request) {
        offer.setTitle(request.title().trim());
        offer.setDescription(request.description());
        offer.setRequiredSkills(normalize(request.requiredSkills()));
        offer.setRequiredExperienceYears(request.requiredExperienceYears());
    }

    private List<String> normalize(List<String> values) {
        if (values == null) {
            return new ArrayList<>();
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim())
                .distinct()
                .toList();
    }

    private CandidateResponse toCandidate(Candidate candidate) {
        return new CandidateResponse(candidate.getId(), candidate.getFirstName(),
                candidate.getLastName(), candidate.getEmail(),
                List.copyOf(candidate.getSkills()), candidate.getExperienceYears(),
                candidate.getDiplomaTitle(), candidate.getDiplomaInstitution(), candidate.getDiplomaYear());
    }

    private OfferResponse toOffer(Offer offer) {
        return new OfferResponse(offer.getId(), offer.getTitle(), offer.getDescription(),
                List.copyOf(offer.getRequiredSkills()), offer.getRequiredExperienceYears());
    }

    private ApplicationResponse toApplication(JobApplication application) {
        return new ApplicationResponse(application.getId(),
                application.getCandidate().getId(), application.getOffer().getId(),
                application.getStatus().name(), application.getSubmittedAt(),
                application.getScore(), application.isDiplomaVerified(),
                application.isScoringCompleted(), application.getDecidedAt(),
                application.getDecidedBy(), application.getDecisionComment());
    }

    private String normalizeText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
