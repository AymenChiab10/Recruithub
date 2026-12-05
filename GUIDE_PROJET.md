# Guide complet de RecruitHub

## 1. Présentation

RecruitHub est une application de recrutement construite comme un ensemble de
microservices Java. Elle permet de gérer les candidats, les offres d'emploi et
les candidatures. Lorsqu'une candidature est envoyée, le service de recrutement
orchestre deux vérifications distantes :

1. le registre vérifie le diplôme par SOAP;
2. le service Matching calcule un score et classe les candidatures par gRPC.

L'authentification est assurée par Keycloak (OIDC, Authorization Code + PKCE
dans la SPA, JWT RS256/JWKS entre client, Gateway et services). Les entretiens
sont gérés par Interview Service; les CV et autres documents sont stockés dans
un bucket RustFS privé compatible S3. RabbitMQ transporte les événements de candidature et
d'entretien vers Notification Service, qui les envoie au SMTP local Mailpit.
Le client, par exemple le frontend ou Postman, communique avec la passerelle en
HTTP/JSON.

## 2. Technologies et structure du dépôt

## Actualités publiques

La page d'accueil affiche les articles publiés depuis `GET /api/v1/public/news`; leur détail est disponible sur `/actualites/:id`. L'API renvoie uniquement les articles `PUBLISHED`, triés avec les articles épinglés en premier puis par date décroissante. La pagination limite une page à 20 éléments et la réponse est mise en cache 60 secondes. Le DTO public ne contient ni identifiant ni e-mail de l'auteur.

Les recruteurs et administrateurs gèrent les articles sur `/news`, via `GET/POST /api/v1/news`, `PUT/DELETE /api/v1/news/{id}` et les routes `/publish` et `/unpublish`. Un recruteur ne voit et ne modifie que ses propres articles; un administrateur peut gérer tous les articles. La gestion d'articles adopte cette même règle de propriété, fondée sur le sujet JWT.

Le contenu est conservé en Markdown brut. Le serveur rejette les balises HTML et les URI `javascript:`; ReactMarkdown ignore les balises HTML, les liens sont filtrés et les images ne sont jamais chargées. `NewsPost` est créé par la stratégie de schéma JPA `ddl-auto: update` déjà utilisée par le service; aucune migration SQL dédiée n'est nécessaire. Trois articles de démonstration sont ajoutés de façon idempotente uniquement avec les profils `dev` ou `demo` (Compose active `demo`).

Les articles sont éditoriaux et les exemples de démonstration sont présentés comme tels; ils ne constituent pas des actualités externes vérifiées. Aucun événement `NewsPublished` n'est émis dans cette version.

## Espace emploi public

La route publique `/emploi` rassemble la liste filtrable des offres et l'onglet actualités. La landing `/` conserve un aperçu de six offres et trois actualités et renvoie vers l'espace complet. Les chemins mobiles de détail d'offre sont `/emploi/offres/{id}`; les actualités gardent `/actualites/{id}`.

`GET /api/v1/public/offers` accepte `q` (titre, description et compétences), une ou plusieurs valeurs `skills` (toutes doivent correspondre, sans tenir compte de la casse), `minExperience`, `maxExperience`, `sort` (`recent`, `relevance` avec `q`, `title`), `page` et `size` (1 à 50). La réponse est paginée côté serveur et mise en cache 60 secondes. `GET /api/v1/public/offers/facets` calcule en base les 30 compétences les plus fréquentes et les tranches d'expérience. `GET /api/v1/public/offers/{id}/similar` retourne jusqu'à quatre offres qui partagent des compétences, en excluant l'offre demandée. Les écritures sous `/api/v1/public/**` restent interdites. Les DTO publics ne divulguent pas l'identifiant ni l'adresse e-mail du recruteur.

Le modèle `Offer` lu dans ce dépôt ne contient que `id`, `title`, `description`, `requiredSkills` et `requiredExperienceYears`. Il n'existe pas de date de publication pour une offre : le tri `recent` utilise l'identifiant décroissant comme approximation déterministe, sans afficher de date inventée. Les actualités conservent leurs filtres `category`, `q`, leur pagination plafonnée à 20 et leurs dates éditoriales existantes.

Sur la page emploi, les favoris et les cinq recherches récentes sont stockés dans le `localStorage` de l'appareil. Les filtres et l'offre sélectionnée sont dans l'URL pour permettre le partage et l'historique navigateur. Le détail mobile s'ouvre sur une route dédiée. Les champs lieu, entreprise, salaire, type de contrat et date de publication d'une offre sont des propositions d'évolution du modèle; ils ne sont pas ajoutés par cette fonctionnalité.

## 3. Technologies et structure du dépôt

- Java 21
- Maven multi-module
- Spring Boot 3.5.6 et Spring Cloud 2025
- Spring Data JPA pour la persistance
- PostgreSQL 17 sous Docker Compose
- H2 comme base de données par défaut pour le développement local
- Spring Cloud Gateway pour le routage
- SOAP/WSDL/XSD pour la vérification des diplômes
- gRPC/Protocol Buffers pour le calcul et le classement

Le POM racine déclare les services suivants :

| Dossier | Responsabilité principale |
|---|---|
| `api-gateway/` | Point d'entrée HTTP et routage vers Recrutement |
| `recruitment-service/` | API REST, données de recrutement et orchestration |
| `matching-service/` | Serveur gRPC, calcul et stockage des scores |
| `diploma-registry-service/` | Endpoint SOAP et registre des diplômes |
| `interview-service/` | Workflow d'entretiens et événements de cycle de vie |
| `document-service/` | Métadonnées autorisées et objets privés stockés dans RustFS |
| `notification-service/` | Consommation RabbitMQ, idempotence et envoi SMTP |
| `frontend/` | SPA React/TypeScript, PKCE et pages métier |
| `contracts/` | Contrats OpenAPI et gRPC partagés |

