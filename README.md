# RecruitHub

Plateforme de recrutement sécurisée : gestion REST, authentification Keycloak/OIDC, vérification des diplômes SOAP, Matching gRPC, entretiens, CV/documents privés, événements RabbitMQ et courriels inspectables dans Mailpit.

## Architecture

| Module | Interface | Port |
|---|---|---:|
| `api-gateway` | HTTP, routage `/api/v1/**` | 8085 (hôte) / 8080 (conteneur) |
| `recruitment-service` | REST, orchestration SOAP/gRPC | 8084 (hôte) / 8081 (conteneur) |
| `matching-service` | HTTP actuator + gRPC | interne Docker : 8082 / 9090 |
| `diploma-registry-service` | SOAP, WSDL sur `/ws/diploma.wsdl` | interne Docker : 8083 |
| `interview-service` | REST, cycle de vie d’entretien | 8086 |
| `document-service` | REST, métadonnées + stockage privé RustFS (S3) | 8087 |
| `notification-service` | Consommateur RabbitMQ + SMTP | 8088 |
| `frontend` | SPA React/Vite | 3000 |
| Keycloak | OIDC, JWT RS256/JWKS | 8090 |
| Zipkin (profil `observability`) | Traces distribuées | 9411 |
| Prometheus (profil `observability`) | Métriques | 9091 |
| Grafana (profil `observability`) | Tableau de bord | 3001 |

La page publique `/` présente aussi les articles publiés. Leurs détails sont accessibles sur `/actualites/:id`; les recruteurs et administrateurs rédigent et publient dans `/news`. Les articles sont stockés en Markdown brut, sans images distantes ni HTML rendu.

La page publique [`/emploi`](frontend/ETAT_FRONTEND.md) regroupe les offres et les actualités. Elle permet la recherche, les filtres par compétence et expérience, les favoris locaux et l'ouverture d'un détail partageable. L'API publique des offres accepte `q`, `skills`, `minExperience`, `maxExperience`, `sort`, `page` et `size`; les facettes sont disponibles sur `/api/v1/public/offers/facets` et les offres similaires sur `/api/v1/public/offers/{id}/similar`.

Les contrats partagés sont dans [`contracts/`](contracts/); le WSDL et le schéma XSD du registre SOAP sont dans les ressources de `diploma-registry-service`. La passerelle et les services valident les JWT. Les candidatures, décisions, entretiens et événements de cycle de vie déclenchent des notifications asynchrones. Le traitement planifié reprend les candidatures en attente.

Pour une explication détaillée des services, de leurs échanges, des API, des bases de données et des commandes, consultez le [guide complet du projet](GUIDE_PROJET.md).

## Prérequis

- Java 21
- Maven 3.9+
- Docker avec Docker Compose (pour le démarrage complet)

## Construire et tester

À la racine :

```powershell
mvn test
```

Le service de recrutement utilise H2 par défaut pour le développement local. Les services de matching et du registre utilisent également H2 par défaut. Les variables `DB_URL`, `DB_USERNAME` et `DB_PASSWORD` permettent de configurer PostgreSQL.

## Démarrer l’ensemble

```powershell
docker compose up --build
```

Pour démarrer la pile de démonstration avec les outils d'observabilité :

```powershell
docker compose --profile observability up --build -d
```

Zipkin est disponible sur `http://localhost:9411`, Prometheus sur
`http://localhost:9091` et Grafana sur `http://localhost:3001` (compte local
de démonstration `admin` / `admin-demo-only`). Actuator écoute sur le port
interne non publié `9080`; `/actuator/prometheus` n'est pas exposé par la
Gateway ni par un port hôte. Le [guide](GUIDE_PROJET.md) décrit la recherche
d'une trace complète et le scénario de panne Matching.

La pile inclut les services applicatifs, six bases PostgreSQL, Keycloak, RabbitMQ, Mailpit et RustFS. L’interface web est sur `http://localhost:3000`; l’API passe par la passerelle sur `http://localhost:8085`. La santé de la gateway est publique sur `http://localhost:8085/actuator/health`.

Matching (8082/9090) et le registre SOAP (8083) ne publient aucun port hôte
par défaut. Pour les outils de débogage locaux (SoapUI, grpcurl), utiliser le
fichier de surcharge :

```powershell
docker compose -f docker-compose.yml -f docker-compose.debug.yml up
```

