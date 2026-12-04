# RecruitHub Front-end

Interface React en français pour gérer les candidats, les offres, les candidatures,
les entretiens et les CV/documents. La SPA utilise OIDC Authorization Code + PKCE
avec Keycloak et communique uniquement en HTTP/JSON avec l’API Gateway; elle
n’appelle ni SOAP ni gRPC directement.

## Prérequis

- Node.js 20.19+ ou 22.12+
- La pile RecruitHub disponible via Docker Compose

## Installation et lancement local

Depuis `frontend/` :

```powershell
npm ci
Copy-Item .env.example .env.local
npm run dev
```

Le serveur Vite écoute strictement sur `http://localhost:3000`, origine autorisée
par défaut par la Gateway. Les variables `VITE_API_BASE_URL`, `VITE_KEYCLOAK_URL`,
`VITE_KEYCLOAK_REALM` et `VITE_KEYCLOAK_CLIENT_ID` sont configurables dans
`.env.local`; les valeurs de développement par défaut pointent vers
`localhost:8085` et le realm `recruithub` sur `localhost:8090`. Les variables
sont injectées au build : redémarrer Vite après toute modification.

## Vérifications

```powershell
npm run lint
npm run build
npm run preview
```

Les tests navigateur Playwright sont séparés du build et nécessitent toute la
pile Docker Compose démarrée (Gateway, Keycloak, Recruitment, Matching, SOAP,
RabbitMQ et Mailpit). Copier `.env.example` vers `.env.local`, vérifier les
variables `E2E_*` (identifiants de démonstration locaux uniquement), puis lancer :

```powershell
npm run test:e2e
```

Le scénario nominal crée une offre de test et une candidature; il attend
`SCORED` au maximum trois minutes et vérifie le classement côté recruteur.
Les offres de test ont un titre unique pour ne pas dépendre de données
préexistantes. Les tests E2E ne sont pas inclus dans `mvn test`.

Les routes sont définies dans `src/api/routes.ts`; les types des réponses et des
requêtes suivent `../contracts/openapi.yaml`. L’OpenAPI ne décrit pas
`scoringCompleted`; le pipeline utilise le champ `score` nullable pour savoir si
le calcul est confirmé. Le contrôleur backend renvoie aussi une map `fields`
dans les réponses 400 de validation; l’interface l’affiche sous les champs
concernés lorsque cette information est présente.

## Docker

Image multi-étapes (Vite compilé puis servi par Nginx) :

```powershell
docker build --build-arg VITE_API_BASE_URL=http://localhost:8085 -t recruithub-frontend .
docker run --rm -p 3000:80 recruithub-frontend
```

Le service `frontend` est intégré au `docker-compose.yml` racine :

```yaml
  frontend:
    build:
      context: ./frontend
      dockerfile: Dockerfile
      args:
        VITE_API_BASE_URL: http://localhost:8085
        VITE_KEYCLOAK_URL: http://localhost:8090
    ports:
      - "3000:80"
```

Le navigateur utilise le port hôte `8085` pour atteindre la Gateway. Le port
`3000` du front correspond à l’origine CORS autorisée par défaut.

## Interface

Thème sombre par défaut, thème clair mémorisé localement, navigation responsive,
respect de `prefers-reduced-motion` et textes alternatifs/labels pour les
contrôles. Captures conseillées : vue d’ensemble, panneau candidat avec le
remplissage démo, pipeline en attente, classement avec podium et état Gateway.

La SPA n'offre aucun sélecteur de rôle : le rôle visible provient du token
Keycloak. Le candidat voit son espace, son profil, les offres et ses démarches;
le recruteur et l'administrateur disposent du tableau de bord de gestion. Les
autorisations et le filtrage des données sont également vérifiés par le backend.
Les pages Entretiens et Documents exposent les workflows REST; le serveur
vérifie à nouveau l'accès et ne transmet jamais les secrets de stockage au navigateur.
