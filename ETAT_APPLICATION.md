# État global de l’application RecruitHub

**État relevé le :** 4 décembre 2026
**Base de développement :** `develop` après fusion de `fix/hardening`, de la décision et de l’observabilité
**But du document :** décrire l’architecture, les fonctions présentes, l’exécution
locale, les vérifications disponibles et les limites connues.

## 1. Résumé exécutif

Le service Recruitment fournit aussi une gestion d'actualités éditoriales. Les routes publiques ne renvoient que les articles publiés; la rédaction est réservée aux recruteurs et administrateurs, avec vérification du propriétaire pour les recruteurs. Le frontend expose la section sur `/`, le détail `/actualites/:id` et la gestion `/news`. Les articles utilisent du Markdown brut avec contrôle serveur et affichage sans HTML brut ni images distantes. Les exemples de contenu sont activés par les profils `dev` et `demo` uniquement.

RecruitHub est une plateforme de recrutement en microservices. Les utilisateurs
passent par un frontend React et l’API Gateway. Le service Recruitment expose
les fonctions candidats, offres et candidatures; il orchestre la vérification
des diplômes par SOAP et le calcul/classement par gRPC. Les services ajoutés
gèrent les entretiens, les documents privés et les notifications asynchrones.
Keycloak fournit l’identité OIDC/JWT.

Avant le redémarrage de Docker Desktop, les conteneurs Compose étaient démarrés
et leurs healthchecks réussissaient; le frontend répondait sur le port 3000.
`docker compose config --quiet` est valide. Les conteneurs Matching et Diploma
Registry provenaient toutefois de l'ancienne configuration et publiaient encore
8082/8083. Leur recréation a échoué car Docker ne pouvait arrêter des processus
zombie. Après autorisation, Docker Desktop a été redémarré; son dernier état
observé était `starting` et l'API du daemon renvoyait HTTP 500. L'état final de
la pile n'a donc pas pu être vérifié. Aucun volume n'a été supprimé.

Les modifications du dépôt sont regroupées en commits Conventional Commits
thématiques sur `fix/hardening`.

## 2. Technologies et structure

- Java 21, Maven multi-module, Spring Boot 3.5.6 et Spring Cloud 2025.0.0.
- PostgreSQL 17 sous Docker Compose; H2 pour le développement local de plusieurs
  modules.
- REST/JSON derrière Spring Cloud Gateway.
- SOAP/WSDL/XSD pour le registre des diplômes.
- gRPC/Protocol Buffers pour le calcul et le classement.
- Keycloak/OIDC, Authorization Code + PKCE pour le navigateur, JWT signé RS256
  validé par JWKS.
- RabbitMQ pour les événements, Notification Service pour le SMTP et Mailpit
  comme boîte mail locale de développement.
- RustFS, compatible S3, pour les objets documentaires privés.
- Frontend React 18, TypeScript, Vite et Tailwind CSS.

Le POM racine contient sept modules Java. Le contrat REST est
`contracts/openapi.yaml`, le contrat gRPC est `contracts/matching.proto`, et
les contrats SOAP se trouvent dans les ressources du registre.
`contracts/events/domain-event.schema.json` décrit les événements RabbitMQ.
Les fichiers sous `target/generated-sources/` sont générés; ils ne doivent pas
être modifiés à la main.

## 3. Services, responsabilités et ports

