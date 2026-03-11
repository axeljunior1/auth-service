# Sécurité et production readiness

Ce document résume les mesures de sécurité et de préparation à la production appliquées au service d’authentification, le problème évité par chacune et la pertinence de la solution retenue.

---

## 1. Hashage des mots de passe

- **Mesure** : BCrypt avec facteur de coût configurable (`app.security.bcrypt-strength`, défaut 10), borné entre 10 et 12 pour équilibrer sécurité et performance.
- **Problème évité** : Stockage en clair ou hash faible (MD5, SHA sans sel) → exposition en cas de fuite BDD ; brute-force facilité.
- **Pourquoi adapté** : BCrypt est adapté au stockage de mots de passe (sel intégré, coût ajustable) ; borner la force évite une surcharge CPU tout en restant robuste.

---

## 2. Configuration Spring Security

- **Mesure** : Session stateless ; authentification par JWT (filtre) ; routes auth (login, refresh, revoke, logout) et création de compte en `permitAll()` ; tout le reste sous `authenticated()` ; `@PreAuthorize` sur les endpoints selon les permissions ; désactivation CSRF (API stateless sans cookies de session).
- **Problème évité** : Accès non authentifié aux ressources protégées ; confusion entre routes publiques et privées ; attaques CSRF sur API cookie-based (non concerné ici car Bearer JWT).
- **Pourquoi adapté** : Modèle explicite (whitelist des chemins publics) ; CSRF inutile pour API Bearer-only ; méthode security sur les contrôleurs pour un contrôle fin.

---

## 3. Exposition des endpoints

- **Mesure** : Seuls les chemins nécessaires sont exposés ; pas d’actuators sensibles exposés par défaut ; messages d’erreur HTTP homogènes (pas de stack trace ni détails internes).
- **Problème évité** : Découverte de chemins ou d’infos techniques facilitant les attaques ; fuite de versions ou d’état interne.
- **Pourquoi adapté** : Principe du moindre privilège ; réponses d’erreur standardisées (ex. `ErrorResponse`) sans données sensibles.

---

## 4. CORS

- **Mesure** : CORS configuré via `app.cors.allowed-origins` (variable d’environnement `CORS_ALLOWED_ORIGINS`, liste en virgule séparée). Méthodes autorisées : GET, POST, PUT, DELETE, OPTIONS. Headers autorisés : Authorization, Content-Type. Appliqué sur `/api/**`.
- **Problème évité** : Requêtes cross-origin non maîtrisées ; exposition à des domaines non autorisés.
- **Pourquoi adapté** : Origines explicites en prod ; pas d’`*` en production ; configuration externalisée pour chaque déploiement.

---

## 5. Configuration stateless

- **Mesure** : `SessionCreationPolicy.STATELESS` ; pas de session serveur ; état porté par les JWT (access + refresh).
- **Problème évité** : Dépendance à des sessions côté serveur ; problèmes de scalabilité et de répartition de charge.
- **Pourquoi adapté** : Aligné avec l’usage JWT ; déploiement horizontal sans sticky session.

---

## 6. Secrets externalisés

- **Mesure** : Secret JWT via `JWT_SECRET` ; force BCrypt via `BCRYPT_STRENGTH` ; CORS via `CORS_ALLOWED_ORIGINS`. En profil `prod`, démarrage refusé si le secret JWT est encore la valeur par défaut (`JwtSecretProdValidator`).
- **Problème évité** : Secrets en dur ou par défaut en production ; utilisation du même secret que en dev.
- **Pourquoi adapté** : Variables d’environnement adaptées aux déploiements (conteneurs, orchestration) ; garde-fou explicite pour la prod.

---

## 7. Paramètres de sécurité par défaut

- **Mesure** : Headers de sécurité : `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` ; X-XSS-Protection désactivé (header déprécié, gestion par CSP côté front si besoin).
- **Problème évité** : MIME sniffing ; inclusion en iframe (clickjacking) ; faux sentiment de sécurité avec X-XSS-Protection.
- **Pourquoi adapté** : Headers recommandés pour les API ; pas de sur-ingénierie (pas de CSP complexe côté auth-service si non requis).

---

