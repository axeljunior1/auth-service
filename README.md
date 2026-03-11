# auth-service

Microservice d’authentification centralisé : JWT (access + refresh), rotation et révocation des refresh tokens, autorisation par permissions (scopes). API REST stateless, prête pour une intégration front ou d’autres microservices.

---

## Description du microservice

**auth-service** assure :

- **Authentification** : login par username/mot de passe, émission d’un access token (courte durée) et d’un refresh token (longue durée).
- **Renouvellement** : échange d’un refresh token valide contre un nouveau couple access/refresh (rotation ; un refresh token n’est utilisable qu’une fois).
- **Révocation** : logout ou révocation ciblée d’un refresh token ; détection de réutilisation (token déjà consommé) avec révocation de tous les refresh tokens de l’utilisateur.
- **Autorisation** : contrôle d’accès par **permissions** (scopes) portées dans l’access token (ex. `user:read`, `user:write`), sécurisation des endpoints via `@PreAuthorize`.
- **Gestion utilisateurs** : création (inscription), lecture, mise à jour, liste paginée ; verrouillage de compte après échecs de connexion, désactivation de compte.

Le service ne gère pas de session serveur : tout l’état d’authentification est porté par les JWT et la table des refresh tokens (digests uniquement).

---

## Stack technique

| Composant | Technologie |
|-----------|-------------|
| Langage | Java 17 |
| Framework | Spring Boot 3.2 |
| Sécurité | Spring Security 6, JWT (JJWT 0.12, HMAC HS256) |
| Persistance | Spring Data JPA, H2 (dev) / PostgreSQL-compatible (prod) |
| Migrations | Flyway |
| Validation | Bean Validation (Jakarta) |
| Build | Maven 3.8+ |

---

## Architecture retenue

Organisation en couches par package :

| Package | Rôle |
|---------|------|
| **domain** | Entités, value objects, ports (interfaces) : `TokenProvider`, `PasswordEncoderPort`, repositories métier. |
| **application** | DTO (request/response), exceptions métier, interfaces des use cases (Login, Refresh, Revoke, CRUD utilisateurs). |
| **infrastructure** | Implémentations : JPA, `JwtTokenService`, BCrypt, use cases, config (`JwtProperties`, `JwtSecretProdValidator`). |
| **security** | Filtre JWT, `SecurityConfig`, entry point 401, access denied 403. |
| **api** | Contrôleurs REST, `GlobalExceptionHandler`, constantes (`ApiPaths`). |

- Les **use cases** orchestrent domaine et infrastructure via les ports ; les contrôleurs appellent les use cases et renvoient des DTO.
- **Autorisation** : permissions en BDD → chargées à chaque login/refresh → claim `permissions` dans l’access token → `GrantedAuthority` dans le contexte Spring → `@PreAuthorize("hasAuthority('user:read')")` sur les endpoints.

---

## Instructions de lancement

### Prérequis

- Java 17+
- Maven 3.8+

### Démarrage (profil dev, H2 en mémoire)

```bash
mvn spring-boot:run
```

Ou avec le profil dev explicite :

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

- **Port** : 8080 (ou `SERVER_PORT`).
- **Base** : H2 en mémoire, schéma créé par Flyway (`src/main/resources/db/migration/`).
- En dev, le secret JWT par défaut est accepté (voir section Configuration).

### Démarrage avec PostgreSQL

Définir les variables (ou équivalent dans `application.yml`) :

- `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/authdb`
- `SPRING_DATASOURCE_USERNAME=...`
- `SPRING_DATASOURCE_PASSWORD=...`
- `SPRING_DATASOURCE_DRIVER=org.postgresql.Driver`

Ajouter la dépendance `postgresql` si nécessaire. Le schéma est appliqué par Flyway.

### Tests

```bash
mvn test
```

---

## Variables de configuration

