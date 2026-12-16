"""Evaluate the photo endpoint's detector with locally supplied labelled images."""
from __future__ import annotations

import argparse
import csv
import sys
from collections import Counter
from itertools import groupby
from pathlib import Path
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from app.image_pipeline import MAX_IMAGE_BYTES, ImagePipeline, NoFaceError, PhotoError
from app.pipeline import VideoPipeline

GROUPS = ("real", "manipulated", "generated")
EXTENSIONS = {".jpg", ".jpeg", ".png"}


def roc_auc(scores: list[tuple[float, bool]]) -> float | None:
    positives = sum(label for _, label in scores)
    negatives = len(scores) - positives
    if not positives or not negatives:
        return None
    correctly_ordered = 0.0
    lower_negatives = 0
    for _, tied in groupby(sorted(scores), key=lambda result: result[0]):
        labels = [label for _, label in tied]
        tied_positives = sum(labels)
        tied_negatives = len(labels) - tied_positives
        correctly_ordered += tied_positives * (lower_negatives + tied_negatives / 2)
        lower_negatives += tied_negatives
    return correctly_ordered / (positives * negatives)


def ratio(numerator: int, denominator: int) -> str:
    return f"{numerator / denominator:.4f} ({numerator}/{denominator})" if denominator else "unavailable"


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, nargs="?", default=ROOT / "eval_images")
    parser.add_argument("--output", type=Path, default=ROOT / "eval_images" / "results.csv")
    args = parser.parse_args()
    missing = [group for group in GROUPS if not (args.folder / group).is_dir()]
    if missing:
        parser.error(f"missing group directories: {', '.join(missing)}")
    files = [(group, path) for group in GROUPS for path in sorted((args.folder / group).rglob("*"))
             if path.is_file() and path.suffix.lower() in EXTENSIONS]
    if not files:
        parser.error("no JPG or PNG files found in the group directories")
    weights = ROOT / "weights" / "final_999_DeepFakeClassifier_tf_efficientnet_b7_ns_0_23"
    if not weights.is_file():
        parser.error("DFDC checkpoint is missing")

    scored: list[tuple[float, bool]] = []
    totals: Counter[str] = Counter()
    predicted_fake: Counter[str] = Counter()
    skipped: Counter[str] = Counter()
    correct = 0
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix="deepshield-eval-") as directory:
        pipeline = ImagePipeline(VideoPipeline(weights, Path(directory)))
        if not pipeline.video.model.spatial.has_dfdc_head:
            parser.error("DFDC classifier head did not load")
        with args.output.open("w", newline="", encoding="utf-8") as output:
            writer = csv.writer(output)
            writer.writerow(["file", "group", "face_count", "fake_probability", "prediction", "error"])
            for group, path in files:
                relative = path.relative_to(args.folder).as_posix()
                try:
                    if path.stat().st_size > MAX_IMAGE_BYTES:
                        raise PhotoError("Image exceeds 50 MB")
                    result = pipeline.analyze_image(path)
                except PhotoError as error:
                    no_face = isinstance(error, NoFaceError)
                    skipped["no face" if no_face else "other"] += 1
                    writer.writerow([relative, group, 0 if no_face else "", "", "", str(error)])
                    continue
                metrics = result["metrics"]
                probability = max(metrics["frameScores"].values())
                fake = group != "real"
                predicted = result["prediction"] == "FAKE"
                correct += int(fake == predicted)
                totals[group] += 1
                predicted_fake[group] += int(predicted)
                scored.append((probability, fake))
                writer.writerow([relative, group, metrics["facesAnalyzed"], probability, result["prediction"], ""])

    auc = roc_auc(scored)
    print(f"Input size: {pipeline.input_size}; threshold: {pipeline.threshold}")
    print(f"Scored: {len(scored)}/{len(files)}")
    print(f"Accuracy: {ratio(correct, len(scored))}")
    print(f"ROC AUC: {auc:.4f}" if auc is not None else "ROC AUC: unavailable")
    for group in GROUPS:
        metric = "False positive rate" if group == "real" else "Detection rate"
        print(f"{metric} ({group}): {ratio(predicted_fake[group], totals[group])}")
    print(f"Skipped because of no face: {skipped['no face']}")
    print(f"Skipped for other photo errors: {skipped['other']}")


if __name__ == "__main__":
    main()