| Service | Responsabilité | Port hôte | Dépendances principales |
|---|---|---:|---|
| API Gateway | Entrée HTTP, routage, sécurité JWT et CORS | 8085 | Recruitment, Interview, Document, Keycloak |
| Recruitment Service | API métier, persistance et orchestration candidature | 8084 | PostgreSQL, SOAP Registry, Matching gRPC, RabbitMQ |
| Matching Service | Calcul de scores, persistance et classement gRPC | aucun par défaut (debug : 8082 et 9090) | PostgreSQL, Keycloak pour les jetons internes |
| Diploma Registry Service | Vérification de diplômes par SOAP | aucun par défaut (debug : 8083) | PostgreSQL, Keycloak pour les jetons internes |
| Interview Service | Planification et cycle de vie des entretiens | 8086 | PostgreSQL, Recruitment, RabbitMQ |
| Document Service | Métadonnées, contrôle d’accès et liens de téléchargement | 8087 | PostgreSQL, Recruitment, RustFS |
| Notification Service | Consommation des événements et envoi de courriels | 8088 | RabbitMQ, SMTP/Mailpit |
| Frontend | SPA métier et authentification navigateur | 3000 | API Gateway, Keycloak |
| Keycloak | Connexion OIDC, utilisateurs et rôles | 8090 | Realm de développement |
| RabbitMQ | Broker AMQP et interface de gestion | 5672, 15672 | — |
| Mailpit | SMTP et interface de consultation des courriels | 1025, 8025 | — |
| RustFS | Stockage objet S3 compatible et console | 9000, 9001 | — |

Chaque service métier possède sa propre base PostgreSQL : `recruitment-db`,
`matching-db`, `diploma-db`, `interview-db`, `document-db` et
`notification-db`. Les objets des documents sont dans le volume
`document-objects`; RabbitMQ possède le volume `rabbitmq-data`. Les services ne
partagent pas directement leurs bases.

## Espace emploi public

La route `/emploi` regroupe les offres publiques filtrables et les actualités publiées; la landing conserve les aperçus et liens d'accès. L'API Recruitment expose recherche paginée, facettes de compétences/expérience et offres similaires. La pagination des offres est côté serveur, et les filtres sont partageables dans l'URL. Les favoris et les cinq recherches récentes sont locaux à l'appareil.

Le modèle d'offre actuel comprend `id`, `title`, `description`, `requiredSkills` et `requiredExperienceYears`. Il ne fournit ni entreprise, lieu, salaire, type de contrat ou date de publication. Le tri « Plus récentes » utilise l'identifiant décroissant comme approximation, et aucune date n'est présentée comme une date réelle.

## 4. Fonctions métier actuelles

### Candidats, offres et candidatures

- CRUD des candidats et des offres par l’API Recruitment.
- Une adresse e-mail candidat est unique.
- Une candidature référence un candidat et une offre; une même paire ne peut
  pas postuler deux fois.
- À la création, le service persiste la candidature, tente la vérification du
  diplôme quand les informations nécessaires existent, puis demande un score.
- Un recruteur ou administrateur peut décider définitivement ACCEPTED/REJECTED
  sur une candidature dont le score est confirmé; l'événement est ajouté à
  l'outbox dans la transaction et notifié au candidat en français.
- Les données de candidat comprennent notamment le nom, les compétences,
  l’expérience et, si fourni, diplôme/établissement/année.

### Statuts du traitement candidature

| Statut | Signification et comportement |
|---|---|
| `RECEIVED` | État initial avant traitement. |
| `DIPLOMA_PENDING_VERIFICATION` | Le registre SOAP n’a pas pu confirmer le diplôme; le scheduler réessaie. Le score peut déjà avoir été obtenu. |
| `SCORING_PENDING` | La vérification du diplôme est terminée, mais Matching n’a pas confirmé le score; le scheduler réessaie. |
| `DIPLOMA_NOT_FOUND` | Le diplôme est absent, non renseigné ou non reconnu; traitement final quand le score est disponible et décidable. |
| `SCORED` | Le score est confirmé et le diplôme a été vérifié; candidature décidable. |
| `ACCEPTED` | Décision définitive du recruteur/admin; aucun nouveau traitement scheduler. |
| `REJECTED` | Décision définitive du recruteur/admin; aucun nouveau traitement scheduler. |

Le scheduler s’exécute toutes les 30 secondes et reprend également les
candidatures `RECEIVED` plus anciennes que 300 secondes (configurable avec
`RETRY_RECEIVED_AFTER_SECONDS`). Les traitements verrouillent la ligne de la
candidature afin d’éviter des appels distants concurrents. Une candidature
`SCORED` n’est pas retraitée. L’interface rafraîchit les candidatures en attente
toutes les 5 secondes. Un score enregistré par Matching n’est pas à lui seul
suffisant pour apparaître dans le classement : Recruitment ne présente que les
scores confirmés dans son propre état de candidature.

