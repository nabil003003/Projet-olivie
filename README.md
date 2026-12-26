# OLV-2

*Early Detection, Expert Validation, Lasting Protection for Olive Groves*


## Overview

OLV-2 is a microservices platform for the early diagnosis of olive leaf diseases from photographs. It checks the quality of each photo, predicts the disease with a calibrated ViT-Tiny model, sends every diagnosis to an agronomist for validation, and creates prioritised plant health alerts only after a human expert has confirmed or corrected a disease.

## Why OLV-2?

This project helps farmers and agronomists detect diseases early and decide where to act first. The core features include:

###  Image Quality Control
Reject unusable photos before the diagnosis: minimum size of 224×224, sharpness and brightness checks.

###  Calibrated Diagnosis
Classify leaves into three classes (`Healthy`, `aculus_olearius`, `olive_peacock_spot`) and mark the case as `ABSTENTION` when the confidence is below 95%.

###  Expert Validation
Let the agronomist confirm, correct or reject each diagnosis, with a severity from 1 to 5. Uncertain cases appear first in the queue.

###  Prioritised Alerts
Rank alerts with the score `severity × area × confidence`: `CRITIQUE` (≥ 500), `MOYENNE` (≥ 100) or `FAIBLE`.

###  Intuitive Frontend
React-based UI with one dedicated space per role: farmer, agronomist and administrator.

###  Robust Backend
Spring Boot microservices with one database per service, RabbitMQ events, Eureka discovery, an API gateway and Keycloak authentication.

## Built With

