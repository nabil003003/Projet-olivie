# OLV-2 — Plateforme Microservices de Diagnostic Précoce des Maladies de l'Olivier

Plateforme microservices Spring Boot 3.4 (Java 21) + FastAPI / PyTorch (**ViT-Tiny** calibré) + React, conçue selon une architecture claire, modulaire et entièrement explicable.

## 1. Architecture & Choix Techniques

| Composant | Port | Base / Stockage | Responsabilité |
| :--- | :--- | :--- | :--- |
| **eureka-server** | `8761` | — | Annuaire de découverte dynamique des microservices |
| **api-gateway** | `8080` | — | Point d'entrée unique `/api/**`, validation JWT Keycloak, CORS |
| **plant-image-service** | `8081` | PostgreSQL `olv2_images` + **MinIO** | Upload photo, contrôle qualité (résolution ≥ 224, flou Laplacien, exposition), blocage des images inexploitables |
| **disease-diagnosis-service** | `8082` | PostgreSQL `olv2_diagnoses` | Orchestre le diagnostic via `disease-inference-worker`, historise `model_version` et probabilités calibrées, publie `DiagnosticDisponible` sur RabbitMQ |
| **agronomist-review-service** | `8083` | PostgreSQL `olv2_reviews` | Consomme `DiagnosticDisponible` (idempotent + DLQ), file de validation réservée aux rôles `AGRONOME`/`ADMIN`, publie `DiagnosticConfirme` si maladie retenue |
| **plant-health-alert-service** | `8084` | PostgreSQL `olv2_alerts` | Consomme `DiagnosticConfirme` (idempotent + DLQ), calcule la priorité `gravité × surfaceM2 × confiance`, crée l'alerte et journalise la notification |
| **disease-inference-worker** | `8000` | Checkpoint `vit_tiny_olive.pt` | Worker Python FastAPI + `timm` (`vit_tiny_patch16_224`), calibration par température (`T = 0.828`), seuil d'abstention (`0.95`) |
| **frontend** | `5173` | — | Interface React/Vite (Login Keycloak → Upload & IA → Validation Agronome → Alertes) |

### Infrastructure Docker (`infra/docker-compose.yml`)
- **PostgreSQL 16** (`5432`) : 4 bases indépendantes (*Database per Service*) + 1 base `keycloak`
- **RabbitMQ 3** (`5672` / UI `15672`, login `olv2` / `olv2_password`) : exchange topic `olv2.events` + files durables + DLQ
- **MinIO** (`9000` / Console `9001`, login `olv2admin` / `olv2password`) : stockage objet privé des images
- **Keycloak 26** (`8180`, admin `admin` / `admin`) : realm `olv2` importé automatiquement avec 3 comptes démo :
  - `agriculteur` / `agriculteur` (rôle `AGRICULTEUR`)
  - `agronome` / `agronome` (rôle `AGRONOME`)
  - `admin` / `admin` (rôles `ADMIN`, `AGRONOME`, `AGRICULTEUR`)

---

## 2. Démarrage pas à pas

### Étape 1 — Lancer l'infrastructure Docker
```powershell
cd "olv2-platform\infra"
docker compose up -d
```
Attendre ~25 secondes que Keycloak importe le realm `olv2` (vérifiable sur http://localhost:8180).

### Étape 2 — (Optionnel) Entraîner le checkpoint ViT-Tiny localement
Si vous avez déjà votre fichier `.pt` de Colab, placez-le dans `disease-inference-worker/weights/vit_tiny_olive.pt`.
Sinon, vous pouvez l'entraîner en régime partiel (`blocks.11 + norm + head`) sur le dataset local :
```powershell
cd "olv2-platform\disease-inference-worker"
python train_vit_tiny.py --epochs 6
```

### Étape 3 — Démarrer le worker IA Python (port 8000)
```powershell
cd "olv2-platform\disease-inference-worker"
uvicorn app:app --host 0.0.0.0 --port 8000
```
Swagger IA : http://localhost:8000/docs

### Étape 4 — Compiler et démarrer les microservices Spring Boot
```powershell
cd "olv2-platform"
mvn clean package -DskipTests
```
Puis lancer dans des terminaux séparés (Eureka en premier) :
```powershell
mvn -pl eureka-server spring-boot:run
mvn -pl api-gateway spring-boot:run
mvn -pl plant-image-service spring-boot:run
mvn -pl disease-diagnosis-service spring-boot:run
mvn -pl agronomist-review-service spring-boot:run
mvn -pl plant-health-alert-service spring-boot:run
```

### Étape 5 — Lancer le Frontend React (port 5173)
```powershell
cd "olv2-platform\frontend"
npm install
npm run dev
```
Ouvrir http://localhost:5173 et se connecter avec `admin` / `admin` (ou `agriculteur` puis `agronome`).

---

## 3. Contrats REST principaux (via API Gateway `http://localhost:8080`)

- `POST /api/plant-images` (multipart `file`, `parcelleId`, `variete`, `organe`, `surfaceM2`)
- `GET /api/plant-images` / `GET /api/plant-images/{id}` / `GET /api/plant-images/{id}/content`
- `POST /api/disease-diagnoses` (`{ "imageId": "..." }`)
- `GET /api/disease-diagnoses` / `GET /api/disease-diagnoses/{id}`
- `GET /api/agronomist-reviews` / `POST /api/agronomist-reviews/{diagnosisId}/decision`
- `GET /api/alerts` / `PATCH /api/alerts/{id}/acknowledge`
