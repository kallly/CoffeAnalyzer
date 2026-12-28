# Construire depuis la racine du dépôt : docker build -f server/Dockerfile .
FROM python:3.13-slim
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1 CATALOG_DIR=/app/catalog DATA_DIR=/data
WORKDIR /app
COPY server/requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt \
 && useradd --uid 10001 --no-create-home coffee && mkdir /data && chown coffee /data
COPY LICENSE.md NOTICE.md ./
COPY catalog catalog
COPY server/coffee_server coffee_server
USER coffee
VOLUME /data
EXPOSE 8420
HEALTHCHECK --interval=60s --timeout=5s --start-period=20s CMD ["python", "-c", "import urllib.request as u; u.urlopen('http://127.0.0.1:8420/api/health', timeout=4)"]
CMD ["uvicorn", "coffee_server.main:create_app", "--factory", "--host", "0.0.0.0", "--port", "8420", "--no-server-header"]