| Variable | Description | Défaut (dev) |
|----------|-------------|--------------|
| **JWT_SECRET** | Secret HMAC pour signer/vérifier les JWT. Min. 32 octets. | Valeur par défaut (refusée en profil `prod`) |
| **JWT_ACCESS_VALIDITY** | Durée de vie de l’access token (secondes). | 900 (15 min) |
| **JWT_REFRESH_VALIDITY** | Durée de vie du refresh token (secondes). | 604800 (7 jours) |
| **BCRYPT_STRENGTH** | Facteur de coût BCrypt (10–12). | 10 |
| **CORS_ALLOWED_ORIGINS** | Origines CORS autorisées (virgule séparée). Vide = aucune. | (vide) |
| **REFRESH_TOKEN_RETENTION_DAYS** | Rétention des refresh tokens expirés/révoqués pour nettoyage (jours). | 7 |
| **SERVER_PORT** | Port HTTP du serveur. | 8080 |
| **SPRING_DATASOURCE_URL** | URL JDBC. | H2 mem (dev) |
| **SPRING_DATASOURCE_USERNAME** / **PASSWORD** | Identifiants BDD. | sa / (vide) pour H2 |

Propriétés Spring Boot correspondantes : `app.jwt.secret`, `app.jwt.access-token-validity-seconds`, `app.jwt.refresh-token-validity-seconds`, `app.security.bcrypt-strength`, `app.cors.allowed-origins`, `app.refresh-token.cleanup-retention-days`. Voir `src/main/resources/application.yml`.

---

## Flux d’authentification

1. **Login**  
   Client envoie `POST /api/auth/login` avec `username` et `password`.  
   Le serveur vérifie identifiants, compte actif et non verrouillé, puis renvoie `accessToken`, `refreshToken`, `expiresIn`, `tokenType`. Un nouvel enregistrement refresh token (digest SHA-256) est créé en base.

2. **Appels API protégés**  
   Client envoie l’access token dans le header : `Authorization: Bearer <accessToken>`.

3. **Renouvellement (rotation)**  
   Quand l’access token expire, le client envoie `POST /api/auth/refresh` avec le **refresh token**.  
   Le serveur valide le refresh token (signature, expiration, non révoqué), révoque cet ancien refresh token, émet un **nouveau** couple access + refresh et le renvoie. Le client remplace ses tokens. Un refresh token n’est utilisable qu’une fois.

4. **Logout**  
   Client envoie `POST /api/auth/revoke` ou `POST /api/auth/logout` avec le refresh token (optionnel). Le serveur marque le token comme révoqué (par digest) et répond 200. Idempotent.

5. **Réutilisation d’un refresh token (replay)**  
   Si un token déjà utilisé est renvoyé, le serveur considère une possible compromission et révoque **tous** les refresh tokens de l’utilisateur, puis répond 401. Le client doit se reconnecter (login).

---

## Description des endpoints

Base URL : `/api` (ex. `http://localhost:8080/api`).  
Réponses d’erreur : format commun `ErrorResponse` (voir exemples ci‑dessous).

### Auth

| Méthode | Chemin | Accès | Description |
|---------|--------|--------|-------------|
| POST | /api/auth/login | Public | Connexion : body `username`, `password` → access + refresh tokens. |
| POST | /api/auth/refresh | Public | Rotation : body `refreshToken` → nouveau couple de tokens. |
| POST | /api/auth/revoke | Public | Révocation du refresh token (body `refreshToken` optionnel). |
| POST | /api/auth/logout | Public | Alias de revoke (même comportement). |
| GET | /api/auth/me | Authentifié | Profil de l’utilisateur connecté (pas de permission spécifique). |

### Users

| Méthode | Chemin | Accès | Description |
|---------|--------|--------|-------------|
| POST | /api/users | Public | Création d’utilisateur (inscription). |
| GET | /api/users/{id} | Authentifié + `user:read` | Détail d’un utilisateur. |
| PUT | /api/users/{id} | Authentifié + `user:write` | Mise à jour partielle (email, enabled, roles). |
| GET | /api/users | Authentifié + `user:read` | Liste paginée (query `page`, `size`). |

---

## Stratégie JWT

