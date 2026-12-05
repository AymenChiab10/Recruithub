# État du service front RecruitHub

**Dernière vérification :** 4 décembre 2026
**Périmètre :** application web `frontend/` et ses échanges avec l’API RecruitHub.

## 1. Résumé

La page publique `/` inclut une section Actualités alimentée sans authentification par les articles publiés. Les catégories et la pagination sont interactives, et `/actualites/:id` affiche le Markdown dans un rendu sans HTML brut ni images distantes. Les recruteurs et administrateurs disposent de `/news` pour rechercher, modifier, publier, dépublier et supprimer leurs articles (les administrateurs voient tous les articles). Le tableau de bord recruteur présente le nombre d'articles publiés et de brouillons. La gestion utilise TanStack Query, les formulaires existants, une prévisualisation Markdown et des confirmations accessibles.

La route publique `/` présente les offres réellement renvoyées par
`GET /api/v1/public/offers`; `/offres/:id` est leur détail partageable. Le
tableau de bord par rôle est désormais `/dashboard`. Les appels publics
n’envoient pas de jeton et l’initialisation Keycloak est non bloquante (`check-sso`);
les routes métier restent protégées. Une erreur Keycloak ne masque pas les
offres publiques.

Le front RecruitHub est une SPA React responsive, en français, destinée aux
candidats, recruteurs et administrateurs. Elle s’authentifie auprès de Keycloak
avec OpenID Connect Authorization Code + PKCE, puis appelle l’API Gateway en
HTTP/JSON. Les échanges SOAP, gRPC, RabbitMQ et S3 restent derrière les services
backend : le navigateur ne les appelle pas directement.

Le candidat dispose d’un espace centré sur son profil et ses démarches. Le
recruteur et l’administrateur disposent des tableaux de bord et fonctions de
gestion. Les rôles proviennent du jeton Keycloak; masquer une page ou une action
dans le front n’est pas considéré comme une autorisation : les services doivent
également vérifier les droits et filtrer les données.

## 2. Technologies et commandes disponibles

- React 18, TypeScript, Vite et Tailwind CSS.
- React Router pour les pages et TanStack Query pour les requêtes, le cache et
  les rafraîchissements.
- Keycloak JS pour OIDC/PKCE; React Hook Form et Zod pour les formulaires.
- Framer Motion pour les animations; Lucide pour les icônes.
- Polices DM Sans et Space Grotesk embarquées localement via `@fontsource`.

Scripts de `package.json` :

| Commande | Fonction |
|---|---|
| `npm run dev` | Serveur Vite sur `http://localhost:3000` (port strict). |
| `npm run build` | Vérification TypeScript puis compilation Vite. |
| `npm run lint` | Vérification ESLint. |
| `npm run test:unit` | Tests Vitest/Testing Library sur les filtres, la carte d’offre et `returnTo`. |
| `npm run preview` | Prévisualisation du build sur le port 4173. |
| `npm run test:e2e` | Tests Playwright contre la pile Docker Compose démarrée. |

La suite Playwright couvre le contrôle d'accès candidat/recruteur, la création
d'une offre/candidature jusqu'au classement, la décision d'acceptation et son
affichage dans l'espace candidat. `public-landing.spec.ts` crée une vraie offre,
teste recherche et filtre par compétence, ouvre le détail, vérifie le thème
Keycloak, puis suit le retour après connexion. La suite utilise les variables
`E2E_*` documentées dans `.env.example`; les identifiants sont des démonstrations
locales uniquement.

## Espace emploi public

`/emploi` est une page publique avec onglets offres/actualités. Les offres sont paginées côté serveur et filtrables par recherche, compétences, expérience et tri. L'offre sélectionnée est partageable; sur mobile, son détail s'ouvre sur `/emploi/offres/:id`, avec restauration de la position de liste au retour. Les boutons de candidature tiennent compte de l'authentification, du profil candidat et des candidatures connues. Les favoris et les cinq dernières recherches résident dans `localStorage` sur cet appareil uniquement; les favoris ne sont pas synchronisés au serveur.

Les seules propriétés d'offre affichées sont le titre, la description, les compétences requises et l'expérience requise, ainsi qu'un identifiant technique RecruitHub. Les offres n'ont pas de date de publication dans le modèle, donc le front n'affiche pas de date relative. Le tri « Plus récentes » utilise les identifiants décroissants.

Captures conseillées pour le rapport : `/emploi` en grand écran avec liste et détail sélectionné; panneau des filtres avec compétences/expérience; onglet actualités avec catégorie active; détail d'offre mobile puis retour à la liste; écran d'authentification Keycloak après « Postuler ».

## 3. Pages et capacités

