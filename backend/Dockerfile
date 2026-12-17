# Backend Bin Locator. Docker opsional (docs/tech.md §6.1); cara utama tetap `go run ./cmd/server`.
# modernc.org/sqlite adalah pure Go, jadi build tanpa CGO dan image akhir tidak butuh libc.

FROM golang:1.26-alpine AS build
WORKDIR /src
COPY go.mod go.sum ./
RUN go mod download
COPY . .
RUN CGO_ENABLED=0 go build -trimpath -ldflags="-s -w" -o /out/server ./cmd/server

FROM alpine:3.22
RUN apk add --no-cache ca-certificates tzdata wget \
    && adduser -D -H -u 10001 app \
    && mkdir -p /app/data && chown app:app /app/data
WORKDIR /app
COPY --from=build /out/server /app/server
USER app
ENV PORT=3000 \
    DB_FILE=/app/data/bin-locator.db
EXPOSE 3000
VOLUME ["/app/data"]
HEALTHCHECK --interval=10s --timeout=3s --start-period=5s --retries=5 \
    CMD wget -qO- "http://127.0.0.1:${PORT}/api/v1/health" >/dev/null || exit 1
ENTRYPOINT ["/app/server"]
