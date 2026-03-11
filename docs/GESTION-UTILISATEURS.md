# Gestion des utilisateurs — Choix, cas limites, risques

## 1. Choix de modélisation

### 1.1 Identifiant technique

- **Choix** : UUID pour l’identifiant utilisateur (`UserId`), pas d’auto-incrément.
- **Raisons** : pas de fuite d’information (énumération), réutilisation multi-projets (fusion de bases, génération côté client possible), pas de contention sur une séquence.
- **Implémentation** : `UserId` (value object domaine), colonne `id UUID PRIMARY KEY` en base.

### 1.2 Username unique

- **Choix** : contrainte d’unicité en base + `Username` (value object) avec validation (non vide, format `[a-zA-Z0-9_.-]+`).
- **Raisons** : un seul identifiant de connexion par compte ; format restreint pour éviter caractères spéciaux et injections.
- **Implémentation** : `UNIQUE` sur `users.username`, index, validation Bean Validation sur `CreateUserRequest`.

### 1.3 Mot de passe hashé

- **Choix** : stockage uniquement du hash (BCrypt), jamais en clair ; aucun champ mot de passe dans les DTO de réponse.
- **Raisons** : conformité bonnes pratiques (OWASP), réversibilité impossible.
- **Implémentation** : port `PasswordEncoderPort`, adapter BCrypt (facteur configurable), colonne `password_hash` ; `UserResponse` et `UserPageResponse` n’exposent aucun champ lié au mot de passe.

### 1.4 Statut du compte

- **Choix** : champ booléen `enabled` (compte actif/désactivé).
- **Raisons** : désactivation sans suppression (traçabilité, réversibilité).
- **Implémentation** : `users.enabled`, mis à jour via `UpdateUserRequest.enabled` (partiel).

### 1.5 Indicateurs de sécurité

- **Choix** : `last_login_at`, `failed_login_attempts`, `locked_until` sur l’entité (domaine + JPA).
- **Raisons** : verrouillage après N échecs, audit de dernière connexion ; pas d’exposition de `failed_login_attempts` dans les réponses (éviter aide au brute-force).
- **Implémentation** : champs en domaine et en base (migration V5) ; `UserResponse` expose uniquement `lastLoginAt` et `lockedUntil` (utiles pour l’admin), jamais `failedLoginAttempts`.

### 1.6 Permissions / scopes

- **Choix** : modèle User → Roles → Permissions (many-to-many). Les permissions sont agrégées à partir des rôles.
- **Raisons** : un seul endroit pour gérer les droits (rôles en base), autorisation fine par scope (ex. `user:read`, `user:write`), réutilisation dans d’autres projets via les mêmes tables/entités.
- **Implémentation** : tables `roles`, `permissions`, `user_roles`, `role_permissions` ; `UserResponse.permissions` = union des noms de permissions de tous les rôles de l’utilisateur, triés et sans doublon.

### 1.7 Relation User – Permissions

- **Choix** : pas de lien direct User ↔ Permission ; passage par les rôles (User ↔ Role ↔ Permission).
- **Raisons** : évolution des droits par rôle sans toucher à chaque utilisateur ; modèle standard et lisible.
- **Implémentation** : chargement des rôles (et de leurs permissions) côté entité JPA ; mapping domaine et agrégation des noms de permissions dans le mapper → `UserResponse`.

### 1.8 Réutilisation multi-projets

- **Choix** : domaine sans dépendance framework (JDK seul), ports (interfaces), DTO et use cases dans la couche application.
- **Raisons** : même modèle métier et mêmes règles réutilisables dans un autre module ou service (ex. autre Spring Boot, autre techno) en ne changeant que les adapters.

---

## 2. Cas limites couverts

| Cas | Comportement |
|-----|--------------|
| Création avec username déjà existant | 409 Conflict, `UserAlreadyExistsException` |
| Création avec email déjà utilisé | 409 Conflict, `EmailAlreadyExistsException` |
| Création avec rôle inconnu | 400 Bad Request, `UnknownRoleException` |
| Création avec liste de rôles vide | 400 Bad Request (Bean Validation `@NotEmpty`) |
| Création avec username invalide (caractères interdits) | 400 Bad Request (Bean Validation `@Pattern`) |
| Mise à jour d’un utilisateur inexistant | 404 Not Found, `UserNotFoundException` |
| Mise à jour avec email déjà pris par un autre compte | 409 Conflict, `EmailAlreadyExistsException` |
| Mise à jour avec liste de rôles vide (si fournie) | 400 Bad Request, `InvalidRequestException` |
| Mise à jour avec rôle inconnu | 400 Bad Request, `UnknownRoleException` |
| GET utilisateur inexistant (by id) | 404 Not Found, `UserNotFoundException` |
| Liste paginée : page négative | Clamp à 0 |
| Liste paginée : size > 100 | Plafond à 100 |
| Liste paginée : size ≤ 0 | Taille par défaut 20 |
| Accès GET/PUT sans token ou sans permission | 401 Unauthorized ou 403 Forbidden (Spring Security + `@PreAuthorize`) |
| Réponse utilisateur (me, by id, list, create, update) | Aucun champ mot de passe ni `failedLoginAttempts` |

---

## 3. Règles d’intégrité (base de données)

- **users** : `username` UNIQUE NOT NULL, `email` UNIQUE (nullable), `password_hash` NOT NULL, `enabled` NOT NULL, `created_at` / `updated_at` NOT NULL.
- **user_roles** : clé (user_id, role_id), FK vers `users` et `roles` avec `ON DELETE CASCADE`.
- **role_permissions** : clé (role_id, permission_id), FK avec `ON DELETE CASCADE`.
- **refresh_tokens** : FK `user_id` → `users` avec `ON DELETE CASCADE`.
- Contraintes et index : index sur `users.username`, `users.email` (implicite avec UNIQUE), `users.locked_until` (migration V5).

---

## 4. Risques éventuels

| Risque | Mitigation |
|--------|------------|
| Énumération d’utilisateurs par liste paginée | Endpoint GET /api/users protégé par `user:read` ; réservé aux rôles autorisés. |
| Fuite de mot de passe | Aucun DTO de réponse ne contient de champ mot de passe ; hash uniquement en base et dans le domaine interne. |
| Verrouillage définitif si `locked_until` mal géré | À terme : job ou endpoint admin pour déverrouiller ; actuellement mise à jour manuelle en base ou via futur endpoint. |
| Conflit email sur mise à jour (race) | Vérification `findByEmail` + comparaison d’id ; contrainte UNIQUE en base comme filet de sécurité. |
| Réutilisation du même DTO pour “me” et admin | `UserResponse` contient `lastLoginAt` et `lockedUntil` ; pour “me”, exposition acceptable ; pour un usage strict “profil public”, envisager un DTO allégé. |
| Taille de la liste des permissions dans le token JWT | Liste dédupliquée et triée ; si beaucoup de rôles/permissions, envisager un claim plus compact (ex. rôle principal uniquement) ou rafraîchissement plus court. |

---

## 5. Évolutions possibles

- Verrouillage automatique après N échecs de connexion (utilisation de `failed_login_attempts` et `locked_until` dans le use case de login).
- Endpoint ou job pour déverrouiller un compte.
- Politique d’expiration de mot de passe (champ `password_changed_at` + règle métier).
- Historique des changements de rôles (audit log).
- Soft delete : champ `deleted_at` au lieu de suppression physique.