| Route | Fonctionnalités |
|---|---|
| `/` | Landing publique, recherche et filtres sur les offres publiées, fonctionnement, rôles et FAQ. |
| `/offres/:id` | Détail public partageable d’une offre et action adaptée selon le rôle connecté. |
| `/dashboard` | Tableau de bord par rôle. Le candidat voit ses candidatures, son profil et les offres; recruteur/admin voient les compteurs globaux, la répartition des statuts, les dernières candidatures et l’état de la Gateway. |
| `/candidates` | Liste/recherche des profils; création et modification par panneau latéral, suppression avec confirmation pour les rôles de gestion. Le candidat ne voit que son profil, peut le créer s’il n’existe pas et le modifier ensuite. |
| `/offers` | Liste et recherche des offres. Création, modification et suppression sont proposées au recruteur/admin; le candidat consulte les opportunités. |
| `/applications` | Création d’une candidature à partir d’un profil et d’une offre, suivi du pipeline REST → SOAP → gRPC → décision, filtre par statut et suppression réservée aux rôles de gestion. Les candidats voient leur décision et son commentaire. |
| `/ranking` | Classement par offre, podium pour les trois premiers, scores et actions d’acceptation/refus pour les candidatures éligibles; route réservée au recruteur/admin. |
| `/interviews` | Planification par le recruteur/admin, consultation des entretiens accessibles au compte et actions de confirmation/annulation/fin selon le statut. Les notifications sont envoyées par le backend. |
| `/documents` | Téléversement et liste de documents associés à une candidature, puis téléchargement via un lien signé après validation serveur. |
| `/system` | État de la Gateway via `/actuator/health`; route réservée au recruteur/admin. |

Une page de secours est affichée pour les routes inconnues. Les pages sont
chargées à la demande. Les erreurs de rendu ont une page de secours, et les
routes réservées affichent une page d’accès refusé 403 pour les rôles non admis.

### Formulaires et pipeline

- Un candidat comprend prénom, nom, e-mail, compétences, années d’expérience et
  diplôme facultatif (titre, établissement et année). Le formulaire propose un
  remplissage de démonstration : `Demo Candidate`, `demo@example.test`,
  `Computer Science`, `IIT`, `2024`.
- Une offre comprend titre, description, compétences requises et expérience
  requise.
- Le pipeline présente les étapes « Reçue » (REST), « Diplôme » (SOAP),
  « Score » (gRPC) et « Décision » (neutre). La décision est en attente après
  confirmation du score, puis affiche acceptation avec coche animée ou refus.
  Les états inconnus restent affichés sans faire échouer l’interface.
- Sur le classement, accepter/refuser ouvre une confirmation avec commentaire
  facultatif (500 caractères maximum). Le cache TanStack Query est actualisé,
  et un 409 affiche « Cette candidature a déjà été décidée ou n'est pas prête ».
- Les animations de décision respectent `prefers-reduced-motion`; les actions
  et le dialogue utilisent des libellés accessibles.
- Les listes de candidatures et le détail sélectionné sont actualisés toutes
  les 5 secondes tant qu’une candidature est `DIPLOMA_PENDING_VERIFICATION` ou
  `SCORING_PENDING`. Le tableau de bord consulte ces données via le même cache.
- Le classement ordonne par rang et rend visuellement les scores sur 100.

## 4. Connexion front/backend

L’URL de base de l’API est `VITE_API_BASE_URL`, par défaut
`http://localhost:8085`. Le navigateur ajoute un jeton Bearer Keycloak aux
requêtes protégées et rafraîchit le jeton avant l’appel. Le client commun
centralise la lecture des réponses, les erreurs HTTP et les erreurs de champs.

| Variable | Valeur de développement |
|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8085` |
| `VITE_KEYCLOAK_URL` | `http://localhost:8090` |
| `VITE_KEYCLOAK_REALM` | `recruithub` |
| `VITE_KEYCLOAK_CLIENT_ID` | `recruithub-spa` |

Ces variables sont définies dans `frontend/.env.example`. Pour le build Docker,
les URL de l’API et de Keycloak sont passées comme arguments de build. Toute
modification de configuration locale nécessite un redémarrage de Vite; en
Docker, il faut reconstruire le front.

Les chemins principaux sont maintenus dans `src/api/routes.ts`. Les opérations
et chemins de plateforme (entretiens/documents, par exemple `/{id}/status` et
`/{id}/download-url`) sont composés dans `src/api/platform.ts`. Les types
TypeScript REST sont dans `src/api/types.ts`; les types des services de
plateforme sont dans `src/api/platform.ts`. Le contrat REST de référence est
`contracts/openapi.yaml`.

| Domaine | Routes appelées par le front |
|---|---|
| Santé | `GET /actuator/health` |
| Candidats | `GET/POST /api/v1/candidates`, `GET/PUT/DELETE /api/v1/candidates/{id}` |
| Offres | `GET/POST /api/v1/offers`, `GET/PUT/DELETE /api/v1/offers/{id}` |
| Candidatures | `GET/POST /api/v1/candidatures`, `GET/DELETE /api/v1/candidatures/{id}` |
| Classement | `GET /api/v1/offers/{offerId}/ranking` |
| Entretiens | `GET/POST /api/v1/interviews`, `PUT /api/v1/interviews/{id}/status` |
| Documents | `GET/POST /api/v1/documents?applicationId=…`, `GET /api/v1/documents/{id}/download-url` |

Le chemin `/api/v1/candidatures` demeure en français pour correspondre au
contrat et aux routes actuelles du backend.