- **Algorithme** : HMAC HS256. Secret configurable (`JWT_SECRET`), longueur minimale 32 octets (vérifiée au démarrage).
- **Access token** (courte durée, ex. 15 min) :
  - Claims : `sub` (userId UUID), `username`, `permissions` (liste de scopes), `iat`, `exp`.
  - Utilisé pour l’autorisation : le filtre JWT remplit le contexte Spring avec les `permissions` en `GrantedAuthority` ; les endpoints utilisent `@PreAuthorize("hasAuthority('user:read')")` etc.
- **Refresh token** (longue durée, ex. 7 jours) :
  - Claims : `sub`, `tokenId` (UUID lié à la ligne en base), `iat`, `exp`.
  - Ne contient pas de permissions ; sert uniquement à obtenir un nouveau couple de tokens.
- **Sécurité** : pas de mot de passe ni d’email dans les JWT ; secret externalisé ; en profil `prod`, démarrage refusé si le secret est encore la valeur par défaut.

---

## Stratégie refresh token

- **Stockage** : en base, uniquement le **digest** (SHA-256 hex) du refresh token, jamais le token en clair.
- **Rotation** : à chaque appel à `/refresh`, l’ancien refresh token est révoqué et un nouveau est émis (nouveau tokenId). Un refresh token n’est valable qu’une seule utilisation.
- **Révocation** : via `/revoke` ou `/logout` (marquage par digest) ; idempotent. En cas de **réutilisation** d’un token déjà consommé, tous les refresh tokens de l’utilisateur sont révoqués et la réponse est 401 (détection de compromission).
- **Expiration** : vérifiée côté JWT et côté BDD (`expires_at`). Utilisateur désactivé → 401 au refresh.

---

## Stratégie permissions / scopes

- **Modèle** : permissions de type `resource:action` (ex. `user:read`, `user:write`, `user:delete`). Les **rôles** (USER, ADMIN, etc.) sont des regroupements de permissions en BDD ; l’autorisation côté API repose uniquement sur les **permissions**.
- **Source de vérité** : tables `permissions`, `roles`, `role_permissions`, `user_roles`. À chaque login et à chaque refresh, les permissions effectives (union des permissions des rôles de l’utilisateur) sont relues et injectées dans le JWT.
- **Contrôle d’accès** : `@PreAuthorize("hasAuthority('user:read')")` (ou `hasAnyAuthority(...)`) sur les endpoints. Constantes dans `PermissionNames` pour éviter les chaînes en dur.
- Les changements de droits sont pris en compte au prochain login ou refresh (durée courte de l’access token limite la fenêtre d’ancienne autorisation).

---

## Points de sécurité importants

- **Mots de passe** : hash BCrypt (facteur 10–12), jamais en clair ni dans les réponses/logs.
- **Spring Security** : session stateless, CSRF désactivé (API Bearer), whitelist explicite des routes publiques (login, refresh, revoke, logout, POST /api/users).
- **Headers** : `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`.
- **CORS** : configuré via `CORS_ALLOWED_ORIGINS` ; pas d’origine `*` en production.
- **Secrets** : JWT et CORS externalisés ; en profil `prod`, secret JWT par défaut interdit (`JwtSecretProdValidator`).
- **Tokens** : access court, refresh long ; validation signature + expiration ; refresh révocable et à usage unique ; réutilisation → révocation globale.
- **Logs** : pas de mot de passe, token ni message d’exception brute dans les logs ; message générique pour les erreurs inattendues.
- **Erreurs d’auth** : réponses 401/403 homogènes, messages génériques (pas d’énumération d’utilisateurs).
- **Limite** : pas de rate limiting dans le service ; à mettre en place en amont (reverse proxy, API gateway) si besoin.

Détails : `docs/SECURITE-PRODUCTION.md`.

---

## Exemples de requêtes / réponses

### POST /api/auth/login

**Requête :**

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "alice",
  "password": "secret123"
}
```

**Réponse 200 :**

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresIn": 900,
  "tokenType": "Bearer"
}
```

**Réponse 401 (identifiants invalides) :**

```json
{
  "status": 401,
  "error": "Unauthorized",
  "message": "Invalid credentials",
  "timestamp": "2025-03-10T12:00:00Z"
}
```

---

### POST /api/auth/refresh

**Requête :**