Les principales ressources de contrats sont `contracts/openapi.yaml`,
`contracts/matching.proto`, ainsi que le WSDL et le XSD SOAP dans
`diploma-registry-service/src/main/resources/`.

## 3. Services, ports et bases de données

| Service | Fonction | Port hôte | Port interne Docker |
|---|---|---:|---:|
| API Gateway | HTTP, route `/api/v1/**` | 8085 | 8080 |
| Recruitment Service | API REST et orchestration | 8084 | 8081 |
| Matching Service | gRPC interne; Actuator sur le management privé | aucun par défaut; debug : 8082 et 9090 | 8082, 9090 et management 9080 |
| Diploma Registry | SOAP; Actuator sur le management privé | aucun par défaut; debug : 8083 | 8083 et management 9080 |
| Interview Service | API REST | 8086 | 8086 |
| Document Service | API REST | 8087 | 8087 |
| Notification Service | SMTP/RabbitMQ consumer | 8088 | 8088 |
| Frontend | SPA React | 3000 | 80 |
| Keycloak | OIDC/JWKS | 8090 | 8080 |
| RabbitMQ | AMQP et Management UI | 5672 et 15672 | identiques |
| Mailpit | SMTP et UI | 1025 et 8025 | identiques |
| RustFS | API S3 compatible et console | 9000 et 9001 | identiques |

Les ports hôte 8085 et 8084 sont utilisés parce que les ports 8080 et 8081
étaient déjà occupés sur la machine. Les services continuent d'écouter sur leurs
ports internes habituels.

Chaque service possède sa propre base PostgreSQL :

- `recruitment-db` stocke les candidats, les offres et les candidatures;
- `matching-db` stocke les scores;
- `diploma-db` stocke les diplômes enregistrés.
- `interview-db` stocke les entretiens.
- `document-db` stocke les métadonnées; les octets sont dans RustFS.
- `notification-db` stocke les identifiants des événements déjà traités par
  Notification Service.

Les bases ne sont pas partagées entre les services. Un service obtient les
informations d'un autre par son API, jamais en lisant directement sa base.
Dans Compose, les conteneurs se trouvent sur le même réseau et se joignent par
leur nom de service, par exemple `matching-service:9090`.

## 4. Communication entre les services

```text
Client/Postman
    | HTTP + JSON
    v
API Gateway (:8085 sur l'hôte, :8080 dans Docker)
    | JWT validé par JWKS
    +-- Recruitment Service (:8081) -- SOAP + JWT --> Diploma Registry (:8083)
    |                              +-- gRPC + JWT --> Matching Service (:9090)
    +-- Interview Service (:8086) -- RabbitMQ --> Notification Service -- SMTP --> Mailpit
    +-- Document Service (:8087) -- vérifie l'accès Recruitment --> RustFS privé (S3)
```

### 4.1 Entrée REST, identité et autorisations

La passerelle route `/api/v1/**` vers Recruitment Service; les routes
`/api/v1/interviews/**` et `/api/v1/documents/**` vont respectivement vers
Interview Service et Document Service. Dans Docker, les destinations sont
`http://recruitment-service:8081`, `http://interview-service:8086` et
`http://document-service:8087`. La
configuration CORS permet par défaut l'origine de développement
`http://localhost:3000`.

Keycloak importe un realm de développement. `recruithub-spa` est un client
public OIDC qui exige PKCE S256; aucun secret client ni jeton durable n'est
stocké dans la SPA. La Gateway valide la signature RS256 via JWKS et l'issuer;
chaque service HTTP métier refait cette validation. Les contrôles de rôle
utilisent les rôles `candidate`, `recruiter` et `admin` provenant du token
signé; les clients ne peuvent pas les définir avec des headers. Recruitment
associe un candidat au compte à partir de `email` seulement lorsque le claim
`email_verified` vaut vrai. Un candidat ne voit que son profil et ses
candidatures; un recruteur gère les offres et toutes les candidatures; l'admin
gère les accès dans la console Keycloak. Matching gRPC et SOAP acceptent
uniquement un jeton client-credentials de l'identité interne de service.

L'interface adapte son tableau de bord et sa navigation au rôle du token :
le candidat suit son profil et ses candidatures, tandis que recruteur et admin
disposent des vues de gestion et des statistiques globales. Les liens masqués
dans la SPA ne remplacent pas les contrôles d'accès effectués par les services.

La passerelle n'implémente pas les règles métier. Son filtre d'observabilité
journalise la méthode, le chemin, le statut et la durée. Si le service amont
n'est pas joignable, il peut renvoyer `502 Bad Gateway`.

### 4.2 Parcours d'une candidature

Pour `POST /api/v1/candidatures` :

1. `RecruitmentController` reçoit les identifiants du candidat et de l'offre.
2. `RecruitmentService` vérifie que les deux existent et que le candidat n'a
   pas déjà postulé à cette offre.
3. La candidature est enregistrée dans `recruitment-db`.
4. `ApplicationProcessingService` demande la vérification du diplôme au registre
   SOAP, si le candidat possède les renseignements du diplôme.
5. Il demande ensuite un score à Matching par gRPC.
6. La candidature est mise à jour et une réponse JSON est retournée au client.

Le parcours correspondant dans le code commence dans
`RecruitmentController.createApplication`, continue dans
`RecruitmentService.createApplication`, puis dans
`ApplicationProcessingService.process`.

Les événements de candidature sont insérés dans `outbox_event` dans la même
transaction que le changement métier. Interview applique la même règle à ses
événements d'entretien. Les publishers lisent les événements par ordre de
création, attendent une confirmation RabbitMQ, puis renseignent `publishedAt`;
la livraison est au moins une fois et `eventId` sert d'identifiant UUID.
Les événements publiés de plus de 30 jours sont nettoyés. Le projet n'utilise
pas Flyway/Liquibase : Hibernate crée/actualise ces tables via `ddl-auto: update`.

