# Build context: the monorepo root, because the slice depends on pacotes/.
# Angular CLI 22 needs Node 24.15 or newer.
FROM node:24-alpine AS construcao
WORKDIR /mirante
COPY pacotes ./pacotes
COPY apps/clima-front/package.json apps/clima-front/package-lock.json apps/clima-front/
RUN cd apps/clima-front && npm ci --no-audit --no-fund
COPY apps/clima-front apps/clima-front
RUN cd apps/clima-front && npm run build

FROM nginx:1.29-alpine
ENV ENDERECO_DO_SERVICO=http://clima-servico:4203
COPY apps/clima-front/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=construcao /mirante/apps/clima-front/dist /usr/share/nginx/html
EXPOSE 4103