![Java](https://img.shields.io/badge/Java_21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring_Cloud-6DB33F?style=for-the-badge&logo=spring&logoColor=white)
![Python](https://img.shields.io/badge/Python-3776AB?style=for-the-badge&logo=python&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-009688?style=for-the-badge&logo=fastapi&logoColor=white)
![PyTorch](https://img.shields.io/badge/PyTorch-EE4C2C?style=for-the-badge&logo=pytorch&logoColor=white)
![React](https://img.shields.io/badge/React-61DAFB?style=for-the-badge&logo=react&logoColor=black)
![Vite](https://img.shields.io/badge/Vite-646CFF?style=for-the-badge&logo=vite&logoColor=white)
![Nginx](https://img.shields.io/badge/Nginx-009639?style=for-the-badge&logo=nginx&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white)
![RabbitMQ](https://img.shields.io/badge/RabbitMQ-FF6600?style=for-the-badge&logo=rabbitmq&logoColor=white)
![MinIO](https://img.shields.io/badge/MinIO-C72E49?style=for-the-badge&logo=minio&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak-4D4D4D?style=for-the-badge&logo=keycloak&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

## Software Architecture
<img width="1498" alt="OLV-2 microservices architecture" src="./docs/olv2-architecture.svg" />

## Table of Contents

- [Overview](#overview)
- [Software Architecture](#software-architecture)
- [Swagger API Documentation](#swagger-api-documentation)
- [Getting Started](#getting-started)
  - [Prerequisites](#prerequisites)
  - [Installation](#installation)
- [Usage](#usage)
- [Demo Video](#demo-video)
- [Contributing](#contributing)
- [Contact](#contact)
- [License](#license)

---

##  Swagger API Documentation

The **OLV-2 APIs** are documented with Swagger UI. Each service has its own page, available once the platform is running.

| Service | Swagger UI URL |
| :--- | :--- |
| `plant-image-service` | [http://localhost:8081/swagger-ui.html](http://localhost:8081/swagger-ui.html) |
| `disease-diagnosis-service` | [http://localhost:8082/swagger-ui.html](http://localhost:8082/swagger-ui.html) |
| `agronomist-review-service` | [http://localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html) |
| `plant-health-alert-service` | [http://localhost:8084/swagger-ui.html](http://localhost:8084/swagger-ui.html) |
| `disease-inference-worker` (FastAPI) | [http://localhost:8000/docs](http://localhost:8000/docs) |

This documentation provides:
- A visual overview of all available API endpoints.
- Automatically generated schemas and request/response models.
- The ability to test the `disease-inference-worker` endpoints directly from the browser. The four other services require a Keycloak access token.

###  Example Screens

####  Plant Image Service – Upload and Quality Control
<img width="1440" alt="Swagger UI of plant-image-service" src="./docs/swagger/swagger-plant-image-service.png" />

####  Disease Diagnosis Service – Diagnosis of a Photo
<img width="1440" alt="Swagger UI of disease-diagnosis-service" src="./docs/swagger/swagger-disease-diagnosis-service.png" />

####  Agronomist Review Service – Expert Validation
<img width="1440" alt="Swagger UI of agronomist-review-service" src="./docs/swagger/swagger-agronomist-review-service.png" />

####  Plant Health Alert Service – Prioritised Alerts
<img width="1440" alt="Swagger UI of plant-health-alert-service" src="./docs/swagger/swagger-plant-health-alert-service.png" />

####  Disease Inference Worker – ViT-Tiny Model (FastAPI)
<img width="1440" alt="Swagger UI of disease-inference-worker" src="./docs/swagger/swagger-disease-inference-worker.png" />

####  Models & Schemas – Data Structures of the Diagnosis Service
<img width="1440" alt="Schemas of disease-diagnosis-service" src="./docs/swagger/swagger-schemas.png" />

---
## Getting Started

### Prerequisites

Before you begin, ensure you have met the following requirements:

- **Docker** and **Docker Compose**
- **Git** for version control
- About **6 GB of memory** available for Docker

Only to run the services without Docker: **Java 21**, **Maven 3.9+**, **Node.js 20+** and **Python 3.11+**.

### Installation

1. **Clone the repository**
   ```bash
   git clone https://github.com/nabil003003/Projet-olivie.git
   cd Projet-olivie
   ```

2. **Check the model file**

   The trained model `disease-inference-worker/weights/vit_tiny_olive.pt` is already included in the repository.

3. **Check the ports**

   Ports `5173`, `5433`, `5672`, `8000`, `8080` to `8084`, `8180`, `8761`, `9000`, `9001` and `15672` must be free.

## Usage

Start the full application (frontend, microservices, databases and messaging) with:

1. Build the application

```bash
docker compose build
```

2. Run the application

```bash
docker compose up -d
```

3. View logs (API gateway)

```bash
docker compose logs -f api-gateway
```

4. View logs (Diagnosis service)

```bash
docker compose logs -f disease-diagnosis-service
```

5. Stop the application

```bash
docker compose down
```

 **Access the application**
   - Frontend: `http://localhost:5173`
   - API gateway: `http://localhost:8080`
   - Eureka: `http://localhost:8761`
   - Keycloak: `http://localhost:8180`
   - RabbitMQ: `http://localhost:15672`
   - MinIO: `http://localhost:9001`

 **Demo accounts**

| Role | Username | Password |
| :--- | :--- | :--- |
| Farmer | `agriculteur` | `agriculteur` |
| Agronomist | `agronome` | `agronome` |
| Administrator | `admin` | `admin` |

### Demo Video

[![Watch the OLV-2 demo video](./docs/demo/olv2-demo-cover.png)](./docs/demo/olv2-demo.mp4)

*Click the image to watch the video (2 min 49 s).*


## Contributing

We welcome contributions to OLV-2! Please follow these steps:

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Push to the branch
5. Open a Pull Request


## Contact

For any questions, feedback, or support, feel free to reach out:

### Team:
- Youssef Ouizza
- Nabil Boudarine
- Fatima Zohra Ait Boutargante

### Email:
- [nabilboudarine@gmail.com](mailto:nabilboudarine@gmail.com)


## License

This project was developed in an academic context at EMSI Marrakech. No open-source licence is defined.


**OLV-2** - Early Detection, Expert Validation, Lasting Protection for Olive Groves