`DIPLOMA_VERIFIED` et `PENDING` n’ont aucun producteur ni consommateur et ont
été retirés de l’enum et du contrat. Le statut JPA est stocké comme texte
(`EnumType.STRING`), sans Flyway/Liquibase; Hibernate applique
`ddl-auto: update`. Les bases historiques doivent normaliser toute ligne avec
ces valeurs avant le déploiement, en tenant compte des indicateurs de vérification
et de score (ne pas convertir `PENDING` aveuglément).

### Vérification des diplômes et matching

- Recruitment appelle le registre SOAP avec les données du candidat. Le registre
  compare le nom complet et les champs du diplôme; la comparaison du nom complet
  est exacte, sans rapprochement approximatif.
- Une faute SOAP « diplôme introuvable » n’est pas considérée comme panne du
  service et ne doit pas empêcher la tentative de calcul du score.
- Matching calcule un score sur 100 à partir des compétences et de l’expérience,
  le conserve dans sa base, et fournit le classement par gRPC en ordre
  décroissant.
- Le protocole est défini dans `contracts/matching.proto`; les stubs Java sont
  générés par Maven.

### Entretiens, notifications et documents

- Interview Service permet au recruteur/admin de planifier un entretien à partir
  d’une candidature. Les e-mails des participants sont résolus côté backend.
- Transitions d’entretien : `CREATED → CONFIRMED → COMPLETED`, ou annulation
  depuis `CREATED`/`CONFIRMED`. Le candidat participant peut confirmer ou
  annuler; terminer un entretien est réservé au recruteur/admin.
- Les événements de candidature et d’entretien sont publiés à RabbitMQ.
  Notification Service les consomme et transmet les messages par SMTP. Mailpit
  permet de visualiser les courriels locaux.
- Document Service accepte PDF/DOCX jusqu’à 10 Mio, enregistre les métadonnées
  dans PostgreSQL et les objets dans le bucket privé RustFS. Il vérifie l’accès
  à la candidature côté Recruitment et produit des liens signés de courte durée.

## 5. Authentification et autorisations

Le navigateur s’authentifie avec Keycloak via Authorization Code + PKCE; aucun
secret de client n’est embarqué dans le frontend. Les requêtes API protégées
portent un jeton Bearer. La Gateway et les services HTTP valident les jetons et
les rôles. Recruitment associe un candidat à son profil par e-mail vérifié et
filtre ses profils/candidatures. Interview limite les vues aux participants
pour les comptes candidats; Document vérifie l’accès à la candidature.

Le frontend adapte son tableau de bord et sa navigation :

- **Candidat** : espace personnel, profil, offres, candidatures, entretiens et
  documents.
- **Recruteur** : tableau de bord global, gestion, classement et opérations de
  recrutement.
- **Admin** : vue de gestion globale et accès d’administration Keycloak.

Les contrôles UI ne sont pas une frontière de sécurité; les services backend
doivent toujours autoriser et filtrer leurs réponses.

Les utilisateurs et identifiants actuellement déclarés dans le realm sont des
valeurs de démonstration locales. Ils ne doivent pas être réutilisés dans un
environnement partagé ou de production. Les références aux comptes figurent
dans `README.md` et `infra/keycloak/recruithub-realm.json`.

## 6. API exposée

L’API publique passe par `http://localhost:8085`.

