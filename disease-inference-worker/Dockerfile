FROM python:3.11-slim
WORKDIR /app

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1

RUN pip install --no-cache-dir --only-binary :all: \
        torch==2.16.0+cpu torchvision==0.29.2+cpu \
        --index-url https://download.pytorch.org/whl/cpu

COPY requirements.txt .
RUN pip install --no-cache-dir --only-binary :all: -r requirements.txt \
    && useradd --create-home --shell /bin/sh app

COPY --chown=app:app app.py .
COPY --chown=app:app weights ./weights

USER app
EXPOSE 8000
CMD ["uvicorn", "app:app", "--host", "0.0.0.0", "--port", "8000"]