### Gestion des erreurs

- **400** : message de validation; les erreurs de champs renvoyées dans `fields`
  peuvent être affichées sous les contrôles correspondants.
- **404** : élément introuvable ou supprimé.
- **409** : e-mail déjà utilisé, candidature déjà envoyée pour le même couple
  candidat/offre, ou décision impossible car candidature non prête/déjà décidée.
- **502/503** : service temporairement indisponible avec possibilité de
  réessayer.
- **Réseau/API inaccessible** : message explicite invitant à vérifier la
  Gateway. Les erreurs peuvent aussi apparaître en toast.

## 5. Rôles et limites de sécurité

Les rôles `candidate`, `recruiter` et `admin` sont lus dans les rôles du realm
du jeton. L’application n’offre pas de sélection manuelle de rôle. Les routes
de classement et de santé sont gardées côté interface pour recruteur/admin;
la navigation est adaptée au rôle. Les règles d’accès doivent rester appliquées
côté backend également.

Le candidat est associé à son compte par e-mail vérifié. Le backend Recruitment
filtre ses profils et candidatures; Interview filtre les entretiens aux
participants et Document vérifie l’accès à la candidature avant les opérations
sur les fichiers. Le front ne reçoit pas les secrets S3. Les jetons sont
envoyés à la Gateway et aux routes protégées, pas à SOAP ou gRPC directement.

**Limite à retenir :** les pages de candidature, entretiens et documents
consomment la visibilité fournie par les endpoints backend. Le front ne constitue
pas une frontière de sécurité; toute nouvelle route doit appliquer ses
autorisations dans le service qui la fournit.

## 6. Interface, accessibilité et erreurs fonctionnelles connues

- Thème sombre par défaut; thème clair mémorisé dans le stockage local du
  navigateur.
- Navigation latérale repliable, navigation mobile en bas d’écran, cartes
  responsive et animations Framer Motion.
- `prefers-reduced-motion`, lien de saut au contenu, labels, états ARIA,
  squelettes de chargement, confirmations avant suppression et états vides.
- Palette fonctionnelle : bleu pour REST, orange pour SOAP, vert pour gRPC.
- Le statut de santé contrôle uniquement la Gateway. Le navigateur n’interroge
  pas directement les ports des autres services.
- Les documents acceptés par l’interface sont PDF ou DOCX, jusqu’à 10 Mio; le
  serveur reste responsable de valider le type réel et l’accès.

## 7. Organisation du code

```text
frontend/
├── src/
│   ├── api/          # Client HTTP, routes, types, requêtes TanStack Query
│   ├── auth/         # Initialisation Keycloak, contexte et hook d’identité
│   ├── components/   # Formulaires, pipeline, navigation, dialogues, feedback
│   ├── hooks/        # Hooks UI partagés
│   ├── lib/          # Statuts, erreurs et utilitaires
│   ├── pages/        # Pages métier et tableaux de bord
│   └── styles/       # Thème et styles globaux
├── Dockerfile        # Build Vite puis service Nginx
├── nginx.conf        # Service SPA et fallback de routes
├── .env.example      # Configuration de développement
└── package.json      # Scripts et dépendances
```

Le composant racine `src/App.tsx` configure les fournisseurs, la navigation et
les routes. `src/components/Layout.tsx` porte le cadre, la navigation, le
changement de thème et l’indicateur de santé de l’API.

## 8. Lancement et état d’exploitation

### Avec la pile Docker Compose

Depuis la racine du dépôt, avec Docker Desktop démarré :

```powershell
docker compose up --build -d
docker compose ps
```

- Frontend : `http://localhost:3000`
- API Gateway : `http://localhost:8085`
- Keycloak : `http://localhost:8090`

Pour suivre les journaux : `docker compose logs -f frontend api-gateway`.
Arrêter sans supprimer les volumes avec `docker compose down`.

### Développement Vite sur Windows

La Gateway, Keycloak et les services backend doivent déjà être démarrés
(habituellement via Compose). Dans un terminal PowerShell :

```powershell
Set-Location C:\Users\Lenovo\Desktop\Recruithub\frontend
Copy-Item .env.example .env.local
npm ci
npm run dev
```

Le port 3000 est strictement requis pour correspondre aux origines de
développement configurées pour la SPA. Pendant l’installation locale,
Windows a déjà renvoyé `EPERM` lors du remplacement de binaires natifs Rollup
et esbuild parce qu’ils étaient verrouillés. Si cela se reproduit, arrêter le
serveur Vite lié au projet (Ctrl+C), puis refaire `npm ci`. Ne pas terminer des
processus Node d’autres applications. En cas de verrou persistant, utiliser le
build Docker Compose ci-dessus.

### Validation connue

Le build TypeScript/Vite et le lint ESLint ont été exécutés avec succès en
Node 22. Le build TypeScript/Vite et le lint ESLint passent également après
l'installation lockfile-preserving via `npm ci`. Les vues candidat et recruteur
ont été contrôlées dans le navigateur. Le dernier run E2E complet n'a pas encore
été confirmé après les corrections d'assertions; les tests document/entretien
restent à ajouter.
