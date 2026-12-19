FROM python:3.11-slim
WORKDIR /service
RUN apt-get update && apt-get install -y --no-install-recommends ffmpeg && rm -rf /var/lib/apt/lists/*
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
RUN mkdir -p weights heatmaps
EXPOSE 8000
CMD ["sh", "-c", "exec uvicorn app.main:app --host \"${INFERENCE_HOST:-0.0.0.0}\" --port 8000"]
