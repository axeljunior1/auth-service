# Refresh tokens : modèle, flux et règles de sécurité

## 1. Modèle de données du refresh token

### 1.1 Table `refresh_tokens`

| Colonne        | Type      | Contrainte | Rôle |
|----------------|-----------|------------|------|
| `id`           | UUID      | PK         | Identifiant du token (claim `tokenId` dans le JWT refresh). |
| `token_digest` | VARCHAR(64) | NOT NULL UNIQUE | SHA-256 hex du token. **Jamais le token en clair.** |
| `user_id`      | UUID      | NOT NULL, FK → users | Propriétaire du token. |
| `expires_at`   | TIMESTAMP | NOT NULL   | Date d’expiration. |
| `revoked`      | BOOLEAN   | NOT NULL DEFAULT false | Révocation explicite (rotation, logout, compromission). |
| `revoked_at`   | TIMESTAMP | NULL       | Date de révocation (audit). |
| `created_at`   | TIMESTAMP | NOT NULL   | Date de création (audit). |

**Contraintes d’intégrité :** `ON DELETE CASCADE` sur `user_id` (suppression utilisateur → suppression de ses tokens). Index sur `token_digest` (recherche à la rotation/revoke), `user_id` (revoke global), `expires_at` (nettoyage).

### 1.2 Stockage sécurisé

- Seul le **digest** (SHA-256 en hex) du refresh token est persisté.
- En cas de fuite de la base, les tokens ne peuvent pas être reconstitués ni réutilisés.
- Le token en clair n’existe que côté client et dans la réponse HTTP (login / refresh) ; il n’est jamais loggé ni stocké côté serveur.

### 1.3 Lien avec l’utilisateur

- Chaque refresh token est rattaché à un utilisateur (`user_id`).
- À la rotation, on charge l’utilisateur pour recalculer rôles/permissions et émettre un nouvel access token.
- En cas de détection de réutilisation, on révoque **tous** les refresh tokens de cet utilisateur (`revokeAllForUser`).

---

## 2. Règles de sécurité explicites

1. **Un refresh token n’est utilisable qu’une seule fois.** Après utilisation (appel à `/refresh`), il est révoqué et remplacé par un nouveau.
2. **L’ancien token est révoqué avant l’émission du nouveau.** Ordre : valider → révoquer l’ancien → créer et persister le nouveau → répondre. En cas d’erreur après révocation, le client doit se ré-authentifier (login).
3. **Réutilisation = compromission possible.** Si un token déjà révoqué est présenté (replay), on considère une réutilisation suspecte : révocation de **tous** les refresh tokens de l’utilisateur, puis 401. Le client doit se reconnecter.
4. **Logout = révocation par digest.** Le client envoie le refresh token à `/revoke` ou `/logout` ; le serveur calcule le digest et marque la ligne `revoked = true`, `revoked_at = now`. Idempotent (token déjà révoqué ou inconnu → 200).
5. **Pas de token en clair en base.** Uniquement `token_digest` pour recherche et révocation.
6. **Expiration vérifiée.** Un token expiré (`expires_at < now`) est rejeté (401) même si la signature JWT est valide.
7. **Utilisateur désactivé.** Si l’utilisateur est `enabled = false` au moment du refresh, réponse 401 (token révoqué).

---

## 3. Flux complet : login → access token + refresh token

1. Le client envoie **POST /api/auth/login** avec `username` et `password`.
2. Le serveur :
   - charge l’utilisateur par username ;
   - vérifie compte actif (`enabled`) et non verrouillé (`locked_until`) ;
   - vérifie le mot de passe (BCrypt) ;
   - met à jour `last_login_at` et remet `failed_login_attempts` à 0 ;
   - génère un **access token** (courte durée) et un **refresh token** (longue durée) ;
   - calcule le digest SHA-256 du refresh token ;
   - persiste une ligne dans `refresh_tokens` : `id` = tokenId du JWT, `token_digest`, `user_id`, `expires_at`, `revoked = false`, `created_at` ;
   - retourne les deux tokens dans la réponse (JSON).
3. Le client stocke l’access token (mémoire/session) et le refresh token (stockage plus durable, ex. cookie httpOnly ou stockage sécurisé) et utilise l’access token pour les appels API.

