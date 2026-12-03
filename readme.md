# Trading API

API REST (Spring Boot 4, Java 21, PostgreSQL, Docker) pour suivre un challenge de trading
chez une prop firm : un **compte de trading** possède plusieurs **trades**, et la couche
service applique les règles de risque du challenge (perte quotidienne 4 %, perte maximale 12 %).

Projet du module R3.03 (BUT Informatique 2e année, IUT du Littoral Côte d'Opale).

## Équipe
- Noaïm MAILLARD
- Gabriel LANIEZ
- Marin BOSC

## Lancer le projet
Prérequis : Docker Engine ou Docker Desktop, avec Docker Compose.

```bash
docker compose up
```

| Service | Adresse |
|---|---|
| Interface web | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Adminer (gestion de la base) | http://localhost:8081 |
| PostgreSQL | localhost:5433 |

Les données sont conservées dans le volume `postgres_data`.
Pour tout remettre à zéro : `docker compose down -v` puis `docker compose up -d`.

**Attention :** `docker compose down -v` supprime le volume PostgreSQL et toutes les données qu'il contient.

## Architecture
`Controller (DTO)` → `Service (interface + implémentation)` → `Repository (Entity)`

| Package | Rôle |
|---|---|
| `controller` | Endpoints HTTP, aucune logique métier |
| `dto` | Objets d'entrée/sortie avec validation (`@Valid`) |
| `entity` | Entités JPA : `TradingAccount` (1) — (N) `Trade` |
| `repository` | Repositories Spring Data JPA |
| `service` / `service.impl` | Logique métier (règles de risque) |
| `exception` | Exceptions métier et gestionnaire d'erreurs global |

## Authentification
HTTP Basic (identifiant + mot de passe, hachés en BCrypt dans la table `app_user`), sans
session ni cookie. Tous les endpoints demandent des identifiants, sauf `POST /api/auth/register`,
l'interface web et Swagger. Sans identifiants valides : **401**, sans corps.

| Méthode | URL | Succès | Erreurs |
|---|---|---|---|
| POST | `/api/auth/register` | 201 | 400, 409 (identifiant déjà pris) |
| GET | `/api/auth/me` | 200 | 401 |

```bash
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
     -d '{"username":"noaim","password":"motdepasse1"}'
curl -u noaim:motdepasse1 localhost:8080/api/accounts
```
Limites connues : tous les utilisateurs connectés voient tous les comptes (les comptes ne
sont pas rattachés à un propriétaire) et il n'y a qu'un rôle, `USER`. HTTP Basic revérifie le
mot de passe (BCrypt, volontairement lent) à chaque requête, ce qui pèse sur les performances
(voir le test de charge).

## Endpoints

### Comptes
| Méthode | URL | Succès | Erreurs |
|---|---|---|---|
| POST | `/api/accounts` | 201 | 400 |
| GET | `/api/accounts` | 200 | |
| GET | `/api/accounts/{id}` | 200 | 404 |
| PUT | `/api/accounts/{id}` | 200 | 400, 404 |
| DELETE | `/api/accounts/{id}` | 204 | 404 |

### Trades
| Méthode | URL | Succès | Erreurs |
|---|---|---|---|
| POST | `/api/trades` | 201 | 400, 404 (compte inconnu), 409 (règle de risque) |
| GET | `/api/trades` | 200 | |
| GET | `/api/trades/{id}` | 200 | 404 |
| GET | `/api/accounts/{accountId}/trades` | 200 | 404 |
| PUT | `/api/trades/{id}` | 200 | 400, 404, 409 (règle de risque) |
| DELETE | `/api/trades/{id}` | 204 | 404 |

### Exemples
Créer un compte :
```json
POST /api/accounts
{ "name": "FundingPips 10k", "initialCapital": 10000 }
```
Créer un trade (`direction` : `BUY` ou `SELL`, `openedAt` optionnel) :
```json
POST /api/trades
{ "instrument": "XAUUSD", "direction": "BUY", "profitLoss": -120.50, "accountId": 1 }
```
Le champ `balance` d'un compte est calculé (capital initial + somme des trades).

## Règle métier
Un nouveau trade est refusé avec **409 Conflict** quand, pour le compte :
- la perte totale a déjà atteint 12 % du capital initial, ou
- la perte du jour du trade a déjà atteint 4 % du capital initial.

La même règle s'applique à la modification d'un trade (`PUT`) : le trade modifié est
écarté des sommes, pour qu'un `PUT` ne permette pas de glisser un trade dans un jour ou un
compte déjà bloqué.

Limites connues par rapport à FundingPips : la perte du jour est calculée par jour
calendaire sur le capital initial (la firme se base sur l'équité et remet le compteur à
zéro à minuit de la plateforme), et seuls les trades déjà enregistrés comptent.

## Tests
Tests unitaires des services (Mockito, sans base de données) :
```bash
./mvnw test -Dtest='*ServiceImplTest'
```
Le test `BaseSpringBootApplicationTests` démarre toute l'application et exige PostgreSQL
(`docker compose up -d postgres`).

Collection Bruno dans le dossier `bruno/` : ouvrir le dossier dans Bruno, choisir
l'environnement `local`, lancer la collection (19 requêtes : inscription, CRUD complet, cas 400,
401, 404 et 409). Les identifiants de test (`bruno-tester`) sont dans l'environnement `local`.

## Test de performance
Script [k6](https://k6.io) dans `perf/` (API démarrée avec `docker compose up`) :
```bash
k6 run perf/k6-trading-api.js
k6 run -e VUS=50 -e DURATION=60s perf/k6-trading-api.js
```
Chaque utilisateur virtuel liste les comptes, lit les trades d'un compte et ajoute un trade
gagnant. Seuils : moins de 1 % d'erreurs et 95 % des requêtes sous 500 ms. À noter dans le
rapport : avec HTTP Basic, le coût de BCrypt à chaque requête limite le débit ; un jeton (JWT)
l'éviterait.

## Organisation
Tickets et répartition par personne dans l'onglet *Projects* du dépôt GitHub.
Commits au format `feat:`, `fix:`, `docs:`, une branche par ticket, une pull request relue par un autre membre.

## Suite prévue
- Rattacher les comptes à leur propriétaire (chaque utilisateur ne voit que les siens)
- Jeton JWT à la place de HTTP Basic, si le test de charge montre le coût de BCrypt