```http
POST /api/auth/refresh
Content-Type: application/json

{
  "refreshToken": "eyJhbGciOiJIUzI1NiJ9..."
}
```

**Réponse 200 :** même schéma que login (nouveaux `accessToken`, `refreshToken`, `expiresIn`, `tokenType`).

---

### GET /api/auth/me

**Requête :**

```http
GET /api/auth/me
Authorization: Bearer <accessToken>
```

**Réponse 200 :**

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440000",
  "username": "alice",
  "email": "alice@example.com",
  "enabled": true,
  "roles": ["USER"],
  "permissions": ["user:read"],
  "createdAt": "2025-03-01T10:00:00Z",
  "updatedAt": "2025-03-10T11:00:00Z",
  "lastLoginAt": "2025-03-10T12:00:00Z",
  "lockedUntil": null
}
```

---

### POST /api/users (création)

**Requête :**

```http
POST /api/users
Content-Type: application/json

{
  "username": "bob",
  "password": "password8chars",
  "email": "bob@example.com",
  "roles": ["USER"]
}
```

**Réponse 201 :** objet utilisateur (même schéma que GET /api/users/{id}), sans mot de passe.

---

### Format des erreurs (validation)

**Réponse 400 (validation) :**

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": [
    { "field": "username", "message": "username must not be blank" },
    { "field": "password", "message": "password must be at least 8 characters" }
  ],
  "timestamp": "2025-03-10T12:00:00Z"
}
```

---

## Limites connues et pistes d’évolution

- **Rate limiting** : non implémenté ; à ajouter en amont (reverse proxy, API gateway) pour limiter les tentatives de login ou les abus.
- **Récupération de mot de passe** : pas de flux « mot de passe oublié » ; à ajouter (email, token temporaire, etc.) si besoin.
- **Double facteur (2FA)** : non prévu ; possible en étendant le flux login (TOTP, SMS, etc.).
- **Audit** : pas de table d’audit dédiée ; les champs `lastLoginAt`, `failedLoginAttempts`, `lockedUntil`, `revoked_at` sur refresh tokens donnent un minimum de traçabilité.
- **Multi‑tenant / séparation par contexte** : non prévu ; le modèle utilisateur/rôles/permissions est unique par instance.
- **JWT** : HMAC HS256 ; pour une fédération multi‑services, passage à RS256 (ou équivalent) avec clés publiques/privées serait une évolution naturelle.
- **Documentation API** : pas de OpenAPI/Swagger généré ; les exemples et `docs/API-ENDPOINTS.md` servent de référence. Ajout de springdoc-openapi possible.

---

## Structure du projet

```
src/main/java/com/authservice/
├── api/           # Contrôleurs, GlobalExceptionHandler, ErrorResponse, ApiPaths
├── application/   # DTO, exceptions, interfaces use cases, PermissionNames
├── domain/        # Entités, value objects, ports
├── infrastructure/# JPA, JwtTokenService, BCrypt, use cases, JwtProperties
└── security/      # JwtAuthenticationFilter, SecurityConfig, entry point, access denied

src/main/resources/
├── application.yml
├── application-dev.yml
├── application-prod.yml
└── db/migration/  # V1–V6 Flyway

docs/              # API-ENDPOINTS, SECURITE-PRODUCTION, JWT, REFRESH-TOKENS, AUTORISATION-PERMISSIONS, etc.
```

---

## Documentation détaillée

| Document | Contenu |
|----------|---------|
| `docs/API-ENDPOINTS.md` | Spécification détaillée des endpoints et réponses. |
| `docs/SECURITE-PRODUCTION.md` | Checklist sécurité, problèmes évités, déploiement production. |
| `docs/JWT-CLAIMS-ET-SECURITE.md` | Claims JWT, configuration, choix de sécurité. |
| `docs/REFRESH-TOKENS-FLUX-ET-SECURITE.md` | Modèle, flux de rotation et révocation, règles de sécurité. |
| `docs/AUTORISATION-PERMISSIONS.md` | Permissions, rôles, `@PreAuthorize`, évolution. |
| `docs/GESTION-UTILISATEURS.md` | Création, mise à jour, liste, validation, verrouillage. |
