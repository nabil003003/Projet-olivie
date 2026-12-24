"""
Entraînement reproductible de ViT-Tiny (régime partiel : blocks.11 + norm + head)
sur le CNN Olive Dataset local (../projet maching learning v2/data).

Paramètres fidèles à Rapport_OLV2_v4.pdf :
- Architecture  : vit_tiny_patch16_224 (timm, pré-entraîné ImageNet)
- Régime        : partiel (blocks.11 + norm + head dégelés) -> rapide même sur CPU
- Optimiseur    : Adam (lr = 3e-4) — meilleur résultat grille section 4.4 (96,83 % Macro-F1)
- Poids classes : [1.257, 1.257, 0.710] pour [Healthy, aculus_olearius, olive_peacock_spot]
- Calibration   : ajustement de la température T sur les logits de validation
- Sortie        : weights/vit_tiny_olive.pt
"""

import argparse
from pathlib import Path

import numpy as np
import timm
import torch
import torch.nn as nn
from PIL import Image
from scipy.optimize import minimize_scalar
from sklearn.metrics import f1_score
from timm.data import create_transform, resolve_model_data_config
from torch.utils.data import DataLoader, Dataset

CLASSES = ["Healthy", "aculus_olearius", "olive_peacock_spot"]
CLASS_WEIGHTS = [1.257, 1.257, 0.710]


class OliveFolderDataset(Dataset):
    def __init__(self, split_dir: Path, transform):
        self.samples = []
        self.transform = transform
        for idx, cls in enumerate(CLASSES):
            cls_dir = split_dir / cls
            if not cls_dir.exists():
                continue
            for img_path in sorted(cls_dir.iterdir()):
                if img_path.suffix.lower() in {".jpg", ".jpeg", ".png"}:
                    self.samples.append((img_path, idx))

    def __len__(self):
        return len(self.samples)

    def __getitem__(self, idx):
        path, label = self.samples[idx]
        img = Image.open(path).convert("RGB")
        return self.transform(img), label


def fit_temperature(logits: np.ndarray, labels: np.ndarray) -> float:
    logits_t = torch.tensor(logits, dtype=torch.float32)
    labels_t = torch.tensor(labels, dtype=torch.long)
    criterion = nn.CrossEntropyLoss()

    def nll(temp: float) -> float:
        return float(criterion(logits_t / temp, labels_t).item())

    res = minimize_scalar(nll, bounds=(0.1, 5.0), method="bounded")
    return float(res.x)


@torch.inference_mode()
def evaluate(model, loader, device):
    model.eval()
    all_logits, all_labels = [], []
    for x, y in loader:
        x = x.to(device)
        out = model(x)
        all_logits.append(out.cpu().numpy())
        all_labels.append(y.numpy())
    logits = np.concatenate(all_logits, axis=0)
    labels = np.concatenate(all_labels, axis=0)
    preds = logits.argmax(axis=1)
    macro_f1 = f1_score(labels, preds, average="macro")
    return macro_f1, logits, labels


def main():
    parser = argparse.ArgumentParser(description="Fine-tuning ViT-Tiny OLV-2")
    default_data = Path(__file__).resolve().parents[2] / "projet maching learning v2" / "data"
    parser.add_argument("--data-dir", type=Path, default=default_data)
    parser.add_argument("--epochs", type=int, default=6)
    parser.add_argument("--batch-size", type=int, default=32)
    parser.add_argument("--lr", type=float, default=3e-4)
    parser.add_argument("--out", type=Path, default=Path(__file__).parent / "weights" / "vit_tiny_olive.pt")
    args = parser.parse_args()

    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"[OLV-2] Device: {device} | Dataset: {args.data_dir}")

    model = timm.create_model("vit_tiny_patch16_224", pretrained=True, num_classes=len(CLASSES), drop_rate=0.2)

    # Régime partiel : geler tout sauf blocks.11, norm et head
    for name, param in model.named_parameters():
        trainable = name.startswith(("blocks.11", "norm", "head"))
        param.requires_grad = trainable

    data_cfg = resolve_model_data_config(model)
    train_tf = create_transform(**data_cfg, is_training=True)
    eval_tf = create_transform(**data_cfg, is_training=False)

    train_ds = OliveFolderDataset(args.data_dir / "train", train_tf)
    val_ds = OliveFolderDataset(args.data_dir / "validation", eval_tf)
    test_ds = OliveFolderDataset(args.data_dir / "test", eval_tf)
    print(f"[OLV-2] Splits -> train={len(train_ds)}, val={len(val_ds)}, test={len(test_ds)}")

    train_loader = DataLoader(train_ds, batch_size=args.batch_size, shuffle=True, num_workers=0)
    val_loader = DataLoader(val_ds, batch_size=args.batch_size, shuffle=False, num_workers=0)
    test_loader = DataLoader(test_ds, batch_size=args.batch_size, shuffle=False, num_workers=0)

    model.to(device)
    criterion = nn.CrossEntropyLoss(weight=torch.tensor(CLASS_WEIGHTS, dtype=torch.float32, device=device))
    optimizer = torch.optim.Adam(filter(lambda p: p.requires_grad, model.parameters()), lr=args.lr)

    best_f1 = -1.0
    best_state = None
    best_val_logits, best_val_labels = None, None

    for epoch in range(1, args.epochs + 1):
        model.train()
        running_loss = 0.0
        for x, y in train_loader:
            x, y = x.to(device), y.to(device)
            optimizer.zero_grad()
            loss = criterion(model(x), y)
            loss.backward()
            optimizer.step()
            running_loss += loss.item() * x.size(0)

        val_f1, val_logits, val_labels = evaluate(model, val_loader, device)
        print(f"Epoch {epoch}/{args.epochs} | train_loss={running_loss / len(train_ds):.4f} | val_macro_f1={val_f1:.4f}")
        if val_f1 > best_f1:
            best_f1 = val_f1
            best_state = {k: v.cpu().clone() for k, v in model.state_dict().items()}
            best_val_logits, best_val_labels = val_logits, val_labels

    model.load_state_dict(best_state)
    temperature = fit_temperature(best_val_logits, best_val_labels)
    test_f1, _, _ = evaluate(model, test_loader, device)
    print(f"[OLV-2] Best val Macro-F1={best_f1:.4f} | Test Macro-F1={test_f1:.4f} | T={temperature:.4f}")

    args.out.parent.mkdir(parents=True, exist_ok=True)
    torch.save(
        {
            "model_state_dict": best_state,
            "classes": CLASSES,
            "temperature": temperature,
            "model_version": "vit_tiny_patch16_224-olive-v1",
            "val_macro_f1": best_f1,
            "test_macro_f1": test_f1,
        },
        args.out,
    )
    print(f"[OLV-2] Checkpoint sauvegardé dans : {args.out}")


if __name__ == "__main__":
    main()