Cette surcharge expose les ports de débogage sur l’hôte; les endpoints SOAP
et WSDL exigent toujours un jeton de service valide.

Comptes Keycloak importés pour le développement local seulement :

| Rôle | Identifiant | Mot de passe de démonstration |
|---|---|---|
| Candidat | `candidate` | `CandidateDevOnly!23` |
| Recruteur | `recruiter` | `RecruiterDevOnly!23` |
| Administrateur | `platform-admin` | `AdminDevOnly!23` |

L’administrateur gère les utilisateurs et leurs rôles dans la console Keycloak (`http://localhost:8090`, compte console `admin` / `AdminConsoleDevOnly!23`). Ces identifiants sont des valeurs locales de démonstration, à remplacer par des secrets gérés hors dépôt avant tout environnement partagé ou de production.

Outils locaux :

- RabbitMQ Management : `http://localhost:15672` (`recruithub` / `recruithub-dev`); la queue bornée `recruithub.events.audit` garde les derniers événements consultables.
- Mailpit : `http://localhost:8025` (SMTP interne `mailpit:1025`).
- RustFS Console : `http://localhost:9001` (`recruithub-rustfs` / `recruithub-rustfs-dev`); le bucket `recruithub-private` n’a pas de policy publique.
- Swagger Recruitment : `http://localhost:8084/swagger-ui/index.html`.

Swagger Recruitment reste public; seul le signal sante minimal de la Gateway est `/actuator/health`.
Le management Actuator des services Java écoute sur le port interne privé 9080,
non publié sur l'hôte. Aucun endpoint Actuator n'est routé par la Gateway.
Les URL `localhost:8082` et `localhost:8083`
ne sont donc pas disponibles avec la configuration Compose par défaut.
Notification Service conserve les événements traités dans `processed_event`;
après trois tentatives, les messages en échec arrivent dans
`recruithub.notifications.dlq` (consultation et rejeu décrits dans
`GUIDE_PROJET.md`).

### Landing publique et offres

La page d’accueil `http://localhost:3000/` est publique. Elle lit les offres
depuis `GET /api/v1/public/offers`; le détail partageable est sur
`/offres/{id}`. L’API renvoie uniquement `id`, `title`, `description`,
`requiredSkills` et `requiredExperienceYears`. Le tableau de bord connecté se
trouve sur `/dashboard`. L’initialisation Keycloak utilise `check-sso`, donc la
landing reste visible quand le serveur d’identité n’est pas disponible.

Le thème `recruithub` est monté depuis `infra/keycloak/themes/recruithub`.
L’inscription Keycloak est activée pour la démonstration, avec vérification de
l’adresse par Mailpit (`http://localhost:8025`); le rôle applicatif par défaut
est `candidate`. Le candidat ne peut pas s’attribuer les rôles recruteur ou
administrateur. Pour une base Keycloak existante, `--import-realm` ne remplace
pas automatiquement le realm déjà créé : appliquez les changements dans la
console d’administration ou faites un import explicite avec le serveur arrêté
et `--override`. Ne supprimez pas le volume Keycloak. En développement, le cache
des thèmes est désactivé dans Compose; redémarrez Keycloak après toute
modification du thème.

Pour présenter le résultat, capturez la landing avec les offres chargées, un
détail d’offre, le formulaire Keycloak et le tableau de bord connecté.

Le registre simulé contient un diplôme de démonstration :

```json
{
  "firstName": "Demo",
  "lastName": "Candidate",
  "email": "demo@example.test",
  "diplomaTitle": "Computer Science",
  "diplomaInstitution": "IIT",
  "diplomaYear": 2024
}
```

## Lancer un module localement

L’interface SPA peut aussi être lancée hors Compose :

```powershell
cd frontend
npm ci
npm run dev
```

Le navigateur utilise `http://localhost:8090` pour Keycloak et `http://localhost:8085` pour l’API.

Lancer les modules Java localement nécessite Keycloak si des appels authentifiés vers SOAP/gRPC ou les services Interview/Document sont exercés :

```powershell
mvn -pl api-gateway spring-boot:run
mvn -pl recruitment-service spring-boot:run
mvn -pl matching-service spring-boot:run
mvn -pl diploma-registry-service spring-boot:run
```

Pour l’intégration locale, configurer `DIPLOMA_SERVICE_URL`, `MATCHING_HOST` et `MATCHING_GRPC_PORT` sur le service de recrutement.
