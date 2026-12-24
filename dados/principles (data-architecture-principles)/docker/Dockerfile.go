FROM golang:1.23-alpine AS build
ARG SERVICO
WORKDIR /src
COPY go.work go.work.sum* ./
COPY servicos/ servicos/
RUN --mount=type=cache,target=/go/pkg/mod --mount=type=cache,target=/root/.cache/go-build \
    CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /out/app ./servicos/${SERVICO}/cmd/${SERVICO}

FROM gcr.io/distroless/static-debian12:nonroot
COPY --from=build /out/app /app
USER nonroot
EXPOSE 8080
ENTRYPOINT ["/app"]
