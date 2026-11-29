# Build context: the monorepo root, because the slice depends on pacotes/.
FROM node:24-alpine AS construcao
WORKDIR /mirante
COPY pacotes ./pacotes
COPY apps/acervo-front/package.json apps/acervo-front/package-lock.json apps/acervo-front/
RUN cd apps/acervo-front && npm ci --no-audit --no-fund
COPY apps/acervo-front apps/acervo-front
RUN cd apps/acervo-front && npm run build

FROM nginx:1.29-alpine
ENV ENDERECO_DO_SERVICO=http://acervo-servico:4201
COPY apps/acervo-front/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=construcao /mirante/apps/acervo-front/dist /usr/share/nginx/html
EXPOSE 4101