#### Décision définitive

Un recruteur ou un administrateur peut appeler
`PUT /api/v1/candidatures/{id}/decision` avec `decision: ACCEPTED` ou
`REJECTED` et un commentaire facultatif de 500 caractères maximum. La décision
n'est permise que depuis `SCORED` ou `DIPLOMA_NOT_FOUND` lorsque
`scoringCompleted=true`; les autres statuts et toute seconde décision renvoient
`409 Conflict`. La décision, son horodatage, le sujet JWT du décideur et le
commentaire sont persistés avec l'événement `ApplicationDecided` dans la même
transaction que le changement de candidature. Le verrou pessimiste de la
candidature sérialise les décisions concurrentes.

Le candidat ne peut pas décider et ne voit que ses candidatures; il voit aussi
les métadonnées et le commentaire de sa décision. `Offer` ne comporte pas de
propriétaire `recruiterId` : tout compte recruteur peut décider sur toute offre.
Cette limite est intentionnelle tant qu'un modèle de propriété des offres
n'existe pas.

### 4.3 Vérification de diplôme par SOAP

Recruitment construit une demande contenant le nom complet du candidat, le
titre du diplôme, l'établissement et l'année. `SoapDiplomaClient` utilise
`WebServiceTemplate` pour sérialiser la demande en SOAP/XML et l'envoyer à
`http://diploma-registry-service:8083/ws`. Le port 8083 n’est pas publié sur
l’hôte par défaut; les healthchecks Compose utilisent l’adresse interne du
conteneur. Le WSDL/XSD et le endpoint `/ws` exigent tous un JWT de service.

Le registre reçoit `VerifyDiplomaRequest` sur son endpoint SOAP. Il cherche une
correspondance dans `diploma-db` et renvoie `valid=true` avec le statut
`VERIFIED`, ou une faute SOAP si le diplôme n'existe pas. Le WSDL est disponible à l’intérieur du réseau Compose sur
`http://diploma-registry-service:8083/ws/diploma.wsdl` et référence le schéma
`/ws/diplomaXsd.xsd`. Pour SoapUI, activer la surcharge
`docker-compose.debug.yml` (section 9) et fournir un jeton de service valide;
les liens hôte `localhost:8083` ne fonctionnent pas avec Compose par défaut.

Lorsque la base du registre est vide, une donnée de démonstration est ajoutée :

| Nom complet | Diplôme | Établissement | Année |
|---|---|---|---:|
| Demo Candidate | Computer Science | IIT | 2024 |

Le nom complet doit correspondre au prénom et au nom réunis. Par exemple,
`firstName: "Demo"` et `lastName: "Candidate"` correspondent à cette donnée.

### 4.4 Calcul et classement par gRPC

`MatchingGrpcClient` construit un `ScoreRequest` contenant les identifiants de
candidature, candidat et offre, les compétences et l'expérience. Il utilise un
stub gRPC généré à partir de `contracts/matching.proto`.

Le serveur gRPC est démarré par `GrpcServerRunner` sur le port 9090. Il délègue
`CalculateScore` à `MatchingGrpcService`, qui appelle `ScoreCalculator` et
enregistre le résultat dans `matching-db`. Le score est renvoyé à Recruitment,
qui le conserve dans sa propre candidature.

Le calcul donne :

- jusqu'à 70 points pour la proportion de compétences requises qui correspondent;
- jusqu'à 30 points pour l'expérience, plafonnée à l'expérience requise;
- les comparaisons de compétences ignorent la casse et les espaces autour des
  mots;
- le résultat est arrondi à deux décimales.

L'endpoint de classement de Recruitment appelle `RankApplications` par gRPC.
Matching envoie les scores persistés par ordre décroissant. Recruitment ne
retourne que ceux dont la candidature locale a `scoringCompleted=true`, puis
renumérote les rangs à partir de 1. Ainsi, une candidature `SCORING_PENDING`
n'apparaît pas dans le classement, même si Matching a persisté un score avant
qu'une réponse gRPC ne soit perdue ou expirée. Une candidature
`DIPLOMA_PENDING_VERIFICATION` peut apparaître si son score est déjà confirmé.

Les fichiers `*Grpc.java` sous `target/generated-sources/` sont produits par le
compilateur Protocol Buffers. Il ne faut pas les modifier directement : le
contrat à modifier est le fichier `.proto`.

### 4.5 Reprises et pannes de services

`ResilientRemoteClients` utilise Resilience4j pour les appels SOAP et gRPC. Les
paramètres par défaut lus dans le code et `application.yml` sont :

| Paramètre | Valeur par défaut | Portée |
|---|---:|---|
| `REMOTE_RETRY_ATTEMPTS` | 3 appels au total | Jusqu'à 2 nouvelles tentatives après l'appel initial |
| `REMOTE_RETRY_DELAY_MS` | 200 ms | Attente entre les tentatives |
| Fenêtre du circuit breaker | 10 appels | `ResilientRemoteClients` |
| Minimum avant calcul du taux d'échec | 5 appels | `ResilientRemoteClients` |
| Seuil d'ouverture | 50 % d'échecs | `ResilientRemoteClients` |
| Durée en état ouvert | 10 secondes | `ResilientRemoteClients` |
| Timeout SOAP | 3 s connexion et 3 s lecture | `SoapClientConfig` |
| Deadline gRPC | 3 s par appel | `MatchingGrpcClient`, configurable par `REMOTE_TIMEOUT_SECONDS` |
| Délai du scheduler | 30 s après chaque exécution | `ApplicationRetryScheduler`, configurable par `RETRY_DELAY_MS` |

