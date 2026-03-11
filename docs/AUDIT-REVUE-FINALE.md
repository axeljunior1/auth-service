# Audit revue finale — auth-service

Revue structurée en 5 parties, réalisée comme un lead engineer exigeant.

---

## 1. Architecture

### Ce qui est correct
- Séparation en couches (domain, application, infrastructure, security, api) respectée.
- Ports et adapters : domain définit les ports, infrastructure les implémente.
- Use cases dans application (interfaces) et infrastructure (implémentations).
- Pas de dépendance du domain vers le framework.
- Constantes centralisées (ApiPaths, PermissionNames).
- Value objects immuables (UserId, TokenId, Username, etc.).

### Ce qui manque
- Pas de module/package explicite pour les « shared kernel » (ErrorResponse utilisé par api et security).
- ~~Job de nettoyage des refresh tokens~~ → RefreshTokenCleanupJob ajouté.

### Incohérences ou fragilités
- Aucune majeure.

### Corrections à faire
- (Optionnel) Ajouter un `@Scheduled` pour le nettoyage des refresh tokens.

---

## 2. Fonctionnel

### Ce qui est correct
- Login : vérification identifiants, compte actif, non verrouillé ; émission access + refresh ; mise à jour lastLoginAt, failedLoginAttempts.
- Génération access token : claims sub, username, permissions, iat, exp.
- Génération refresh token : claims sub, tokenId, iat, exp.
- Refresh : validation, révocation de l’ancien, émission nouveau couple, persistance par digest.
- Rotation : un refresh token utilisable une seule fois.
- Révocation : par digest ; idempotent (token vide → 200).
- Logout : alias de revoke.
- Gestion utilisateurs : création, lecture, mise à jour, liste paginée ; validation (username, email, rôles).
- Permissions/scopes : user:read, user:write, user:delete ; @PreAuthorize sur les endpoints.

### Ce qui manque
- Pas de flux « mot de passe oublié ».
- Pas de réinitialisation de failedLoginAttempts / lockedUntil après délai (déverrouillage automatique).
- UpdateUserRequest ne permet pas de modifier lockedUntil (déverrouillage manuel par admin).

### Incohérences ou fragilités
- Aucune majeure.

### Corrections à faire
- (Évolution) Ajouter lockedUntil dans UpdateUserRequest pour permettre le déverrouillage manuel par admin.

---

## 3. Sécurité

### Ce qui est correct
- Mots de passe : BCrypt, facteur borné 10–12.
- JWT HMAC HS256, secret 32 bytes min.
- Secret externalisé (JWT_SECRET) ; validation prod (JwtSecretProdValidator).
- Expiration : access court, refresh long ; vérification exp + expires_at en base.
- Validation : signature, expiration, claims.
- Révocation : digest, revokeAllForUser en cas de réutilisation.
- Surface : whitelist explicite des routes publiques.
- Erreurs : messages génériques (Invalid credentials, etc.).
- Logs : pas de mot de passe ni token ; fallback exception sans e.getMessage().
- UserMapper : pas de password ni failedLoginAttempts dans les réponses.

### Ce qui manque
- Rate limiting (non implémenté, documenté comme hors périmètre).

### Incohérences ou fragilités
- **Format des erreurs 401/403** : JwtAuthenticationFilter, JwtAuthenticationEntryPoint, JwtAccessDeniedHandler renvoient `{error, message}` alors que GlobalExceptionHandler utilise ErrorResponse (status, error, message, timestamp). Incohérence pour les clients.
- **AuthController.me()** : retour 401 avec body vide quand userId=null (défensif) ; incohérent avec le format ErrorResponse.
- **GlobalExceptionHandler.handleAuthService** : log de `e.getMessage()` peut potentiellement fuiter des informations internes.

### Corrections à faire (priorité haute)
1. Unifier le format des erreurs 401/403 : utiliser ErrorResponse dans le filtre, l’entry point et l’access denied handler.
2. AuthController.me() : retourner ErrorResponse au lieu d’un body vide.
3. handleAuthService : ne pas logger e.getMessage(), utiliser un message générique.

---

## 4. Qualité logicielle

### Ce qui est correct
- Noms clairs (LoginUseCase, RefreshTokenUseCase, etc.).
- Exceptions métier dédiées avec hiérarchie.
- GlobalExceptionHandler : mapping exhaustif par type d’exception.
- Configuration externalisée (application.yml, variables d’environnement).
- Pas de duplication majeure (TokenDigestUtil, UserMapper).
- Couplage faible via les ports.

### Ce qui manque
- Quelques tests unitaires sur les DTO (validation Bean Validation).
- Pas de @NonNull / null-safety explicite partout.

### Incohérences ou fragilités
- Duplication de la logique d’agrégation des permissions (LoginUseCaseImpl, RefreshTokenUseCaseImpl, UserMapper) ; acceptable mais pourrait être factorisée.
- AuthController.me() : vérification `userId == null` redondante avec la config (authenticated() empêche d’atteindre le controller sans auth) ; mais défensif, à conserver.

### Corrections à faire
- (Optionnel) Factoriser UserMapper.aggregatePermissions dans un utilitaire partagé si la duplication augmente.

---

## 5. Exploitabilité

### Ce qui est correct
- README complet avec instructions, config, flux, exemples.
- Documentation détaillée (API-ENDPOINTS, SECURITE-PRODUCTION, JWT, REFRESH-TOKENS, AUTORISATION-PERMISSIONS, etc.).
- Migrations Flyway (V1–V6) versionnées.
- Tests unitaires et d’intégration ; document TESTS-COUVERTURE.
- Configuration par profil (dev, prod, test).
- Variables d’environnement documentées.

### Ce qui manque
- Pas de Dockerfile ou docker-compose pour le service seul.
- Pas de script de démarrage (start.sh) ou exemple .env.
- OpenAPI/Swagger non généré.

### Incohérences ou fragilités
- Aucune majeure.

### Corrections à faire
- (Optionnel) Ajouter un Dockerfile et un exemple .env pour faciliter le déploiement.

---

## Synthèse des corrections par priorité

### Priorité 1 (critique) — APPLIQUÉ
1. ✅ Unifier le format des erreurs 401/403 (filtre, entry point, access denied) avec ErrorResponse.
2. AuthController.me() : retourner ErrorResponse au lieu d’un body vide.
3. ✅ GlobalExceptionHandler.handleAuthService et handleUnsupported : ne pas logger e.getMessage().

### Priorité 2 (important) — APPLIQUÉ
4. ✅ UpdateUserRequest : ajouter lockedUntil pour déverrouillage manuel.
5. ✅ Job @Scheduled pour nettoyage des refresh tokens (RefreshTokenCleanupJob, désactivé en test).

### Priorité 3 (optionnel)
6. Dockerfile + exemple .env.
7. Factorisation de l’agrégation des permissions.
