# JWT : claims, configuration et sécurité

## 1. Claims incluses

### 1.1 Access token (courte durée, ex. 15 min)

| Claim   | Type   | Présence | Rôle |
|---------|--------|----------|------|
| `sub`   | string | Obligatoire | Identifiant de l’utilisateur (UUID). Référence stable pour l’autorisation. |
| `username` | string | Obligatoire | Identifiant de connexion. Utile pour les logs, l’affichage, le debug ; pas utilisé pour l’autorisation. |
| `permissions` | array of string | Obligatoire | Liste des scopes (ex. `user:read`, `user:write`). **Seule source pour l’autorisation** côté API (`@PreAuthorize("hasAuthority('user:read')")`). |
| `iat`   | number | Obligatoire | Date d’émission (epoch seconds). Standard JWT. |
| `exp`   | number | Obligatoire | Date d’expiration. Standard JWT. |

**Non inclus dans l’access token (et pourquoi) :**

- **Email** : considéré comme donnée plus sensible ; pas nécessaire pour l’autorisation. Réduit la surface en cas de vol de token.
- **Rôles** : l’autorisation repose sur les **permissions** (scopes). Les rôles sont une notion interne ; les clients n’ont pas besoin des noms de rôles pour les décisions d’accès.
- **Mot de passe / hash** : jamais présent dans un JWT.
- **Données métier** : pas de profil complet (adresse, téléphone, etc.) dans le token pour limiter la taille et les fuites.

### 1.2 Refresh token (longue durée, ex. 7 jours)

| Claim   | Type   | Présence | Rôle |
|---------|--------|----------|------|
| `sub`   | string | Obligatoire | UUID de l’utilisateur. Permet de retrouver l’utilisateur pour générer un nouvel access token. |
| `tokenId` | string | Obligatoire | UUID du refresh token. Lie le JWT à la ligne en base (révocation, rotation). |
| `iat`   | number | Obligatoire | Date d’émission. |
| `exp`   | number | Obligatoire | Date d’expiration. |

**Non inclus :** username, permissions, rôles, email. Le refresh token sert uniquement à prouver qu’une session est valide et à obtenir un nouveau couple access/refresh ; il ne doit pas porter d’informations d’autorisation ni de données inutiles.

---

## 2. Pourquoi ces choix

- **Autorisation uniquement par permissions** : les contrôleurs et les clients s’appuient sur les scopes (`permissions`). Les rôles restent un détail d’implémentation (table `roles` / `user_roles`).
- **`username` dans l’access token** : confort pour logs et affichage (ex. “Connecté en tant que …”) sans appel BDD. Le risque de fuite est limité si l’access token est court et le secret bien protégé.
- **`tokenId` dans le refresh token** : permet de faire le lien avec la table `refresh_tokens` (révocation, rotation) sans stocker le token en clair.
- **Pas d’email dans le JWT** : l’email est plus sensible que le username ; en cas de vol de token, ne pas exposer l’email limite les usages abusifs (phishing, rejeu).

---

## 3. Éviter les informations sensibles dans le JWT

- **Pas de secret en clair** : le secret HMAC est en configuration (variable d’environnement `JWT_SECRET`), jamais en dur dans le code.
- **Pas de mot de passe** : ni en clair ni hashé dans les claims.
- **Pas de données personnelles inutiles** : pas d’email, pas de téléphone, pas de profil complet.
- **Claims minimales** : uniquement ce qui est nécessaire pour identifier le sujet (`sub`, `username`) et pour l’autorisation (`permissions`). Pour le refresh : `sub` + `tokenId` + `iat`/`exp`.
- **Durées de vie externalisées** : `app.jwt.access-token-validity-seconds` et `app.jwt.refresh-token-validity-seconds` (ex. 900 et 604800). Access court pour limiter la fenêtre d’abus en cas de vol.
- **Stockage du refresh token** : en base on ne stocke que le **digest** (SHA-256) du refresh token, jamais le token lui-même. En cas de fuite BDD, les tokens ne sont pas réutilisables.

---

## 4. Configuration

- **Secret** : `app.jwt.secret` (ou `JWT_SECRET`). Longueur minimale **32 octets** pour HS256 (vérifiée au démarrage dans `JwtTokenService`).
- **Durées** : `app.jwt.access-token-validity-seconds`, `app.jwt.refresh-token-validity-seconds` (ex. 900, 604800).
- En production : fournir `JWT_SECRET` par variable d’environnement ou secret manager, pas de valeur par défaut partagée.

---

## 5. Composants et testabilité

- **TokenProvider** (port domaine) : interface de génération/validation. Les use cases et le filtre dépendent de ce port.
- **JwtTokenService** : implémentation HMAC (HS256), lecture de la config via `JwtProperties`. Testable en mockant `JwtProperties` ou en utilisant un secret de test.
- **JwtAuthenticationFilter** : extrait le Bearer, appelle `TokenProvider.validateAccessToken`, construit l’`Authentication` à partir des claims (principal = `UserId`, authorities = `permissions`). Aucune logique métier au-delà de la validation et du peuplement du contexte.
- **LoginUseCase / RefreshTokenUseCase / RevokeTokenUseCase** : orchestration uniquement ; calcul du digest via `TokenDigestUtil` (utilitaire stateless, testable unitairement).

---

## 6. Vérifications effectuées

- **Sécurité** : secret non codé en dur, longueur minimale du secret, pas de données sensibles dans les claims, refresh token stocké en digest, rotation à chaque refresh, révocation possible.
- **Lisibilité** : noms de claims centralisés dans `JwtClaimNames`, rôles explicites (access vs refresh), documentation des choix.
- **Découplage** : domaine (ports, value objects) indépendant de JJWT ; infrastructure implémente le port ; filtre et use cases ne dépendent que des ports et DTO.
- **Testabilité** : use cases testables en mockant `TokenProvider`, `UserRepository`, `RefreshTokenRepository`, `PasswordEncoderPort` ; `JwtTokenService` testable avec une config dédiée ; `TokenDigestUtil` déterministe et sans I/O.
