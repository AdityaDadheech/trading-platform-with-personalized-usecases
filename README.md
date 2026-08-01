# Trading Platform

A full-stack market data platform for Indian equity markets built on Spring Boot, Kafka, TimescaleDB, and React.

---

## Architecture

```
Zerodha Kite Connect (WebSocket + REST)
            │
    ┌───────▼────────┐
    │ trading-kite-  │  Auth · WebSocket lifecycle
    │ client         │  Historical fetch · Instrument registry
    └───────┬────────┘
            │ ticks
    ┌───────▼────────┐
    │ trading-       │  Normalize · resolve symbol
    │ ingestion      │  Publish to Kafka
    └───────┬────────┘
            │
       ┌────▼─────────────────┐
       │      Kafka           │  trading.ticks (3 partitions)
       └────┬─────────────────┘
            │                 │
    ┌───────▼──────┐  ┌───────▼──────────┐
    │ trading-     │  │ trading-market-  │
    │ aggregator   │  │ api              │
    │              │  │                  │
    │ 1m/5m/15m    │  │ Redis cache LTP  │
    │ candle build │  │ WebSocket push   │
    └───────┬──────┘  └───────┬──────────┘
            │                 │
    ┌───────▼─────────────────▼──────────┐
    │         TimescaleDB + Redis        │
    └────────────────────────────────────┘
                      │
    ┌─────────────────▼──────────────────┐
    │         React Dashboard            │
    │  Candlestick · EMA · Range levels  │
    └────────────────────────────────────┘
```

---

## Modules

| Module | Responsibility |
|--------|---------------|
| `trading-common` | Shared DTOs, enums, Kafka topic constants |
| `trading-kite-client` | Kite Connect SDK wrapper — auth, WebSocket, historical API, instrument registry (63,947 instruments) |
| `trading-ingestion` | Consumes WebSocket ticks, normalizes, publishes to Kafka |
| `trading-aggregator` | Builds OHLCV candles from Kafka ticks, historical sync, daily 8:30 AM scheduler |
| `trading-market-api` | Spring Boot app — REST API, WebSocket broadcast, range calculator |
| `trading-ui` | React + Vite dashboard |

---

## Stack

**Backend:** Java 21 · Spring Boot 3.2 · Apache Kafka · Spring Data Redis  
**Database:** TimescaleDB (PostgreSQL 16 with time-series extension)  
**Cache:** Redis 7  
**Frontend:** React 18 · Vite · TradingView Lightweight Charts  
**Infrastructure:** Docker Compose  
**Broker API:** Zerodha Kite Connect v4.0.0

---

## Prerequisites

| Tool | Version |
|------|---------|
| JDK | 21 |
| Maven | 3.9+ |
| Docker Desktop | Latest |
| Node.js | 20 LTS |

---

## Setup

### 1. Install Kite Connect SDK

The SDK is not on Maven Central. Install it to your local `.m2`:

```bash
mvn install:install-file \
  -Dfile=kiteconnect-4.0.0.jar \
  -DgroupId=com.zerodha \
  -DartifactId=kiteconnect \
  -Dversion=4.0.0 \
  -Dpackaging=jar
```

Download the JAR from: https://github.com/zerodhatech/javakiteconnect/releases

### 2. Start infrastructure

```bash
docker-compose up -d
```

Starts: TimescaleDB (5432) · Redis (6379) · Kafka (9092) · Kafka UI (8090)

### 3. Create Kafka topics

```bash
docker exec -it trading-kafka kafka-topics --create \
  --topic trading.ticks --bootstrap-server localhost:9092 \
  --partitions 3 --replication-factor 1

docker exec -it trading-kafka kafka-topics --create \
  --topic trading.ohlcv.candles --bootstrap-server localhost:9092 \
  --partitions 3 --replication-factor 1

docker exec -it trading-kafka kafka-topics --create \
  --topic trading.instruments --bootstrap-server localhost:9092 \
  --partitions 1 --replication-factor 1
```

### 4. Configure credentials

Create `trading-market-api/src/main/resources/application-dev.yml`:

```yaml
kite:
  api-key: YOUR_API_KEY
  api-secret: YOUR_API_SECRET

spring:
  jpa:
    hibernate:
      ddl-auto: none

logging:
  level:
    com.trading: DEBUG
```

Get your API key and secret from: https://developers.kite.trade

> **Note:** This file is gitignored. Never commit credentials.

### 5. Build

```bash
mvn clean install -DskipTests
```

### 6. Run backend

In IntelliJ: Run `TradingPlatformApplication` with active profile `dev`

