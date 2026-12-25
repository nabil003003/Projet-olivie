"""
OLV-2 Disease Inference Worker (FastAPI + PyTorch + timm ViT-Tiny)
------------------------------------------------------------------
- Architecture : vit_tiny_patch16_224 (timm)
- Classes      : Healthy, aculus_olearius, olive_peacock_spot
- Calibration  : Temperature Scaling (T = 0.828 par défaut, issu de Rapport_OLV2_v4.pdf)
- Abstention   : Seuil de confiance >= 0.95 -> AUTOMATIQUE, sinon ABSTENTION (revue humaine prioritaire)
"""

import io
import os
import time
from pathlib import Path
from typing import Dict

import timm
import torch
from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from PIL import Image
from timm.data import create_transform, resolve_model_data_config

MODEL_NAME = "vit_tiny_patch16_224"
DEFAULT_CLASSES = ["Healthy", "aculus_olearius", "olive_peacock_spot"]
DEFAULT_TEMPERATURE = float(os.getenv("OLV2_TEMPERATURE", "0.828"))
ABSTENTION_THRESHOLD = float(os.getenv("OLV2_ABSTENTION_THRESHOLD", "0.95"))
WEIGHTS_PATH = Path(os.getenv("OLV2_WEIGHTS_PATH", Path(__file__).parent / "weights" / "vit_tiny_olive.pt"))

app = FastAPI(
    title="OLV-2 Disease Inference Worker (ViT-Tiny)",
    description="Service d'inférence IA calibrée par température pour le diagnostic des maladies foliaires de l'olivier.",
    version="1.0.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


class OliveViTClassifier:
    def __init__(self) -> None:
        self.device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
        self.classes = list(DEFAULT_CLASSES)
        self.temperature = DEFAULT_TEMPERATURE
        self.model_version = f"{MODEL_NAME}-olive-v1"
        self.weights_status = "pretrained_imagenet_head_untrained"

        self.model = timm.create_model(
            MODEL_NAME,
            pretrained=not WEIGHTS_PATH.exists(),
            num_classes=len(self.classes),
            drop_rate=0.2,
        )

        if WEIGHTS_PATH.exists():
            checkpoint = torch.load(WEIGHTS_PATH, map_location=self.device, weights_only=True)
            if isinstance(checkpoint, dict) and "model_state_dict" in checkpoint:
                self.model.load_state_dict(checkpoint["model_state_dict"])
                self.temperature = float(checkpoint.get("temperature", DEFAULT_TEMPERATURE))
                self.classes = list(checkpoint.get("classes", DEFAULT_CLASSES))
                self.model_version = str(checkpoint.get("model_version", self.model_version))
            else:
                self.model.load_state_dict(checkpoint)
            self.weights_status = f"fine_tuned_loaded ({WEIGHTS_PATH.name})"

        self.model.to(self.device)
        self.model.eval()

        data_cfg = resolve_model_data_config(self.model)
        self.transform = create_transform(**data_cfg, is_training=False)

    @torch.inference_mode()
    def predict(self, image: Image.Image) -> Dict:
        start = time.perf_counter()
        tensor = self.transform(image.convert("RGB")).unsqueeze(0).to(self.device)
        logits = self.model(tensor).squeeze(0)

        # Calibration par température (Guo et al., 2017 — T = 0.828 sur validation)
        calibrated_probs = torch.softmax(logits / self.temperature, dim=0).cpu().tolist()

        probs_map = {
            cls: round(float(prob), 6)
            for cls, prob in zip(self.classes, calibrated_probs)
        }
        best_idx = int(torch.argmax(logits).item())
        predicted_class = self.classes[best_idx]
        confidence = round(float(calibrated_probs[best_idx]), 6)

        status = "AUTOMATIQUE" if confidence >= ABSTENTION_THRESHOLD else "ABSTENTION"
        elapsed_ms = int((time.perf_counter() - start) * 1000)

        return {
            "predicted_class": predicted_class,
            "confidence": confidence,
            "probabilities": probs_map,
            "status": status,
            "temperature": round(self.temperature, 4),
            "abstention_threshold": ABSTENTION_THRESHOLD,
            "model_version": self.model_version,
            "weights_status": self.weights_status,
            "inference_time_ms": elapsed_ms,
        }


classifier = OliveViTClassifier()


@app.get("/health")
def health():
    return {
        "status": "UP",
        "model": MODEL_NAME,
        "model_version": classifier.model_version,
        "weights_status": classifier.weights_status,
        "device": str(classifier.device),
        "classes": classifier.classes,
        "temperature": classifier.temperature,
        "abstention_threshold": ABSTENTION_THRESHOLD,
    }


@app.post("/predict")
async def predict(file: UploadFile = File(...)):
    content = await file.read()
    if not content:
        raise HTTPException(status_code=400, detail="Fichier image vide.")
    try:
        image = Image.open(io.BytesIO(content))
    except Exception as exc:
        raise HTTPException(status_code=400, detail=f"Image invalide : {exc}") from exc

    return classifier.predict(image)
