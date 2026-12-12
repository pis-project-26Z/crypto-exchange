# Monitoring Stack (Prometheus + Grafana + Loki + Alloy + Discord Alerts)

Stos obserwowalności dla Crypto Exchange uruchamiany na VM obok aplikacji (`deploy/compose.yaml`), wpięty w sieć Dockera `crypto-exchange_default`.

## Składniki

* **Prometheus** (`127.0.0.1:9090`) — zbiera metryki z backendu (`backend:8080/actuator/prometheus`).
* **Loki** (`127.0.0.1:3100`) — magazyn logów z 7-dniową retencją (TSDB v13).
* **Grafana Alloy** — zbiera logi z kontenerów Dockera przez `/var/run/docker.sock` i wysyła je do Loki.
* **Grafana** (`127.0.0.1:3000`) — automatycznie provisionuje źródła danych (Prometheus, Loki), dashboard **Crypto Exchange — Overview**, reguły alertów i powiadomienia na Discorda.

## Uruchomienie na VM

1. Upewnij się, że aplikacja (i sieć `crypto-exchange_default`) już działa na VM (`docker network inspect crypto-exchange_default`).
2. Skopiuj plik przykładowy i wklej swój **Discord Webhook URL** (na Discordzie: *Ustawienia kanału → Integracje → Webhooki → Nowy webhook*):
   ```bash
   cd ~/monitoring
   cp .env.example .env
   ```
3. Uruchom stos:
   ```bash
   docker compose up -d
   ```
4. Dostęp z lokalnej przeglądarki przez tunel SSH (porty są bindowane do `127.0.0.1`):
   ```bash
   ssh -L 3000:localhost:3000 -L 9090:localhost:9090 pis-vm
   ```
   * Grafana: `http://localhost:3000`
   * Prometheus: `http://localhost:9090`

## Alerty Discord

Provisionowane automatycznie w `grafana/provisioning/alerting/alert-rules.yaml`:

* **Backend Down** (`critical`) — backend nie odpowiada na `/actuator/prometheus` przez > 30s.
* **Binance WebSocket Disconnected** (`critical`) — `cryptoexchange_binance_ws_connected == 0` przez > 30s.
* **High HTTP 5xx Error Rate** (`warning`) — podwyższona liczba błędów 5xx (> 0.1 req/s przez 1m).
* **High JVM Heap Usage** (`warning`) — użycie sterty JVM > 85% przez 2m.

Po zmianie `DISCORD_WEBHOOK_URL` w `~/monitoring/.env` przeładuj Grafanę:
```bash
docker compose up -d grafana
```
Aby przetestować integrację z Discordem od ręki, wejdź w Grafanie w **Alerting → Contact points → `discord-alerts` → Test**.
