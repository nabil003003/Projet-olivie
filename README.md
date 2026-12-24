# OLV-2

*Détection précoce, Validation experte, Protection durable des oliveraies.*

---

## Présentation

**OLV-2** est une plateforme microservices complète dédiée au **diagnostic précoce des maladies de l'olivier** à partir d'images foliaires. Elle combine un **contrôle qualité automatique**, une **inférence IA calibrée (ViT-Tiny)** avec **seuil d'abstention**, une **boucle de validation agronomique (*Human-in-the-Loop*)** et la **génération d'alertes phytosanitaires priorisées** — sans jamais remplacer l'expertise humaine.

Toute la plateforme (12 conteneurs : infrastructure, découverte, API Gateway, 4 microservices métier, worker IA Python et frontend React/Nginx) se déploie en une seule commande via **Docker Compose**.

---

## Pourquoi OLV-2 ?

### Contrôle qualité avant inférence IA
Chaque photo uploadée est analysée de façon déterministe avant tout appel au modèle (`plant-image-service`) : résolution minimale (`≥ 224×224`), netteté par variance du filtre Laplacien (`≥ 25.0`) et exposition lumineuse (`35.0 – 235.0`). Les images inexploitables sont bloquées et stockées dans **MinIO**.

### Diagnostic IA calibré & seuil d'abstention
Le worker Python (`FastAPI` + `PyTorch CPU` + `timm`) exécute **ViT-Tiny** (`vit_tiny_patch16_224`) sur 3 classes : `Healthy`, `aculus_olearius` (acariose) et `olive_peacock_spot` (œil de paon). Les probabilités sont calibrées par *temperature scaling* (`T = 0.828` par défaut, `T` chargé depuis `vit_tiny_olive.pt`), et tout score `< 0.95` passe en statut **`ABSTENTION`** pour revue humaine prioritaire.

### Validation experte *Human-in-the-Loop*
Les diagnostics sont publiés de façon asynchrone via **RabbitMQ** vers `agronomist-review-service`. L'agronome confirme, corrige ou rejette la prédiction IA, attribue une gravité (`1/5` à `5/5`) et ajoute un commentaire agronomique. Les cas **`ABSTENTION`** remontent automatiquement en tête de file.

### Alertes phytosanitaires priorisées
Aucune alerte n'est générée sans confirmation humaine d'une maladie. Le service `plant-health-alert-service` calcule la priorité selon la formule `gravité × surfaceM2 × confiance` :
- **`CRITIQUE`** : score `≥ 500`
- **`MOYENNE`** : score `≥ 100`
- **`FAIBLE`** : score `< 100`

### 3 interfaces web dédiées par rôle
Authentification centralisée via **Keycloak (OAuth2 / JWT)** avec redirection automatique vers l'espace correspondant au profil (`AGRICULTEUR`, `AGRONOME`, `ADMIN`), et affichage sécurisé des miniatures stockées dans MinIO.

### Architecture microservices résiliente
Séparation stricte **Database per Service** (PostgreSQL 16), découverte dynamique (**Eureka**), routage & validation JWT (**Spring Cloud Gateway**), messagerie durable avec **DLQ** et **idempotence** (`ProcessedEvent`).

---

## Technologies utilisées