Or via Maven:
```bash
cd trading-market-api
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### 7. Authenticate with Kite

Open in browser:
```
http://localhost:8080/api/v1/auth/login
```

Log in with your Zerodha credentials. After successful login you are redirected back to the UI and the WebSocket tick stream starts automatically.

> The access token expires daily at 6:00 AM IST. Re-login each morning before market open.

### 8. Run frontend

```bash
cd trading-ui
npm install
npm run dev
```

Open: http://localhost:5173

---

## Sync Historical Data

After first login, populate the database with historical OHLCV data:

```bash
# 10 years of daily candles — NIFTY 50
curl -X POST "http://localhost:8080/api/v1/historical/sync/256265/full?interval=day&days=3650"

# 10 years of daily candles — BANKNIFTY
curl -X POST "http://localhost:8080/api/v1/historical/sync/260105/full?interval=day&days=3650"

# 60 days of 1-minute candles — NIFTY 50
curl -X POST "http://localhost:8080/api/v1/historical/sync/256265/full?interval=minute&days=60"

# 60 days of 1-minute candles — BANKNIFTY
curl -X POST "http://localhost:8080/api/v1/historical/sync/260105/full?interval=minute&days=60"
```

The daily scheduler at 8:30 AM IST keeps data fresh automatically after initial sync.

---

## REST API Reference

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/auth/login` | Redirect to Kite login |
| GET | `/api/v1/auth/status` | Authentication + WebSocket status |
| GET | `/api/v1/ohlcv/{token}?interval=minute&limit=375` | Latest N candles |
| GET | `/api/v1/ohlcv/{token}/range?interval=day&from=&to=` | Candles in date range |
| GET | `/api/v1/range` | VIX-based daily + weekly ranges for NIFTY and BANKNIFTY |
| GET | `/api/v1/quote/{token}` | Latest tick from Redis |
| GET | `/api/v1/watchlist` | Get watchlist |
| POST | `/api/v1/watchlist/{token}` | Add to watchlist |
| DELETE | `/api/v1/watchlist/{token}` | Remove from watchlist |
| GET | `/api/v1/instruments/search?q=RELIANCE` | Search instruments |
| POST | `/api/v1/instruments/watchlist/{token}?syncHistory=true` | Add + auto-sync history |
| POST | `/api/v1/historical/sync/{token}?interval=minute&days=5` | Manual historical sync |
| POST | `/api/v1/historical/sync/{token}/full?interval=day&days=3650` | Full history sync (chunked) |
| WS | `/ws/ticks` | Live tick stream |

### Common instrument tokens

| Token | Instrument |
|-------|-----------|
| 256265 | NIFTY 50 |
| 260105 | NIFTY BANK |
| 264969 | India VIX |
| 408065 | RELIANCE |
| 738561 | INFY |
| 341249 | TCS |

---

## WebSocket Protocol

Connect to `ws://localhost:8080/ws/ticks`

**Subscribe:**
```json
{ "action": "subscribe", "tokens": [256265, 260105] }
```

**Unsubscribe:**
```json
{ "action": "unsubscribe", "tokens": [256265] }
```

**Incoming tick:**
```json
{
  "instrumentToken": 256265,
  "tradingSymbol": "NIFTY 50",
  "lastPrice": 24183.40,
  "openPrice": 24062.00,
  "highPrice": 24220.35,
  "lowPrice": 24069.05
}
```

---

## Database

TimescaleDB runs on port 5432.

```
Host:     localhost
Port:     5432
Database: tradingdb
Username: trading
Password: trading123
```

Key tables:

| Table | Description |
|-------|-------------|
| `ohlcv_candles` | TimescaleDB hypertable — all OHLCV data partitioned by time |
| `instruments` | NSE/NFO instrument master list |
| `watchlist` | Saved instrument watchlist |

---

## Infrastructure

| Service | Port | URL |
|---------|------|-----|
| Spring Boot API | 8080 | http://localhost:8080 |
| React UI | 5173 | http://localhost:5173 |
| Kafka UI | 8090 | http://localhost:8090 |
| TimescaleDB | 5432 | — |
| Redis | 6379 | — |

---

## Notes

- Kite Connect WebSocket only connects during market hours (9:00–15:30 IST, Mon–Fri). `400 Bad Request` outside these hours is expected.
- The `trading-ingestion` module requires `trading-kite-client` on the classpath. Both are bundled into `trading-market-api` as dependencies.
- Minute-level historical data is limited to 60 days by the Kite Connect API.
- The `InstrumentRegistry` loads all 63,947 NSE/NFO instruments into memory at startup. This is intentional — O(1) token-to-symbol resolution on the tick processing hot path.
