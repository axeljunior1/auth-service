# Couverture des tests — auth-service

Ce document décrit ce qui est couvert par les tests, ce qui ne l’est pas encore, et les zones à risque restantes.

---

## 1. Ce qui est couvert

### 1.1 Tests unitaires — services et utilitaires

| Composant | Fichier | Scénarios |
|-----------|---------|-----------|
| **TokenDigestUtil** | `TokenDigestUtilTest` | Digest SHA-256 déterministe ; 64 caractères hex ; entrées différentes → digest différents ; `null` / chaîne vide → `IllegalArgumentException`. |
| **JwtTokenService** | `JwtTokenServiceTest` | Génération et validation access/refresh ; claims corrects (userId, username, permissions / tokenId) ; mauvaise signature → `Optional.empty()` ; token tamponné → empty ; access token passé à `validateRefreshToken` → empty ; secret &lt; 32 octets → `IllegalStateException` au démarrage. |
| **LoginUseCaseImpl** | `LoginUseCaseImplTest` | Succès (tokens + sauvegarde refresh par digest) ; utilisateur inconnu → `InvalidCredentialsException` ; mauvais mot de passe → `InvalidCredentialsException` ; compte désactivé → `UserDisabledException` ; compte verrouillé → `AccountLockedException`. |
| **RefreshTokenUseCaseImpl** | `RefreshTokenUseCaseImplTest` | Succès + rotation (nouveau couple, ancien révoqué) ; token invalide (validation JWT) → `InvalidTokenException` ; token absent du store → `TokenRevokedException` ; token déjà révoqué (réutilisation) → `revokeAllForUser` appelé + `TokenRevokedException` ; token expiré (expires_at) → `TokenExpiredException` ; utilisateur désactivé → `TokenRevokedException`. |
| **RevokeTokenUseCaseImpl** | `RevokeTokenUseCaseImplTest` | Token fourni → appel à `revokeByTokenDigest` + message ; `refreshToken` null ou vide → succès sans appel repository (idempotence). |

### 1.2 Tests d’intégration — API

| Fichier | Endpoints / flux | Scénarios |
|---------|------------------|-----------|
| **AuthApiIntegrationTest** | POST /api/auth/login | Succès (200, accessToken, refreshToken, expiresIn, tokenType) ; mauvais mot de passe (401) ; utilisateur inconnu (401) ; validation (400). |
| | GET /api/auth/me | Avec token valide (200, profil) ; sans token (401) ; token invalide (401). |
| | POST /api/auth/refresh | Token valide → nouveaux tokens ; réutilisation de l’ancien refresh → 401 ; token invalide → 401 ; refreshToken vide → 400. |
| | POST /api/auth/revoke, /logout | Révocation avec token (200) ; logout sans body (200). |
| | Flux complet | Login → me → refresh → revoke enchaînés avec succès. |
| **UserApiIntegrationTest** | GET /api/users | Sans auth (401) ; avec permission user:read (200, content, totalElements). |
| | GET /api/users/{id} | Sans auth (401) ; avec auth et permission (200) ; id inconnu (404). |
| | PUT /api/users/{id} | Avec rôle USER uniquement (user:read) → 403 ; avec rôle ADMIN (user:write) → 200. |
| | POST /api/users | Création valide (201, pas de mot de passe dans la réponse) ; username déjà existant (409). |
| | Login compte désactivé | Création user → désactivation par admin (PUT enabled=false) → login du user désactivé (403). |

### 1.3 Règles de sécurité couvertes par les tests

- **Rotation refresh** : un refresh token utilisé une fois ne peut plus servir (test de réutilisation → 401).
- **Révocation** : revoke/logout retournent 200 ; comportement idempotent (token vide/null).
- **Permissions** : accès sans token → 401 ; avec token mais sans la permission (ex. user:write) → 403.
- **Compte désactivé** : après désactivation, login → 403.
- **Messages d’erreur** : pas de fuite (ex. 401 avec message générique pour mauvais identifiants).

---

## 2. Ce qui n’est pas encore couvert