---

## 4. Flux refresh (rotation)

1. Le client envoie **POST /api/auth/refresh** avec le **refresh token** (body : `refreshToken`).
2. Le serveur :
   - valide le JWT refresh (signature HMAC, expiration) ; si invalide → 401 ;
   - calcule le digest du token ;
   - cherche une ligne dans `refresh_tokens` par `token_digest` ; si absente → 401 (token révoqué ou inconnu) ;
   - si la ligne existe mais `revoked = true` → **détection de réutilisation** : appelle `revokeAllForUser(userId)`, puis 401 ;
   - si `expires_at < now` → 401 ;
   - révoque **cette** ligne : `revoked = true`, `revoked_at = now` ;
   - charge l’utilisateur (vérifie `enabled`) ;
   - génère un **nouveau** access token et un **nouveau** refresh token (nouveau tokenId) ;
   - persiste le **nouveau** refresh token (nouvelle ligne, digest du nouveau token) ;
   - retourne le nouveau couple dans la réponse.
3. Le client remplace l’ancien access token et l’ancien refresh token par les nouveaux. L’ancien refresh token ne doit plus jamais être renvoyé.

---

## 5. Flux logout / révocation

1. Le client envoie **POST /api/auth/revoke** ou **POST /api/auth/logout** avec le **refresh token** (body : `refreshToken`).
2. Le serveur :
   - calcule le digest du token ;
   - met à jour la ligne correspondante : `revoked = true`, `revoked_at = now` (si aucune ligne ne correspond, ne fait rien) ;
   - retourne 200 avec un message du type "Token revoked".
3. Le client supprime localement l’access token et le refresh token. Les prochains appels avec l’ancien access token seront 401 (expiration ou non envoyé) ; une tentative de refresh avec l’ancien refresh token sera 401 (révoqué).

---

## 6. Protections contre les abus les plus probables

| Risque | Protection |
|--------|------------|
| **Réutilisation d’un refresh token (replay)** | Chaque token n’est valide qu’une fois. Après un refresh réussi, l’ancien est révoqué. Si un acteur présente un token déjà révoqué, on considère une réutilisation : révocation de tous les tokens de l’utilisateur + 401. |
| **Vol du refresh token** | Fenêtre limitée : après le premier refresh légitime, le token volé est révoqué. Si le voleur utilise le token avant le propriétaire, le propriétaire verra son prochain refresh échouer (token déjà révoqué) et sera déconnecté ; `revokeAllForUser` invalide aussi les autres sessions. |
| **Token expiré** | Vérification `expires_at` en base en plus de l’expiration du JWT. Rejet 401 si expiré. |
| **Utilisateur désactivé** | Au refresh, si `user.enabled = false`, réponse 401 (comportement identique à un token révoqué). |
| **Fuite de la base de données** | Seuls les digest sont stockés ; impossible de dériver le token en clair pour s’en servir. |
| **Logout sans token** | Révocation idempotente : body vide ou token inconnu → 200 sans erreur, pas d’information divulguée. |
| **Tentative de refresh avec access token** | Le JWT refresh ne contient pas le claim `permissions` ; la validation attend `tokenId` et `sub`. Un access token sera rejeté (claim manquant ou type différent). |

---

## 7. Service métier et endpoints

- **RefreshTokenUseCase** (rotation) : validation, révocation de l’ancien, émission et persistance du nouveau couple, détection de réutilisation avec `revokeAllForUser`.
- **RevokeTokenUseCase** (logout / révocation) : calcul du digest, `revokeByTokenDigest(digest, now)`, réponse idempotente.
- **Endpoints** :
  - **POST /api/auth/refresh** : body `{ "refreshToken": "..." }` → 200 + nouveau couple ou 401.
  - **POST /api/auth/revoke** et **POST /api/auth/logout** : body `{ "refreshToken": "..." }` → 200 + message.

Aucun refresh token statique réutilisable : chaque utilisation légitime (refresh) invalide l’ancien et en crée un nouveau ; la persistance permet audit minimal (created_at, revoked_at, user_id) et révocation ciblée ou globale.
