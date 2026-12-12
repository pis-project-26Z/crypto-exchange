# Monitoring Stack (Prometheus + Grafana + Loki + Alloy + Discord Alerts)

Stos obserwowalności dla Crypto Exchange wdrażany automatycznie przez Jenkinsa (etap `Deliver -> Deploy Monitoring` w `Jenkinsfile`), wpięty w sieć Dockera `crypto-exchange_default`.

## Składniki

* **Prometheus** (`127.0.0.1:9090`) — zbiera metryki z backendu (`backend:8080/actuator/prometheus`).
* **Loki** (`127.0.0.1:3100`) — magazyn logów z 7-dniową retencją (TSDB v13).
* **Grafana Alloy** — zbiera logi ze wszystkich kontenerów Dockera przez `/var/run/docker.sock` i wysyła je do Loki.
* **Grafana** (`127.0.0.1:3000`) — automatycznie provisionuje źródła danych (Prometheus, Loki), dashboard **Crypto Exchange — Overview**, reguły alertów i powiadomienia na Discorda.

## Wymagane sekrety w Jenkinsie (Secret text)

Przed pierwszym wdrożeniem z `main` dodaj w Jenkinsie (**Manage Jenkins → Credentials → System → Global credentials**):

* `crypto-exchange-grafana-password` — hasło użytkownika `admin` w Grafanie.
* `crypto-exchange-discord-webhook` — adres Discord Incoming Webhook (*Ustawienia kanału → Integracje → Webhooki → Nowy webhook*).

## Dostęp do Grafany i Prometheusa z VM (tunel SSH)

Wszystkie porty na VM są bindowane wyłącznie do `127.0.0.1`:

```bash
ssh -L 3000:localhost:3000 -L 9090:localhost:9090 pis-vm
```

* Grafana: `http://localhost:3000` (użytkownik `admin`, hasło z `crypto-exchange-grafana-password`)
* Prometheus: `http://localhost:9090`

## Alerty Discord

Provisionowane automatycznie z `grafana/provisioning/alerting/alert-rules.yaml`:

* **Backend Down** (`critical`) — backend nie odpowiada na `/actuator/prometheus` przez > 30s.
* **Binance WebSocket Disconnected** (`critical`) — `cryptoexchange_binance_ws_connected == 0` przez > 30s.
* **High HTTP 5xx Error Rate** (`warning`) — podwyższona liczba błędów 5xx (> 0.1 req/s przez 1m).
* **High JVM Heap Usage** (`warning`) — użycie sterty JVM > 85% przez 2m.

Aby przetestować integrację z Discordem od ręki, wejdź w Grafanie w **Alerting → Contact points → `discord-alerts` → Test**.

## Uruchomienie ręczne / lokalne (opcjonalnie)

```bash
cd monitoring
cp .env.example .env
# uzupełnij GRAFANA_ADMIN_PASSWORD oraz DISCORD_WEBHOOK_URL
docker compose up -d
```