## 8. Validation des tokens (expirés, révoqués, invalides)

- **Mesure** : Access token : vérification signature + expiration (JJWT) ; refresh token : validation signature + expiration + présence en BDD avec `revokedAt` null ; en cas de réutilisation d’un refresh déjà consommé, révocation de toute la famille (détection de réutilisation).
- **Problème évité** : Acceptation de tokens expirés ou révoqués ; réutilisation de refresh tokens (replay) ; tokens forgés.
- **Pourquoi adapté** : Une seule source de vérité pour l’expiration (claim JWT + BDD pour refresh) ; rotation + révocation couvrent le cycle de vie du refresh.

---

## 9. Absence d’informations sensibles dans les logs

- **Mesure** : Pas de mot de passe, token ou donnée utilisateur identifiable dans les messages de log ; pour l’exception générique (fallback), message fixe « Unexpected error » sans `exception.getMessage()`.
- **Problème évité** : Fuite de secrets ou de données personnelles dans les agrégateurs de logs.
- **Pourquoi adapté** : Messages génériques pour échecs d’auth et erreurs inattendues ; suffisant pour monitoring sans exposition.

---

## 10. Robustesse des erreurs d’authentification

- **Mesure** : Réponses 401/403 homogènes ; messages clients génériques (ex. « Invalid credentials », « Access denied ») ; pas de détail permettant d’énumérer des utilisateurs ou des rôles.
- **Problème évité** : Différence de réponses selon « utilisateur inconnu » vs « mot de passe faux » (énumération) ; messages trop précis aidant l’attaquant.
- **Pourquoi adapté** : Même format d’erreur pour les cas d’échec d’auth ; réponses prévisibles pour les clients sans information de fuite.

---

## 11. Cohérence des permissions

- **Mesure** : Permissions en BDD, exposées dans le JWT (claim `permissions`) et mappées en `GrantedAuthority` ; contrôle d’accès via `@PreAuthorize("hasAuthority('...')")` sur les endpoints (ex. `USER_READ`, `USER_WRITE`).
- **Problème évité** : Accès à des opérations sans le bon scope ; incohérence entre BDD et décisions d’autorisation.
- **Pourquoi adapté** : Une seule source (BDD) → JWT → Spring ; granularité au niveau permission sans sur-complexité.

---

## 12. Protections raisonnables contre abus / mauvaise utilisation

- **Mesure** : Verrouillage de compte après N échecs de connexion (`failedLoginAttempts`, `lockedUntil`) ; révocation en cascade des refresh tokens en cas de réutilisation ; nettoyage des refresh tokens expirés/révoqués (rétention configurable).
- **Limites** : Pas de rate limiting applicatif (ex. par IP ou par utilisateur) dans ce service ; à traiter en amont (reverse proxy, API gateway) si nécessaire.
- **Problème évité** : Brute-force sur le login ; réutilisation de refresh tokens volés ; accumulation de tokens inutiles.
- **Pourquoi adapté** : Mesures métier ciblées sans ajouter une couche de throttling dans le service ; rate limiting délégué à l’infrastructure.

---

## Checklist déploiement production

- [ ] `JWT_SECRET` défini et différent de la valeur par défaut (obligatoire si profil `prod`).
- [ ] `CORS_ALLOWED_ORIGINS` défini avec les origines front autorisées (ex. `https://app.example.com`).
- [ ] HTTPS obligatoire en entrée (terminaison TLS au reverse proxy / load balancer).
- [ ] Profil `prod` activé (`spring.profiles.active=prod` ou équivalent).
- [ ] Logs et monitoring sans capture de tokens ou mots de passe.
- [ ] (Recommandé) Rate limiting ou limitation des requêtes sur login/refresh au niveau infrastructure (reverse proxy ou API gateway).

---

## Références

- `ARCHITECTURE-DETAILLEE.md` — conception et couches.
- `JWT-CLAIMS-ET-SECURITE.md` — claims et durée de vie des tokens.
- `REFRESH-TOKENS-FLUX-ET-SECURITE.md` — rotation et révocation.
- `AUTORISATION-PERMISSIONS.md` — permissions et `@PreAuthorize`.
