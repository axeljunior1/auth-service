# API REST — Endpoints et réponses

## Base URL

`/api` (ex. `http://localhost:8080/api`).

## Authentification

Les endpoints protégés exigent le header :  
`Authorization: Bearer <accessToken>`.

---

## Auth

### POST /api/auth/login

Connexion (username + mot de passe).

**Requête (JSON)**  
- `username` (string, obligatoire, 1–255 caractères)  
- `password` (string, obligatoire)

**Réponse 200**  
- `accessToken` (string)  
- `refreshToken` (string)  
- `expiresIn` (number, secondes)  
- `tokenType` ("Bearer")

**Erreurs**  
- 400 : validation (champs manquants ou invalides)  
- 401 : identifiants invalides  
- 403 : compte désactivé ou verrouillé  

---

### POST /api/auth/refresh

Renouvellement des tokens (rotation du refresh token).

**Requête (JSON)**  
- `refreshToken` (string, obligatoire)

**Réponse 200**  
Même schéma que login (nouveaux access et refresh tokens).

**Erreurs**  
- 400 : validation  
- 401 : token invalide, expiré ou révoqué  

---

### POST /api/auth/revoke — POST /api/auth/logout

Révocation d’un refresh token (logout). Idempotent.

**Requête (JSON)**  
- `refreshToken` (string, optionnel). Si absent ou vide : 200 sans effet.

**Réponse 200**  
- `message` (string, ex. "Token revoked")

---

### GET /api/auth/me

Profil de l’utilisateur connecté. Authentification requise, aucune permission spécifique.

**Réponse 200**  
- `id`, `username`, `email`, `enabled`, `roles`, `permissions`, `createdAt`, `updatedAt`, `lastLoginAt`, `lockedUntil`  
- Jamais de mot de passe ni de donnée sensible.

**Erreurs**  
- 401 : non authentifié ou token invalide  

---

## Users

### POST /api/users

Création d’un utilisateur (inscription). Public.

**Requête (JSON)**  
- `username` (string, obligatoire, 1–255, pattern alphanumerique + . _ -)  
- `password` (string, obligatoire, min 8 caractères)  
- `email` (string, optionnel, format email)  
- `roles` (array de strings, obligatoire, non vide). Ex. ["USER"]

**Réponse 201**  
Objet utilisateur (même schéma que GET /api/users/{id}), sans mot de passe.

**Erreurs**  
- 400 : validation ou rôle inconnu  
- 409 : username ou email déjà utilisé  

---

### GET /api/users/{id}

Détail d’un utilisateur. Permission `user:read` requise.

**Réponse 200**  
- `id`, `username`, `email`, `enabled`, `roles`, `permissions`, `createdAt`, `updatedAt`, `lastLoginAt`, `lockedUntil`

**Erreurs**  
- 401 : non authentifié  
- 403 : permission insuffisante  
- 404 : utilisateur introuvable  

---

### PUT /api/users/{id}

Mise à jour partielle. Permission `user:write` requise.

**Requête (JSON)**  
Tous les champs optionnels. Seuls les champs envoyés sont mis à jour.  
- `email` (string, optionnel, format email)  
- `enabled` (boolean, optionnel)  
- `roles` (array de strings, optionnel ; si présent, non vide)  
- `lockedUntil` (string ISO-8601 ou null, optionnel) : null = déverrouiller ; date future = verrouiller jusqu'à cette date

**Réponse 200**  
Objet utilisateur mis à jour.

**Erreurs**  
- 400 : validation ou rôle inconnu  
- 401 / 403 : comme GET  
- 404 : utilisateur introuvable  
- 409 : email déjà utilisé par un autre compte  

---

### GET /api/users

Liste paginée. Permission `user:read` requise.

**Query**  
- `page` (int, défaut 0)  
- `size` (int, défaut 20, max 100)

**Réponse 200**  
- `content` (array d’utilisateurs)  
- `totalElements`, `totalPages`, `number`, `size`

**Erreurs**  
- 401 / 403 : comme GET /api/users/{id}  

---

## Format des erreurs

Toutes les réponses d’erreur utilisent le même format (corps JSON) :

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "details": [
    { "field": "username", "message": "username must not be blank" }
  ],
  "timestamp": "2025-03-10T12:00:00Z"
}
```

- **status** : code HTTP (ex. 400, 401, 403, 404, 409, 500).  
- **error** : libellé court (Bad Request, Unauthorized, Forbidden, Not Found, Conflict, Internal Server Error).  
- **message** : message lisible. En 500, message générique (pas de détail technique exposé).  
- **details** : présent uniquement pour les erreurs de validation (liste de champs + messages).  
- **timestamp** : date/heure de l’erreur (ISO-8601).

Aucune fuite d’informations sensibles : pas de stack trace, pas de mot de passe ni de token dans les réponses ou les logs exposés.