`REMOTE_RETRY_ATTEMPTS` et `REMOTE_RETRY_DELAY_MS` sont configurables dans
`recruitment-service/src/main/resources/application.yml`. Les fautes SOAP
`SoapFaultClientException` (diplôme absent) sont ignorées par la politique de
retry et par le circuit breaker : elles ne sont pas traitées comme une panne du
registre.

Interview et Document utilisent également un client Resilience4j pour Recruitment :
timeout connexion 300 ms, lecture 800 ms, au plus deux tentatives et circuit
breaker (fenêtre 10, minimum 5, seuil 50 %, ouvert 10 s). Les erreurs 4xx
(notamment 404) ne sont ni réessayées ni comptées comme panne; timeout, erreur
réseau et 5xx donnent un 503 explicite. Leurs requêtes MVC s'exécutent sur des
threads virtuels Java 21 pour éviter d'immobiliser des threads de plateforme
pendant ces appels synchrones bornés.

Si les renseignements du diplôme sont incomplets, `ApplicationProcessingService`
ne fait pas l'appel SOAP : il marque la vérification terminée et
`diplomaVerified=false`, puis tente quand même le score Matching. Si le score
réussit, le statut final est `DIPLOMA_NOT_FOUND`; si Matching est indisponible,
il est `SCORING_PENDING`.

Si le registre répond par une faute SOAP « diplôme introuvable », le traitement
marque aussi `diplomaVerified=false`, mais poursuit l'appel Matching. Le statut
est `DIPLOMA_NOT_FOUND` si le score réussit, sinon `SCORING_PENDING`.

Si le registre est indisponible ou dépasse son timeout, la vérification reste
incomplète. Le score Matching est tout de même tenté. Le statut reste
`DIPLOMA_PENDING_VERIFICATION` jusqu'à une reprise du registre, même si le score
a déjà réussi. Si Matching est indisponible après une vérification de diplôme
terminée, le statut est `SCORING_PENDING`.

`ApplicationRetryScheduler` s'exécute toutes les 30 secondes et reprend
`DIPLOMA_PENDING_VERIFICATION`, `SCORING_PENDING`, ainsi que les candidatures
`RECEIVED` plus anciennes que `RETRY_RECEIVED_AFTER_SECONDS` (300 secondes par
défaut). Une candidature `RECEIVED` récente n'est pas reprise; un verrou
pessimiste empêche deux traitements concurrents de refaire les appels distants.
Un diplôme en attente est revérifié; un score déjà confirmé n'est pas recalculé.
Une candidature `SCORED` n'est pas retraitée.

## 5. Données métier

### Statuts de `JobApplication`

Le tableau reprend les valeurs de l'enum réelle et les transitions effectuées
par `ApplicationProcessingService.resolveStatus`. `ACCEPTED` et `REJECTED` sont
conservés comme statuts réservés au futur workflow de décision.

| Valeur | Signification et étape qui la produit | Transitions possibles dans le code actuel |
|---|---|---|
| `RECEIVED` | État initial attribué lors de la création dans `RecruitmentService`. | Traitement immédiat vers `DIPLOMA_PENDING_VERIFICATION`, `SCORING_PENDING`, `DIPLOMA_NOT_FOUND` ou `SCORED`. |
| `DIPLOMA_NOT_FOUND` | Vérification terminée mais diplôme absent, non renseigné ou rejeté par une faute SOAP; le score est terminé. | Aucune reprise automatique; peut devenir `ACCEPTED` ou `REJECTED` par décision. |
| `DIPLOMA_PENDING_VERIFICATION` | Le registre n'a pas répondu correctement; la vérification n'est pas terminée. | Peut rester ainsi; après reprise, devient `SCORING_PENDING`, `DIPLOMA_NOT_FOUND` ou `SCORED`. |
| `SCORING_PENDING` | La vérification du diplôme est terminée mais Matching n'a pas confirmé le score. | Peut rester ainsi; après reprise, devient `SCORED` ou `DIPLOMA_NOT_FOUND`. |
| `SCORED` | Diplôme vérifié et score confirmé. | Pas de reprise automatique; peut devenir `ACCEPTED` ou `REJECTED` par décision. |
| `ACCEPTED` | Décision définitive d'acceptation prise par un recruteur/admin. | Aucune transition; jamais repris par le scheduler. |
| `REJECTED` | Décision définitive de refus prise par un recruteur/admin. | Aucune transition; jamais repris par le scheduler. |

`DIPLOMA_VERIFIED` et `PENDING` n'ont aucun producteur ni consommateur et ont
été retirés de l'enum et du contrat. `JobApplication.status` est stocké comme
texte via `EnumType.STRING`; le projet n'utilise ni Flyway ni Liquibase et
Hibernate applique `ddl-auto: update`. Avant une mise à jour contenant des
données historiques avec ces deux valeurs, normaliser les lignes avec une
migration SQL adaptée à leurs indicateurs `diplomaVerificationCompleted`,
`diplomaVerified` et `scoringCompleted`; ne pas remplacer aveuglément `PENDING`
par un statut final.

### Recruitment Service

- **Candidate** : prénom, nom, adresse e-mail unique, compétences, années
  d'expérience et renseignements de diplôme.
- **Offer** : titre, description, compétences requises et expérience requise.
- **JobApplication** : candidat, offre, date de soumission, statut, score et
  résultats des étapes de vérification.
- Une candidature ne peut exister qu'une fois pour la même paire candidat/offre.

Les endpoints REST utilisent des DTO distincts pour les requêtes et les
réponses; les entités JPA ne sont pas directement utilisées comme contrat HTTP.

### Matching Service

`MatchingScore` conserve l'identifiant de candidature, l'identifiant du
candidat, l'identifiant de l'offre et le score. Il a sa propre table et une
contrainte d'unicité sur l'identifiant de candidature.

