# Autorisation fine : permissions / scopes

## 1. Modèle de permissions

- **Permission (scope)** : chaîne de type `resource:action`, ex. `user:read`, `user:write`, `user:delete`.
- **Rôle** : regroupement de permissions (ex. USER, ADMIN). Les droits réels sont les **permissions** ; les rôles servent à les attribuer en bloc aux utilisateurs.
- **Utilisateur** : possède un ensemble de **rôles** ; l’ensemble des **permissions** effectives est l’union des permissions de tous ses rôles.
- L’autorisation côté API est basée uniquement sur les **permissions** (pas sur le nom du rôle), ce qui permet d’ajouter ou de retirer des permissions à un rôle sans changer le code des endpoints.

---

## 2. Stockage des permissions

- **Table `permissions`** : `id`, `name` (unique). Ex. `user:read`, `user:write`, `user:delete`.
- **Table `roles`** : `id`, `name`. Ex. USER, ADMIN.
- **Table `role_permissions`** : (role_id, permission_id) many-to-many. Chaque rôle pointe vers un ensemble de permissions.
- **Table `user_roles`** : (user_id, role_id) many-to-many. Chaque utilisateur a un ensemble de rôles.

La source de vérité est donc la base : on peut créer de nouveaux rôles ou de nouvelles permissions, ou modifier les liaisons, sans déploiement de code (seul le chargement des utilisateurs et l’émission du JWT doivent refléter ces changements au prochain login/refresh).

---

## 3. Chargement des permissions

- Lors du **chargement d’un utilisateur** (login, refresh, get user) : l’entité `User` est chargée avec ses **rôles** et, pour chaque rôle, ses **permissions** (relations JPA `UserEntity` → `RoleEntity` → `PermissionEntity`).
- L’**agrégation** des permissions se fait en mémoire : union des `Permission.getName()` de tous les rôles de l’utilisateur, sans doublon.
- Aucun cache applicatif imposé : à chaque login et à chaque refresh, les permissions sont relues depuis la BDD et injectées dans le JWT. Les changements de droits sont donc pris en compte au prochain token.

---

## 4. Exposition dans le contexte de sécurité (Spring Security)

- Le **JwtAuthenticationFilter** valide l’access token et extrait les claims.
- Le claim **`permissions`** (liste de chaînes) est transformé en **authorities** Spring : pour chaque chaîne, création d’un `GrantedAuthority` (via `SimpleGrantedAuthority(permissionName)`).
- L’objet `Authentication` mis dans le `SecurityContext` a :
  - **principal** : `UserId` (identifiant de l’utilisateur) ;
  - **authorities** : liste des permissions (ex. `user:read`, `user:write`).
- Les méthodes `hasAuthority('user:read')` et `hasAnyAuthority(...)` de Spring Security s’appuient sur cette liste. Aucun rôle n’est ajouté aux authorities : seules les **permissions** sont exposées, pour garder un modèle uniforme et évolutif.

---

## 5. Présence des permissions dans le JWT (et pourquoi)

- **Oui** : les permissions sont présentes dans l’**access token** (claim `permissions`, liste de strings).
- **Raisons** :
  - Éviter un appel BDD ou cache à chaque requête : le serveur décode le JWT et utilise directement les authorities pour `@PreAuthorize`.
  - Aligner le modèle d’autorisation sur les **scopes** (permissions), réutilisable dans d’autres services qui valident le même JWT.
- **Limitation** : les changements de droits (ajout/retrait de permission) ne sont pris en compte qu’à l’émission d’un **nouveau** access token (login ou refresh). Une durée de vie courte de l’access token (ex. 15 min) limite la fenêtre où un ancien droit reste valide.
- **Refresh token** : ne contient **pas** les permissions (uniquement `sub`, `tokenId`, `iat`, `exp`). Il ne sert qu’à obtenir un nouveau couple de tokens ; l’autorisation est portée uniquement par l’access token.

---

## 6. Sécurisation des endpoints avec hasAuthority

- **Principe** : chaque endpoint sensible est protégé par `@PreAuthorize` avec une expression SpEL basée sur les **permissions**.
- **Une permission** :  
  `@PreAuthorize("hasAuthority(T(com.authservice.application.constant.PermissionNames).USER_READ)")`  
  Utiliser la classe de constantes évite les chaînes en dur et garantit la cohérence avec la BDD et le JWT.
- **Plusieurs permissions (OU)** :  
  `@PreAuthorize("hasAnyAuthority(T(com.authservice.application.constant.PermissionNames).USER_READ, T(com.authservice.application.constant.PermissionNames).USER_WRITE)")`
- **Authentification sans permission spécifique** : ne pas mettre de `@PreAuthorize` ; le filtre JWT impose déjà d’être authentifié. Ex. `GET /api/auth/me` : tout utilisateur connecté peut accéder à son propre profil.
- **Activation** : `@EnableMethodSecurity(prePostEnabled = true)` dans la configuration Security (déjà en place).

---

## 7. Constantes et réutilisation

- **PermissionNames** (application.constant) : contient les constantes `USER_READ`, `USER_WRITE`, `USER_DELETE`, etc., alignées avec les noms en base et avec le claim JWT.
- Dans les contrôleurs : utiliser `T(com.authservice.application.constant.PermissionNames).XXX` dans les SpEL pour ne pas dupliquer les chaînes.
- Dans un autre projet (réutilisation) :  
  - même schéma de permissions (tables ou équivalent) ;  
  - même convention `resource:action` dans le JWT ;  
  - même mécanisme : claim `permissions` → authorities → `hasAuthority` / `hasAnyAuthority`.  
  Seul le nom du package des constantes peut changer ; le contrat (noms des scopes, format du claim) reste identique.

---

## 8. Évolution future sans surcomplexité

- **Nouvelles permissions** : ajout d’une ligne en base (`permissions` + liaison dans `role_permissions`), ajout de la constante dans `PermissionNames`, puis utilisation dans `@PreAuthorize` sur les nouveaux (ou anciens) endpoints. Pas de changement de modèle.
- **Nouveaux rôles** : ajout en base et liaison aux permissions existantes ; aucun changement côté filtre ou JWT.
- **Permission par ressource (ex. user:read:123)** : possible en l’état (la permission est une chaîne) ; si besoin de logique métier (ex. “lecture de l’utilisateur X uniquement”), la garder dans le **use case** (vérification du `UserId` du principal vs ressource), pas dans le JWT.
- **Pas de besoin immédiat** : pas de custom `PermissionEvaluator`, pas de hiérarchie de rôles, pas de règles dynamiques en BDD pour l’instant. On peut les ajouter plus tard sans remettre en cause le fait que les authorities restent des permissions (scopes).

---

## 9. Résumé

| Élément | Décision |
|--------|----------|
| Stockage | Tables `permissions`, `roles`, `role_permissions`, `user_roles`. |
| Chargement | Avec l’utilisateur (rôles + permissions), agrégation en mémoire. |
| Contexte sécurité | Authorities = liste des noms de permissions (claim `permissions` du JWT). |
| JWT | Access token : claim `permissions`. Refresh token : pas de permissions. |
| Endpoints | `@PreAuthorize("hasAuthority(...)")` ou `hasAnyAuthority(...)` avec constantes `PermissionNames`. |
| Évolution | Nouvelles permissions/rôles en BDD + constantes + `@PreAuthorize` ; pas de couche supplémentaire pour l’instant. |