- **Expiration réelle des tokens** : pas de test qui attend l’expiration (sleep) puis appelle /me ou /refresh. L’expiration est gérée par la librairie JWT et par la vérification `expires_at` en base ; les tests unitaires couvrent le rejet de token invalide/expiré côté use case (RefreshTokenUseCaseImplTest, token expiré en base).
- **Compte verrouillé (lockedUntil)** : le cas « login avec compte verrouillé » est testé en unitaire (LoginUseCaseImplTest) ; pas de test d’intégration qui verrouille un compte (nécessiterait un endpoint ou une donnée de test pour poser `locked_until`).
- **GlobalExceptionHandler** : pas de tests dédiés pour chaque type d’exception (InvalidCredentials, TokenExpired, etc.) et le format exact de `ErrorResponse` (status, error, message, details). Les tests d’intégration vérifient le code HTTP et parfois un champ (ex. `$.error`).
- **Validation des DTO** : pas de tests unitaires sur les contraintes Bean Validation (CreateUserRequest, UpdateUserRequest, LoginRequest, RefreshRequest) ; partiellement couvert par les tests d’API (400 sur login sans password, 400 sur refreshToken vide).
- **CORS et headers de sécurité** : pas de test qui vérifie la présence de `X-Content-Type-Options`, `X-Frame-Options` ou les en-têtes CORS sur une requête OPTIONS.
- **JwtSecretProdValidator** : pas de test qui active le profil `prod` avec le secret par défaut et vérifie que le démarrage échoue.
- **Nettoyage des refresh tokens** (job/scheduled) : s’il existe un job qui supprime les tokens expirés/révoqués, il n’est pas testé ici.
- **CreateUserUseCase / UpdateUserUseCase / GetUserByIdUseCase / ListUsersUseCase** : pas de tests unitaires dédiés ; couverts indirectement par les tests d’intégration des endpoints users.

---

## 3. Zones à risque restantes

| Zone | Risque | Recommandation |
|------|--------|----------------|
| **Expiration JWT en conditions réelles** | L’expiration est déléguée à JJWT ; un réglage incorrect (ex. validité 0 ou très grande) pourrait passer inaperçu. | Vérifier en revue la config (application.yml / prod) ; éventuellement test d’intégration avec validité très courte (1 s) + sleep pour /me. |
| **Verrouillage de compte (lockedUntil)** | La logique est testée en unitaire ; en intégration, aucun scénario ne pose `locked_until`. | Ajouter un script SQL de test ou un endpoint de test (profil test uniquement) pour verrouiller un user, puis tester login → 403. |
| **Réutilisation refresh (revokeAllForUser)** | Comportement testé en unitaire et en intégration (réutilisation → 401). | Considérer un test qui vérifie qu’un *autre* refresh token du même user est aussi invalidé après réutilisation. |
| **Rate limiting / brute-force** | Non implémenté dans le service. | Déjà documenté dans SECURITE-PRODUCTION.md ; à traiter en amont (reverse proxy, API gateway). |
| **Données sensibles dans les réponses** | Les tests vérifient l’absence de `password` dans la réponse de création user. | Vérifier manuellement ou par test qu’aucun champ sensible (hash, token brut) n’apparaît dans les réponses ou logs. |
| **Concurrence** : double refresh avec le même token | Deux requêtes refresh simultanées avec le même token pourraient toutes deux passer avant révocation. | Risque connu ; mitigation par révélation en base et, si besoin, verrou pessimiste ou unique constraint. Pas de test de concurrence actuellement. |

---

## 4. Lancer les tests

```bash
mvn test
```

Avec le profil `test` : H2 en mémoire, JWT avec secret de test (pas de validation « prod »). Les tests d’intégration utilisent une base vide au démarrage ; les utilisateurs sont créés via POST /api/users dans chaque test.

---

## 5. Résumé

- **Couvert** : logique JWT (génération, validation, signature, rejet) ; digest des refresh tokens ; login (succès, mauvais mot de passe, compte désactivé, compte verrouillé en unitaire) ; rotation et révocation (succès, réutilisation, token expiré/révoqué) ; endpoints auth et users (codes HTTP, permissions, compte désactivé en intégration).
- **Non couvert** : expiration réelle avec délai ; verrouillage en intégration ; CORS/headers ; validator prod ; job de nettoyage ; tests unitaires exhaustifs des DTO et du GlobalExceptionHandler.
- **Risques restants** : réglage des durées JWT ; scénario locked en intégration ; concurrence sur le refresh ; rate limiting (hors périmètre du service).