### Diploma Registry

`RegisteredDiploma` conserve le nom du titulaire, le titre, l'établissement et
l'année. Une vérification recherche ces quatre valeurs sans tenir compte de la
casse pour les champs texte.

## 6. API REST

Les routes publiques sont accessibles par la passerelle à l'adresse
`http://localhost:8085`.

| Méthode | Route | Fonction |
|---|---|---|
| `POST` | `/api/v1/candidates` | Créer un candidat |
| `GET` | `/api/v1/candidates` | Lister les candidats |
| `GET` | `/api/v1/candidates/{id}` | Lire un candidat |
| `PUT` | `/api/v1/candidates/{id}` | Modifier un candidat |
| `DELETE` | `/api/v1/candidates/{id}` | Supprimer un candidat |
| `POST` | `/api/v1/offers` | Créer une offre |
| `GET` | `/api/v1/offers` | Lister les offres |
| `GET` | `/api/v1/offers/{id}` | Lire une offre |
| `PUT` | `/api/v1/offers/{id}` | Modifier une offre |
| `DELETE` | `/api/v1/offers/{id}` | Supprimer une offre |
| `POST` | `/api/v1/candidatures` | Soumettre une candidature |
| `GET` | `/api/v1/candidatures` | Lister les candidatures |
| `GET` | `/api/v1/candidatures/{id}` | Lire une candidature |
| `DELETE` | `/api/v1/candidatures/{id}` | Supprimer une candidature |
| `PUT` | `/api/v1/candidatures/{id}/decision` | Accepter ou refuser une candidature prête |
| `GET` | `/api/v1/offers/{offerId}/ranking` | Obtenir le classement d'une offre |

Le corps de décision est `{"decision":"ACCEPTED","comment":"Commentaire facultatif"}`;
`decision` accepte uniquement `ACCEPTED` ou `REJECTED`, et `comment` est limité à
500 caractères. Réponses : `200` décision enregistrée, `400` requête invalide,
`401` jeton absent/invalide, `403` rôle interdit (notamment candidat), `404`
candidature absente et `409` candidature non prête ou déjà décidée.

`contracts/openapi.yaml` décrit l'API REST. Le Swagger UI de Recruitment est
accessible directement sur `http://localhost:8084/swagger-ui/index.html` et
est volontairement public en développement; seules les opérations métier
exigent un jeton. La Gateway fournit un endpoint de santé minimal
`/actuator/health` sur son port HTTP et ne révèle que l'état agrégé. Les
endpoints Actuator des services Spring écoutent sur le port de management
interne 9080, non publié; `/actuator/prometheus` n'est pas routé par la Gateway.
La même exigence JWT s'applique aux routes métier d'Interview et Document,
y compris lorsqu'elles sont appelées directement sur leurs ports hôte 8086 et
8087. Notification ne publie pas d'API métier HTTP : il consomme RabbitMQ;
seuls `health` et `info` y sont exposés, sans données personnelles ou secrets.
Les healthchecks publics sont limités à l'état agrégé nécessaire à Compose; le
WSDL, le XSD et `/ws` du registre SOAP restent protégés par un jeton de service.

Les erreurs courantes sont :

- `400 Bad Request` : validation du JSON échouée;
- `404 Not Found` : candidat, offre ou candidature introuvable;
- `409 Conflict` : e-mail déjà utilisé ou candidature en double;
- `503 Service Unavailable` : Matching est indisponible lors d'une demande de
  classement. Lors de la création d'une candidature, une panne distante laisse
  plutôt la candidature dans un statut de reprise;
- `502 Bad Gateway` : la passerelle ne peut pas joindre Recruitment.

## 7. Configuration

Les fichiers `application.yml` de chaque module définissent les ports locaux et
les valeurs par défaut. Sous Compose, les variables d'environnement remplacent
ces valeurs :

| Variable | Utilisée par | Exemple Compose |
|---|---|---|
| `RECRUITMENT_SERVICE_URL` | API Gateway | `http://recruitment-service:8081` |
| `DB_URL` | Services métier | URL JDBC du conteneur PostgreSQL |
| `DB_USERNAME`, `DB_PASSWORD` | Services métier | Identifiants de développement |
| `DIPLOMA_SERVICE_URL` | Recruitment | `http://diploma-registry-service:8083/ws` |
| `MATCHING_HOST` | Recruitment | `matching-service` |
| `MATCHING_GRPC_PORT` | Recruitment | `9090` |
| `RETRY_RECEIVED_AFTER_SECONDS` | Recruitment | `300` |
| `GRPC_PORT` | Matching | `9090` |

En local hors Docker, les services utilisent H2 par défaut. Dans les conteneurs,
ils utilisent chacun leur base PostgreSQL. Les identifiants présents dans
`docker-compose.yml` sont destinés au développement et ne sont pas des secrets
de production.

## 8. Limites connues

- Le registre compare le nom complet (`firstName + " " + lastName`) par égalité
  exacte, sans recherche partielle ou approximative. La comparaison ignore la
  casse et les valeurs SOAP sont nettoyées avec `trim()`.
- La configuration Keycloak, RabbitMQ, SMTP et RustFS de Compose est une
  configuration de développement uniquement; elle ne remplace pas un gestionnaire
  de secrets, TLS, sauvegardes ou une configuration haute disponibilité.
- La file d'audit RabbitMQ est bornée à 1000 messages et ne constitue pas un
  stockage d'événements permanent.
- Le contrôle de format PDF vérifie le MIME et la signature; DOCX vérifie la
  structure minimale d'un package OOXML. Le dépôt ne fournit pas d'antivirus.

## 9. Démarrer et arrêter le projet

Depuis la racine du dépôt, avec Docker Desktop démarré :

```powershell
docker compose up --build
```