| Domaine | Routes principales |
|---|---|
| Santé | `GET /actuator/health` |
| Candidats | `GET/POST /api/v1/candidates`, `GET/PUT/DELETE /api/v1/candidates/{id}` |
| Offres | `GET/POST /api/v1/offers`, `GET/PUT/DELETE /api/v1/offers/{id}` |
| Offres publiques | `GET /api/v1/public/offers?page=0&size=12&q=...&sort=TITLE_ASC`, `GET /api/v1/public/offers/{id}` (sans jeton; réponse minimale, cache 60 s) |
| Candidatures | `GET/POST /api/v1/candidatures`, `GET/DELETE /api/v1/candidatures/{id}` |
| Décision | `PUT /api/v1/candidatures/{id}/decision` (recruteur/admin; `SCORED` ou `DIPLOMA_NOT_FOUND` avec score confirmé) |
| Classement | `GET /api/v1/offers/{offerId}/ranking` |
| Entretiens | `GET/POST /api/v1/interviews`, `GET /api/v1/interviews/{id}`, `PUT /api/v1/interviews/{id}/status` |
| Documents | `GET/POST /api/v1/documents?applicationId={id}`, `GET /api/v1/documents/{id}`, `GET /api/v1/documents/{id}/download-url` |

Les contrats et réponses sont décrits dans `contracts/openapi.yaml`; SOAP et
gRPC restent des interfaces internes entre services.

## 7. Frontend

Le frontend est documenté plus en détail dans
[`frontend/ETAT_FRONTEND.md`](frontend/ETAT_FRONTEND.md). En résumé, il fournit
une landing publique `/`, des détails d’offre `/offres/:id` et des espaces métier
protégés à partir de `/dashboard`. Keycloak propose l’inscription candidate avec
vérification d’adresse via Mailpit; le thème personnalisé est monté depuis
`infra/keycloak/themes/recruithub`. Ces paramètres ne s’appliquent pas
automatiquement à un realm existant déjà persisté.
les tableaux de bord par rôle, les écrans candidats/offres/candidatures,
classement, entretiens, documents et état de la Gateway. Il utilise React
Router, TanStack Query, React Hook Form, Zod, Framer Motion et Keycloak JS.

Configuration navigateur dans `frontend/.env.example` :

| Variable | Valeur locale par défaut |
|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8085` |
| `VITE_KEYCLOAK_URL` | `http://localhost:8090` |
| `VITE_KEYCLOAK_REALM` | `recruithub` |
| `VITE_KEYCLOAK_CLIENT_ID` | `recruithub-spa` |

Commandes disponibles : `npm run dev`, `npm run build`, `npm run lint`,
`npm run preview`. Vite écoute strictement sur le port 3000. Le front Docker est
compilé dans Node 22 puis servi par Nginx sur le même port hôte.

## 8. Démarrage et consultation

Prérequis pour la pile complète : Docker Desktop avec le moteur démarré.

```powershell
Set-Location C:\Users\Lenovo\Desktop\Recruithub
docker compose up --build -d
docker compose ps
```

Adresses locales :

- Interface : `http://localhost:3000`
- API : `http://localhost:8085`
- Santé Gateway : `http://localhost:8085/actuator/health`
- Keycloak : `http://localhost:8090`
- Mailpit : `http://localhost:8025`
- RabbitMQ Management : `http://localhost:15672`
- Console RustFS : `http://localhost:9001`
- Swagger Recruitment : `http://localhost:8084/swagger-ui/index.html`

Matching (8082/9090) et le registre SOAP (8083) n’exposent pas de port hôte par
défaut. Swagger Recruitment est volontairement public. La Gateway fournit un
signal minimal `/actuator/health`; le management des services tourne sur le
port interne non publié 9080. Le WSDL/XSD requiert un jeton de service valide.

Pour déboguer avec SoapUI ou grpcurl, publier temporairement les ports :

```powershell
docker compose -f docker-compose.yml -f docker-compose.debug.yml up
```

Journaux ciblés :

```powershell
docker compose logs -f api-gateway
docker compose logs -f recruitment-service
docker compose logs -f matching-service
docker compose logs -f diploma-registry-service
docker compose logs -f interview-service
docker compose logs -f document-service
docker compose logs -f notification-service
```

Arrêt sans supprimer les données persistées :

```powershell
docker compose down
```

Ne pas ajouter `-v` sauf si la suppression des volumes de données de
développement est intentionnelle.

