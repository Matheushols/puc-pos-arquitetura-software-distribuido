FROM python:3.11-slim
# Soda Core 3.x is Apache 2.0. Version 4 changed to a proprietary licence: do not upgrade.
RUN pip install --no-cache-dir soda-core-postgres==3.5.5 "setuptools<81" \
 && useradd -m soda
WORKDIR /soda
COPY configuracao.yml verificar.py ./
COPY regras/ regras/
USER soda
ENTRYPOINT ["python", "verificar.py"]