![Java 21](https://img.shields.io/badge/Java_21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.4-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud_2024-6DB33F?style=for-the-badge&logo=spring&logoColor=white)
![Python](https://img.shields.io/badge/Python_3.11-3776AB?style=for-the-badge&logo=python&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-009688?style=for-the-badge&logo=fastapi&logoColor=white)
![PyTorch](https://img.shields.io/badge/PyTorch-EE4C2C?style=for-the-badge&logo=pytorch&logoColor=white)
![React](https://img.shields.io/badge/React_18-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Vite_6-646CFF?style=for-the-badge&logo=vite&logoColor=white)
![Nginx](https://img.shields.io/badge/Nginx-009639?style=for-the-badge&logo=nginx&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_16-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ_3.13-FF6600?style=for-the-badge&logo=rabbitmq&logoColor=white)
![MinIO](https://img.shields.io/badge/MinIO-C72E49?style=for-the-badge&logo=minio&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak_26.1-4D4D4D?style=for-the-badge&logo=keycloak&logoColor=white)
![Docker](https://img.shields.io/badge/Docker_Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)

---

## Architecture logicielle

![Architecture Microservices OLV-2](./docs/olv2-architecture.svg)

Le diagramme source modifiable (style *eShopOnContainers*) est disponible dans [`docs/olv2-architecture.drawio`](./docs/olv2-architecture.drawio).

```mermaid
flowchart LR
    UI["Frontend React / Nginx (:5173)\n3 dashboards par rôle"] --> GW["API Gateway (:8080)\nSpring Cloud Gateway • JWT"]
    UI -.-> KC["Keycloak (:8180)\nOAuth2 / Realm olv2"]
    GW -.-> EU["Eureka (:8761)\nAnnuaire"]

    GW --> IMG["plant-image-service (:8081)"]
    GW --> DIAG["disease-diagnosis-service (:8082)"]
    GW --> REV["agronomist-review-service (:8083)"]
    GW --> ALT["plant-health-alert-service (:8084)"]

    IMG --> MINIO["MinIO (:9000)"]
    IMG --> DB1[("olv2_images")]

    DIAG --> IMG
    DIAG --> AI["disease-inference-worker (:8000)\nFastAPI • ViT-Tiny"]
    DIAG --> DB2[("olv2_diagnoses")]

    DIAG -- "diagnostic.disponible.v1" --> MQ["RabbitMQ (:5672)\nolv2.events + DLQ"]
    MQ --> REV
    REV --> DB3[("olv2_reviews")]

    REV -- "diagnostic.confirme.v1" --> MQ
    MQ --> ALT
    ALT --> DB4[("olv2_alerts")]
```

### Conteneurs Docker (`docker-compose.yml` — stack `olv2-platform`)

| Conteneur | Port(s) | Stockage / Base | Responsabilité |
| :--- | :--- | :--- | :--- |
| `olv2-frontend` | `5173 → 80` | — | Interface React 18 / Vite 6 servie par Nginx (3 espaces métier) |
| `olv2-api-gateway` | `8080` | — | Point d'entrée unique `/api/**`, CORS et validation JWT |
| `olv2-eureka-server` | `8761` | — | Découverte dynamique des microservices |
| `olv2-plant-image-service` | `8081` | `olv2_images` + MinIO | Upload, contrôle qualité image et stockage objet privé |
| `olv2-disease-diagnosis-service` | `8082` | `olv2_diagnoses` | Orchestration IA, calibration, abstention et publication AMQP |
| `olv2-agronomist-review-service` | `8083` | `olv2_reviews` | File de validation experte (idempotent + DLQ) |
| `olv2-plant-health-alert-service` | `8084` | `olv2_alerts` | Calcul de priorité, création/acquittement d'alertes (idempotent + DLQ) |
| `olv2-disease-inference-worker` | `8000` | `vit_tiny_olive.pt` | Inférence PyTorch / `timm` (`vit_tiny_patch16_224`) |
| `olv2-postgres` | `5433 → 5432` | Volume `olv2_pgdata` | 5 bases isolées (`olv2_images`, `olv2_diagnoses`, `olv2_reviews`, `olv2_alerts`, `keycloak`) |
| `olv2-rabbitmq` | `5672` / `15672` | — | Exchange topic `olv2.events`, files durables et DLQ |
| `olv2-minio` | `9000` / `9001` | Volume `olv2_minio` | Stockage objet S3 (bucket `olv2-plant-images`) |
| `olv2-keycloak` | `8180` | Base `keycloak` | IAM OAuth2/JWT, realm `olv2` importé automatiquement |

---

## Table des matières

- [Présentation](#présentation)
- [Pourquoi OLV-2 ?](#pourquoi-olv-2-)
- [Technologies utilisées](#technologies-utilisées)
- [Architecture logicielle](#architecture-logicielle)
- [Rôles & Interfaces dédiées](#rôles--interfaces-dédiées)
- [Documentation API (REST & Swagger)](#documentation-api-rest--swagger)
- [Démarrage rapide](#démarrage-rapide)
  - [Prérequis](#prérequis)
  - [Installation](#installation)
- [Utilisation](#utilisation)
- [Structure du projet](#structure-du-projet)
- [Contribuer](#contribuer)
- [Équipe & Contact](#équipe--contact)
- [Licence](#licence)

---

## Rôles & Interfaces dédiées

Le realm Keycloak `olv2` est importé automatiquement au démarrage avec 3 comptes de démonstration :

| Profil | Compte / Mot de passe | Espace dédié | Actions principales |
| :--- | :--- | :--- | :--- |
| **Agriculteur** (`AGRICULTEUR`) | `agriculteur` / `agriculteur` | **Espace Exploitations** | Upload photo + contrôle qualité + diagnostic instantané, historique avec miniatures, alertes confirmées |
| **Agronome** (`AGRONOME`) | `agronome` / `agronome` | **Console de Validation Experte** | File prioritaire (`ABSTENTION` en tête), aperçu photo sécurisé, décision (`CONFIRME` / `CORRIGE` / `REJETE`), gravité & commentaire |
| **Administrateur** (`ADMIN`) | `admin` / `admin` | **Tableau de Bord Supervision** | KPIs globaux, distribution des classes IA, dernières images, liens consoles infra, bascule vers les autres vues |

---

## Documentation API (REST & Swagger)

Le **Worker IA (FastAPI)** expose directement une interface **Swagger UI** interactive :

**Swagger UI (Worker IA) :** [http://localhost:8000/docs](http://localhost:8000/docs)

### Contrats REST principaux (via API Gateway `http://localhost:8080`, JWT requis)

| Méthode | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/plant-images` | Upload multipart (`file`, `parcelleId`, `variete`, `organe`, `surfaceM2`) + contrôle qualité |
| `GET` | `/api/plant-images` | Liste des images soumises |
| `GET` | `/api/plant-images/{id}/content` | Téléchargement binaire sécurisé de l'image depuis MinIO |
| `POST` | `/api/disease-diagnoses` | Lance le diagnostic IA (`{ "imageId": "..." }`) et publie `DiagnosticDisponible` |
| `GET` | `/api/disease-diagnoses` | Liste des diagnostics historisés |
| `GET` | `/api/agronomist-reviews` | File des validations agronomiques |
| `POST` | `/api/agronomist-reviews/{diagnosisId}/decision` | Soumet la décision experte (`CONFIRME`, `CORRIGE`, `REJETE`, `gravite`, `commentaire`) |
| `GET` | `/api/alerts` | Liste des alertes triées par priorité |
| `PATCH` | `/api/alerts/{id}/acknowledge` | Marque une alerte comme prise en charge |

### Événements RabbitMQ (`olv2.events`)

| Routing Key | Producteur | Consommateur |
| :--- | :--- | :--- |
| `diagnostic.disponible.v1` | `disease-diagnosis-service` | `agronomist-review-service` (`olv2.reviews.diagnostic.queue` + DLQ) |
| `diagnostic.confirme.v1` | `agronomist-review-service` | `plant-health-alert-service` (`olv2.alerts.confirmation.queue` + DLQ) |

---

## Démarrage rapide

### Prérequis

- **Docker** & **Docker Compose** (recommandé pour tout lancer en une commande)
- **Git**

*(Optionnel, uniquement pour exécuter hors Docker : **Java 21**, **Maven 3.9+**, **Node.js 20+**, **Python 3.11+**.)*

### Installation

1. **Cloner le dépôt**
   ```bash
   git clone https://github.com/nabil003003/Projet-olivie.git
   cd Projet-olivie
   ```

2. **Vérifier le modèle IA**
   Le checkpoint entraîné **`disease-inference-worker/weights/vit_tiny_olive.pt`** est déjà inclus dans le dépôt. *(Pour le réentraîner localement : `python disease-inference-worker/train_vit_tiny.py --epochs 6`.)*

---

## Utilisation

### Lancer toute la plateforme avec Docker (recommandé)

1. **Construire et démarrer les 12 conteneurs**
   ```bash
   docker compose up -d --build
   ```

2. **Vérifier l'état des conteneurs**
   ```bash
   docker compose ps
   ```

3. **Consulter les logs (exemples)**
   ```bash
   docker compose logs -f api-gateway
   docker compose logs -f disease-inference-worker
   docker compose logs -f plant-health-alert-service
   ```

4. **Arrêter la plateforme**
   ```bash
   docker compose down
   ```

### Accès aux interfaces et consoles

| Service | URL | Identifiants démo |
| :--- | :--- | :--- |
| **Application Web OLV-2** | [http://localhost:5173](http://localhost:5173) | `agriculteur`/`agriculteur` · `agronome`/`agronome` · `admin`/`admin` |
| **API Gateway** | [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health) | Bearer JWT Keycloak |
| **Annuaire Eureka** | [http://localhost:8761](http://localhost:8761) | — |
| **Worker IA (Swagger)** | [http://localhost:8000/docs](http://localhost:8000/docs) | — |
| **Keycloak Admin** | [http://localhost:8180](http://localhost:8180) | `admin` / `admin` |
| **RabbitMQ UI** | [http://localhost:15672](http://localhost:15672) | `olv2` / `olv2_password` |
| **MinIO Console** | [http://localhost:9001](http://localhost:9001) | `olv2admin` / `olv2password` |

> **Conflit de port fréquent** : si le port `9000` (MinIO) est déjà occupé sur votre machine (ex. Hadoop `namenode`), arrêtez le service concurrent avant `docker compose up -d`.

---

## Structure du projet

```text
Projet-olivie/
├── docker-compose.yml              # Stack unifiée (12 conteneurs : olv2-platform)
├── Dockerfile.service              # Build multi-stage Maven partagé (6 services Java)
├── pom.xml                         # POM parent (Spring Boot 3.4.3, Java 21, Spring Cloud 2024.0.0)
├── start-all.ps1                   # Script PowerShell alternatif (lancement local)
├── docs/
│   ├── olv2-architecture.svg       # Diagramme d'architecture SVG (affiché dans ce README)
│   └── olv2-architecture.drawio    # Diagramme source modifiable (diagrams.net)
├── infra/
│   ├── keycloak/olv2-realm.json    # Realm Keycloak, rôles et comptes démo
│   └── postgres/init-databases.sql # Initialisation des 5 bases PostgreSQL
├── eureka-server/                  # Annuaire de découverte (:8761)
├── api-gateway/                    # Passerelle API + validation JWT (:8080)
├── plant-image-service/            # Contrôle qualité image & MinIO (:8081)
├── disease-diagnosis-service/      # Orchestration diagnostic & calibration (:8082)
├── agronomist-review-service/      # Validation experte & idempotence (:8083)
├── plant-health-alert-service/     # Alertes phytosanitaires priorisées (:8084)
├── disease-inference-worker/       # Worker IA FastAPI + ViT-Tiny (:8000)
│   ├── Dockerfile
│   ├── app.py
│   ├── train_vit_tiny.py
│   ├── requirements.txt
│   └── weights/vit_tiny_olive.pt
└── frontend/                       # React 18 / Vite 6 / Nginx (:5173)
    ├── Dockerfile
    ├── nginx.conf
    └── src/
        ├── App.jsx                 # 3 interfaces dédiées (Agriculteur, Agronome, Admin)
        ├── api.js
        └── styles.css
```

---

## Contribuer

Les contributions sont les bienvenues ! Pour proposer une amélioration :

1. Forker le dépôt
2. Créer une branche (`git checkout -b feature/ma-fonctionnalite`)
3. Committer vos changements (`git commit -m "Ajout de ma fonctionnalité"`)
4. Pousser la branche (`git push origin feature/ma-fonctionnalite`)
5. Ouvrir une *Pull Request*

---

## Équipe & Contact

Projet réalisé par :

- **Nabil Boudarine** — [nabilboudarine@gmail.com](mailto:nabilboudarine@gmail.com)
- **Youssef Ouizza**
- **Fatima Zohra Ait Boutargante**

Dépôt GitHub : [https://github.com/nabil003003/Projet-olivie](https://github.com/nabil003003/Projet-olivie)

---

## Licence

Ce projet est développé dans un cadre académique (EMSI — Architecture Microservices & Intelligence Artificielle).

---

**OLV-2** — *Détection précoce, Validation experte, Protection durable des oliveraies.*