Pour lancer Vite hors Docker, les services backend et Keycloak doivent déjà
fonctionner :

```powershell
Set-Location C:\Users\Lenovo\Desktop\Recruithub\frontend
Copy-Item .env.example .env.local
npm ci
npm run dev
```

Windows a auparavant renvoyé `EPERM` pendant `npm ci` sur les binaires Rollup
et esbuild lorsqu’un processus Vite les gardait ouverts. Arrêter Vite avec
`Ctrl+C`, puis retenter l’installation; ne pas arrêter les processus Node
d’autres logiciels. Docker Compose permet d’exécuter le front sans installer
les dépendances Node localement.

## 9. État de validation

Dernières preuves disponibles pour ce dépôt :

- `mvn clean test` : succès, **63 tests, 0 échec, 0 erreur, 0 ignoré**.
- Frontend : `npm run lint` et `npm run build` : succès après `npm ci`.
- `docker compose config --quiet` et la configuration avec l'overlay debug :
  succès.
- Parcours navigateur : connexions candidat/recruteur; création et suivi d’une
  candidature; simulation d’arrêt de Matching puis reprise automatique jusqu’à
  `SCORED`; classement; planification d’entretien; réception des e-mails dans
  Mailpit; téléchargement d’un PDF par URL signée.
- `docker compose config --quiet` : succès à la dernière vérification.
- Pile Compose : conteneurs démarrés, tous les services dotés d’un healthcheck
  signalés sains; frontend en état `running`.

Le frontend dispose maintenant de tests E2E Playwright pour les rôles et le
parcours candidature/classement. La dernière exécution a fait passer le test
candidat; deux assertions E2E ont échoué sur des sélecteurs/navigation. Ces
assertions ont été corrigées ensuite mais le test E2E complet reste à relancer.
Les bases locales persistent entre les démarrages et peuvent contenir des
données de test.

## 10. Limites et éléments à prévoir avant un environnement partagé

- Les mots de passe et secrets Compose/Keycloak/RabbitMQ/RustFS sont des valeurs
  de développement; les remplacer par une gestion externe des secrets.
- Compose est une pile locale, sans configuration de production complète pour
  TLS, haute disponibilité, sauvegardes ni rotation des secrets.
- La vérification du diplôme repose sur les valeurs de nom complet et diplôme;
  elle n’effectue pas de correspondance approximative.
- Le service Document vérifie format et taille, mais aucun antivirus n’est
  configuré dans le dépôt.
- La file d’audit RabbitMQ est bornée et ne constitue pas un journal permanent.
- Les offres ne possèdent pas de `recruiterId`; en conséquence, tout recruteur
  peut décider pour toute offre. Cette limite est documentée jusqu'à l'ajout
  d'une propriété d'offre.
- Les tests E2E automatisés couvrent l'accès candidat/recruteur et le parcours
  candidature/classement; les workflows document/entretien restent à couvrir.

## 11. Observabilité

La branche `feature/observability` ajoute Zipkin, Prometheus et Grafana sous le
profil Compose `observability` (ports hôte 9411, 9091 et 3001). Les endpoints
Actuator/prometheus écoutent sur le port de management privé 9080, non publié;
la Gateway ne les route pas. Les traces utilisent la propagation W3C et un
échantillonnage configurable. Le guide détaille les commandes, la recherche
Zipkin et le scénario d'arrêt de Matching.

## 12. Documents de référence

- [`README.md`](README.md) : démarrage rapide et outils de développement.
- [`GUIDE_PROJET.md`](GUIDE_PROJET.md) : explications détaillées des services,
  contrats, statuts, configuration et démos de panne.
- [`frontend/ETAT_FRONTEND.md`](frontend/ETAT_FRONTEND.md) : état et parcours du
  frontend.
- [`contracts/openapi.yaml`](contracts/openapi.yaml) : contrat HTTP.
- [`contracts/matching.proto`](contracts/matching.proto) : contrat gRPC.
- [`docker-compose.yml`](docker-compose.yml) : services et dépendances locales.
