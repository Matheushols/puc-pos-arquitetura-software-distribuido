FROM python:3.12-slim AS base
ARG SUPERCRONIC_VERSAO=v0.2.52
ARG TARGETARCH
# The same DuckDB as in go.mod: every process must open the same version of the DuckLake catalog.
RUN pip install --no-cache-dir dbt-core==1.12.8 dbt-duckdb==1.12.0 duckdb==2.0.1 pytz==2025.2
COPY docker/transformacao/supercronic.sha256 /tmp/
RUN python -c "import urllib.request as u; u.urlretrieve('https://github.com/aptible/supercronic/releases/download/${SUPERCRONIC_VERSAO}/supercronic-linux-${TARGETARCH}', '/tmp/supercronic-linux-${TARGETARCH}')" \
 && cd /tmp && grep "linux-${TARGETARCH}$" supercronic.sha256 | sha256sum -c - \
 && install -m 755 "supercronic-linux-${TARGETARCH}" /usr/local/bin/supercronic && rm /tmp/supercronic*
# The extensions go inside the image: nothing is downloaded when it runs.
RUN python -c "import duckdb; c = duckdb.connect(config={'extension_directory': '/opt/duckdb'}); [c.execute('INSTALL ' + e) for e in ('ducklake', 'httpfs', 'postgres')]" \
 && useradd -m dbt && install -d -o dbt -g dbt /saida
COPY docker/transformacao/crontab /etc/pedal/crontab
COPY --chmod=755 docker/transformacao/dbt docker/transformacao/iniciar.sh /opt/pedal/
COPY transformacao/ /dbt/
ENV PATH=/opt/pedal:/usr/local/bin:/usr/bin:/bin DUCKDB_EXTENSOES=/opt/duckdb \
    DBT_PROFILES_DIR=/dbt DBT_TARGET_PATH=/saida DBT_LOG_PATH=/tmp/logs DBT_SEND_ANONYMOUS_USAGE_STATS=false \
    TZ=America/Recife PYTHONDONTWRITEBYTECODE=1
USER dbt
WORKDIR /dbt
CMD ["iniciar.sh"]

# docker build --target testes: the same image with pytest. Each test has its own DuckLake, so they run in parallel.
FROM base AS testes
USER root
RUN pip install --no-cache-dir pytest==8.4.2 pytest-xdist==3.8.0
USER dbt
CMD ["python", "-m", "pytest", "-q", "-n", "8", "-p", "no:cacheprovider", "testes"]

FROM base