Matching et le registre SOAP ne publient pas les ports 8082/8083 par défaut
(le port gRPC 9090 est également interne). Pour le débogage avec SoapUI ou
grpcurl, utiliser :

```powershell
docker compose -f docker-compose.yml -f docker-compose.debug.yml up
```

Cette surcharge publie 8082, 8083 et 9090 sur l'hôte; le WSDL SOAP est
authentifié et les appels métier restent protégés même en accès direct. Les
healthchecks Compose utilisent les ports internes et restent actifs dans les
deux modes.

Les conteneurs Matching et Diploma Registry déjà créés avec une ancienne
configuration peuvent conserver leurs anciennes publications de ports. Pour
appliquer le mapping courant, les recréer sans supprimer les volumes :

```powershell
docker compose up -d --force-recreate matching-service diploma-registry-service
```

Si Docker ne peut pas arrêter un ancien conteneur bloqué, redémarrer Docker
Desktop puis relancer cette commande. Ne pas supprimer les volumes de données.

Pour exécuter Compose en arrière-plan :

```powershell
docker compose up --build -d
```

Vérifier l'état et la santé des conteneurs :

```powershell
docker compose ps
```

Lire les journaux d'un service :

```powershell
docker compose logs -f recruitment-service
docker compose logs -f matching-service
docker compose logs -f diploma-registry-service
docker compose logs -f api-gateway
docker compose logs -f interview-service
docker compose logs -f document-service
docker compose logs -f notification-service
```

Arrêter les conteneurs sans supprimer les données persistées :

```powershell
docker compose down
```

Les données sont conservées dans les volumes Docker. L'option `-v` supprimerait
ces volumes et les données de développement correspondantes.

## 10. Démo de panne

Exécuter ces commandes PowerShell depuis la racine du dépôt, avec Docker Compose
démarré. La SPA est sur `http://localhost:3000`; la Gateway est sur le port 8085 et
Keycloak sur `http://localhost:8090`.

### Matching indisponible

Pour les appels PowerShell, utilisez un jeton obtenu par Authorization Code +
PKCE via Postman ou le frontend. Ne mettez jamais un access token dans un script
commité :

```powershell
$token = '<access token OAuth2 du compte recruiter>'
$authHeaders = @{ Authorization = "Bearer $token" }
$PSDefaultParameterValues['Invoke-RestMethod:Headers'] = $authHeaders
```

Créer le candidat et l'offre avant d'arrêter Matching :

```powershell
$baseUrl = 'http://localhost:8085'
$candidate = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/candidates" -ContentType 'application/json' -Body (@{
    firstName = 'Demo'
    lastName = 'Candidate'
    email = "matching-down-$([guid]::NewGuid().ToString('N'))@example.test"
    skills = @('Java', 'Spring Boot')
    experienceYears = 5
    diplomaTitle = 'Computer Science'
    diplomaInstitution = 'IIT'
    diplomaYear = 2024
} | ConvertTo-Json -Depth 4)
$offer = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/offers" -ContentType 'application/json' -Body (@{
    title = 'Backend Developer'
    description = 'Développement des services RecruitHub'
    requiredSkills = @('Java', 'Spring Boot')
    requiredExperienceYears = 3
} | ConvertTo-Json -Depth 4)

docker compose stop matching-service
$application = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/candidatures" -ContentType 'application/json' -Body (@{
    candidateId = $candidate.id
    offerId = $offer.id
} | ConvertTo-Json)
$application.status
```

Réponse attendue : `SCORING_PENDING`. Redémarrer Matching, attendre le scheduler,
puis relire la candidature :

```powershell
docker compose start matching-service
Start-Sleep -Seconds 45
$updated = Invoke-RestMethod -Uri "$baseUrl/api/v1/candidatures/$($application.id)"
$updated.status
```

### OAuth2 Postman (Authorization Code + PKCE)

Dans Postman, configurer OAuth 2.0 avec Grant Type `Authorization Code
(With PKCE)`, callback `https://oauth.pstmn.io/v1/callback`, Auth URL
`http://localhost:8090/realms/recruithub/protocol/openid-connect/auth`, Access
Token URL `http://localhost:8090/realms/recruithub/protocol/openid-connect/token`,
Client ID `recruithub-spa`, code challenge method `S256`, et scopes `openid
profile email`. Le client est public : laisser le secret client vide. Ajouter le
token obtenu comme Bearer Token aux appels API. Les rôles effectifs sont vérifiés
par les services, pas par l'interface ni par des headers personnalisés.

Comptes locaux documentés dans `README.md` : `candidate`,
`recruiter`, `platform-admin`; leurs mots de passe `*DevOnly*` sont réservés à
la démonstration. La console Keycloak est sur `http://localhost:8090`.

### Entretiens, événements et documents

`POST /api/v1/interviews` exige le rôle recruteur/admin et un `applicationId`
existant. Les emails sont résolus depuis le profil de candidature côté serveur;
le payload ne peut pas usurper un participant. Les instants ISO-8601 sont
convertis en UTC. Les transitions permises sont :

```text
CREATED -> CONFIRMED -> COMPLETED
   |             |
   +-> CANCELLED <-+
```

Le candidat participant peut confirmer ou annuler; seul le recruteur/admin peut
terminer. Chaque création/changement publie un événement pour le candidat et le
recruteur. Le contrat JSON commun est
`contracts/events/domain-event.schema.json`, l'échange est `recruithub.events`,
la file consommée est `recruithub.notifications` et la file consultable (rétention
maximale 1000) est `recruithub.events.audit`. RabbitMQ Management est à
`http://localhost:15672`; les courriels expédiés via SMTP `mailpit:1025` sont
visibles dans Mailpit à `http://localhost:8025`. La table `processed_event`
rend la consommation idempotente. Après trois tentatives avec backoff, les
messages non traités sont routés vers `recruithub.notifications.dlq` via
l'échange `recruithub.notifications.dlx`; les événements invalides sont envoyés
directement en DLQ.

