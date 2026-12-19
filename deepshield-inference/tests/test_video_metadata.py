from threading import Lock
from types import SimpleNamespace

import numpy as np
import pytest
import torch

from app import pipeline


@pytest.mark.parametrize("timing_available", [True, False])
def test_video_metadata_is_additive(monkeypatch, tmp_path, timing_available):
    frames_read = []

    def timing(value):
        if not timing_available:
            raise ValueError("Missing decoder timing")
        return value

    class Reader:
        def __init__(self, _path):
            pass

        def __len__(self):
            return 20

        def __getitem__(self, index):
            frames_read.append(index)
            return SimpleNamespace(asnumpy=lambda: np.full((50, 90, 3), index, dtype=np.uint8))

        def get_avg_fps(self):
            return timing(24.0)

        def get_frame_timestamp(self, indices):
            assert indices == [0, 19]
            return timing([[0.0, 1 / 24], [19 / 24, 20 / 24]])

    monkeypatch.setattr(pipeline.decord, "VideoReader", Reader)
    video = pipeline.VideoPipeline.__new__(pipeline.VideoPipeline)
    video.model_lock = Lock()
    indices = list(range(0, 16, 2))

    def select_faces(frames, sampled):
        assert sampled == indices
        assert [frame[0, 0, 0] for frame in frames] == indices
        return [torch.zeros(3, 224, 224)], [sampled[0]]

    def analyze(crops, frame_numbers, frame_count, _report):
        assert crops.shape == (1, 3, 224, 224)
        assert frame_numbers == [0] and frame_count == len(indices)
        return {"confidence": 0.91, "metrics": {"framesAnalyzed": frame_count, "frameScores": {"0": 0.91}}}

    video._faces = select_faces
    video._analyze_crops = analyze
    result = video.analyze(tmp_path / "video.mp4")
    expected = {"frameCount": 20, "width": 90, "height": 50}
    if timing_available:
        expected.update(fps=24.0, durationSec=pytest.approx(20 / 24))
    assert frames_read == indices
    assert result == {"confidence": 0.91, "metrics": {"framesAnalyzed": len(indices),
                    "frameScores": {"0": 0.91}, "videoInfo": expected}}
