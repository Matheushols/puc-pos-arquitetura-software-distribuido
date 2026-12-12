# Section 21.4, in two stages like the Java images: dependencies are built apart, the runtime has no compiler.
FROM python:3.12-slim AS build
ENV PIP_DISABLE_PIP_VERSION_CHECK=1
WORKDIR /src
RUN python -m venv /opt/venv
ENV PATH="/opt/venv/bin:$PATH"
COPY pyproject.toml .
COPY app ./app
RUN pip install --no-cache-dir . \
    && opentelemetry-bootstrap --action=install

FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1 PATH="/opt/venv/bin:$PATH"
# The system libraries WeasyPrint needs to lay out and render the PDF, and a font with Portuguese accents.
RUN apt-get update && apt-get install -y --no-install-recommends \
      libpango-1.0-0 libpangoft2-1.0-0 libharfbuzz-subset0 fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/*
RUN useradd --create-home --uid 10001 trilha
COPY --from=build /opt/venv /opt/venv
WORKDIR /app
COPY app ./app
USER trilha
EXPOSE 8000
HEALTHCHECK --interval=10s --timeout=3s --retries=12 --start-period=20s \
  CMD ["python", "-c", "import urllib.request; urllib.request.urlopen('http://localhost:8000/health')"]
CMD ["opentelemetry-instrument", "uvicorn", "app.api:app", "--host", "0.0.0.0", "--port", "8000"]