Le type `ApplicationDecided` transporte l'identifiant de candidature, l'offre,
le candidat, la décision et sa date. Notification Service envoie au candidat
un message français distinct pour l'acceptation ou le refus, avec le commentaire
du recruteur lorsqu'il existe; `eventId` préserve l'idempotence.

Pour consulter la DLQ, ouvrir RabbitMQ Management > **Queues and Streams** >
`recruithub.notifications.dlq`, choisir **Get messages**, puis lire le payload.
Pour rejouer un message, le republier vers l'échange `recruithub.events` avec
comme routing key le type de l'événement (par exemple `application.created` ou
`interview.created`) et le payload JSON d'origine. Acquitter/supprimer le
message DLQ après vérification afin d'éviter une nouvelle tentative manuelle.

Pour CV/documents, utiliser `POST /api/v1/documents?applicationId={id}` en
multipart avec le champ `file`. PDF et DOCX valides seulement, 10 MiB max.
Les objets sont créés dans le bucket privé RustFS; les métadonnées restent dans
`document-db`. Les endpoints metadata/liste et
`GET /api/v1/documents/{id}/download-url` revérifient l'accès à la candidature
auprès de Recruitment avec le JWT courant. Le lien signé S3 expire en 120 s
(paramètre configurable et plafonné à 10 min); les objets ne sont jamais
anonymement publiés.

### Vérifications

```powershell
mvn clean test
Set-Location frontend
npm run build
npm run lint
Set-Location ..
docker compose config
```

Réponse attendue : `SCORED`.

### Registre des diplômes indisponible

Créer un autre candidat et une autre offre avant d'arrêter le registre :

```powershell
$candidate = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/candidates" -ContentType 'application/json' -Body (@{
    firstName = 'Demo'
    lastName = 'Candidate'
    email = "diploma-down-$([guid]::NewGuid().ToString('N'))@example.test"
    skills = @('Java', 'Spring Boot')
    experienceYears = 5
    diplomaTitle = 'Computer Science'
    diplomaInstitution = 'IIT'
    diplomaYear = 2024
} | ConvertTo-Json -Depth 4)
$offer = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/offers" -ContentType 'application/json' -Body (@{
    title = 'Backend Developer'
    description = 'Développement des services RecruitHub'
    requiredSkills = @('Java', 'Spring Boot')
    requiredExperienceYears = 3
} | ConvertTo-Json -Depth 4)

docker compose stop diploma-registry-service
$application = Invoke-RestMethod -Method Post -Uri "$baseUrl/api/v1/candidatures" -ContentType 'application/json' -Body (@{
    candidateId = $candidate.id
    offerId = $offer.id
} | ConvertTo-Json)
$application.status
```

Réponse attendue : `DIPLOMA_PENDING_VERIFICATION`; le score peut déjà être
présent, car Matching est appelé même si le registre ne répond pas. Redémarrer
le registre et relire après le scheduler :

```powershell
docker compose start diploma-registry-service
Start-Sleep -Seconds 45
$updated = Invoke-RestMethod -Uri "$baseUrl/api/v1/candidatures/$($application.id)"
$updated.status
```

Réponse attendue : `SCORED`.

## 11. Vérifications rapides et Postman

Endpoints de santé :

| Service | URL |
|---|---|
| API Gateway | `http://localhost:8085/actuator/health` (signal minimal public) |
| Recruitment | Healthcheck Compose : `http://recruitment-service:9080/actuator/health` |
| Matching | Healthcheck Compose : `http://matching-service:9080/actuator/health` |
| Diploma Registry | Healthcheck Compose : `http://diploma-registry-service:9080/actuator/health` |

Matching et Diploma Registry ne publient aucun port hôte par défaut. Pour
interroger les endpoints métier internes depuis l'hôte, activer
`docker-compose.debug.yml`. Le port management 9080 n'est jamais publié dans
Compose.

Pour tester le parcours métier dans Postman :

1. `POST http://localhost:8085/api/v1/candidates` avec un candidat et les
   renseignements de diplôme de démonstration ci-dessus.
2. `POST http://localhost:8085/api/v1/offers` avec une offre et ses compétences.
3. `POST http://localhost:8085/api/v1/candidatures` avec les identifiants
   retournés aux étapes précédentes.
4. Vérifier la réponse : `diplomaVerified: true`, un score et normalement
   `status: "SCORED"`.
5. `GET http://localhost:8085/api/v1/offers/{offerId}/ranking` pour vérifier le
   classement retourné par Matching.

Exemples de corps JSON pour les trois requêtes `POST` :

`POST /api/v1/candidates` :

```json
{
  "firstName": "Demo",
  "lastName": "Candidate",
  "email": "demo@example.test",
  "skills": ["Java", "Spring Boot"],
  "experienceYears": 5,
  "diplomaTitle": "Computer Science",
  "diplomaInstitution": "IIT",
  "diplomaYear": 2024
}
```

`POST /api/v1/offers` :

```json
{
  "title": "Backend Developer",
  "description": "Développement des services RecruitHub",
  "requiredSkills": ["Java", "Spring Boot", "PostgreSQL"],
  "requiredExperienceYears": 3
}
```

`POST /api/v1/candidatures` (remplacer les identifiants par ceux retournés
par les deux premiers appels) :

```json
{
  "candidateId": 1,
  "offerId": 1
}
```

Ce parcours teste de bout en bout la passerelle, l'API REST, SOAP et gRPC.
`contracts/openapi.yaml` indique un serveur par défaut sur le port 8080 pour un
lancement local direct; pour Docker Compose, utiliser le port hôte 8085.

Pour SoapUI ou grpcurl, démarrer l'overlay décrit en section 9. Les URLs hôte
`http://localhost:8083/ws/diploma.wsdl` et `localhost:9090` ne sont disponibles
qu'avec cet overlay; le WSDL/XSD et les opérations SOAP exigent un JWT de
service. Par défaut, ces ports ne sont pas publiés.

## 12. Tests et compilation

Depuis la racine :

```powershell
mvn clean test
```

Pour tester un module avec ses dépendances Maven nécessaires :

```powershell
mvn -pl matching-service -am test
mvn -pl diploma-registry-service -am test
```

Les tests existants couvrent notamment le routage de la passerelle, les règles
de recrutement, le traitement des candidatures, le calcul et le service gRPC,
ainsi que l'endpoint et l'intégration SOAP.

## 13. Observabilité

La pile de base conserve les mêmes conteneurs. Zipkin, Prometheus et Grafana
sont ajoutés uniquement avec le profil `observability` :

```powershell
docker compose --profile observability up --build -d
docker compose --profile observability ps
```

| Outil | Adresse | Usage |
|---|---|---|
| Zipkin | `http://localhost:9411` | Recherche des traces distribuées |
| Prometheus | `http://localhost:9091` | Cibles, requêtes PromQL et métriques brutes |
| Grafana | `http://localhost:3001` | Tableau provisionné « RecruitHub Overview » |

Grafana utilise le compte local de démonstration `admin` /
`admin-demo-only`; ne pas le réutiliser hors du poste de développement. Le
tableau s'actualise toutes les 5 secondes sur une fenêtre initiale de 15
minutes. Il présente le débit et le p95 HTTP par service, les circuits
SOAP/gRPC, les appels refusés et reprises, les candidatures en attente,
les erreurs HTTP et l'état des cibles Prometheus.

Actuator écoute sur `9080` dans le réseau Compose. Ce port de management n'est
pas publié sur l'hôte; le port de l'application et la Gateway ne servent donc
pas `/actuator/prometheus`. Les healthchecks Compose interrogent le port privé.
Prometheus collecte les sept services Java. Le taux d'échantillonnage des
traces est configurable par `TRACING_SAMPLING_PROBABILITY` (1.0 en
développement). La propagation W3C porte le contexte HTTP vers Recruitment,
puis vers le registre SOAP et Matching gRPC; les observations RabbitMQ
propagent aussi le contexte aux consommateurs Notification et Interview.
Le registre compte les `traceparent` reçus dans
`recruithub_trace_context_received_total`.

Pour retrouver une trace de candidature complète :

1. Créer une candidature dans l'interface (`http://localhost:3000`) ou envoyer
   `POST /api/v1/candidatures` à la Gateway (`http://localhost:8085`) avec un
   jeton candidat valide.
2. Dans Zipkin, rechercher le service `api-gateway`, puis sélectionner la
   requête `POST /api/v1/candidatures` dans les dernières minutes.
3. Ouvrir la trace et vérifier les spans des services `api-gateway`,
   `recruitment-service`, `diploma-registry-service` et `matching-service`.
   Les logs Java incluent aussi `traceId` et `spanId` pour recouper les appels.

Démo panne/récupération (environ cinq minutes) :

1. Envoyer une candidature et retrouver ses quatre spans dans Zipkin.
2. Arrêter Matching : `docker compose stop matching-service`. Envoyer plusieurs
   candidatures, puis ouvrir le tableau de bord dans Grafana. Le circuit gRPC
   passe à l'état ouvert, les appels refusés augmentent et la jauge
   `SCORING_PENDING` monte.
3. Redémarrer Matching : `docker compose start matching-service`. Après son
   healthcheck, les reprises du `ApplicationRetryScheduler` recalculent les
   scores; la jauge `SCORING_PENDING` baisse et le circuit revient à fermé.

Les métriques de statut n'utilisent que des valeurs fixes; aucun identifiant
de candidat ou e-mail ne sert d'étiquette. Les tests Micrometer et de
propagation ne nécessitent pas de conteneur Zipkin ou Prometheus.

## 14. Landing publique et thème Keycloak

La landing (`http://localhost:3000/`) et le détail (`/offres/{id}`) sont
accessibles sans session. Ils lisent uniquement l’API dédiée
`GET /api/v1/public/offers` et `GET /api/v1/public/offers/{id}`. La recherche
`q` porte sur le titre et les compétences, `page` commence à 0, `size` est
limité à 50, et `sort` accepte `TITLE_ASC`, `TITLE_DESC`, `EXPERIENCE_ASC` ou
`EXPERIENCE_DESC`. Les réponses incluent uniquement l’identifiant, le titre,
la description, les compétences et l’expérience requise. `/api/v1/offers`
reste protégé.

Le tableau de bord connecté se trouve sur `/dashboard`. Keycloak est initialisé
avec `check-sso` et PKCE S256; le fichier `frontend/public/silent-check-sso.html`
permet de vérifier la session sans forcer une connexion au chargement. Les
routes métier demandent toujours une authentification. `returnTo` est limité à
un chemin interne validé.

Le thème est dans `infra/keycloak/themes/recruithub` et monté en lecture seule
dans le conteneur Keycloak 26.3.2. L’import de première installation active
l’inscription et la vérification d’adresse; SMTP pointe vers Mailpit (`mailpit:1025`)
et le seul rôle applicatif attribué par défaut est `candidate`. Pour une base
Keycloak existante, modifiez le realm dans la console d’administration ou
effectuez un import avec écrasement pendant l’arrêt du serveur. N’effacez pas le
volume. Les caches de thème sont désactivés en développement; redémarrez
Keycloak après les changements CSS. Voir Mailpit sur `http://localhost:8025`
pour consulter le courriel de vérification.

Captures utiles pour le rapport : landing avec la liste réelle, résultat filtré,
détail partageable, thème de connexion et tableau de bord après connexion.
