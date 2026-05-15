# Lab Redis: Sistema de Inventario + Rate Limiting API

Proyecto de laboratorio con Java 21, Maven, Spring Boot y Redis Cluster en Docker.

## Objetivos implementados

- Cache de productos con Redis (`@Cacheable`)
- Session storage distribuido (Spring Session + Redis)
- Rate limiting por API Key (100 req/min)
- Distributed lock para reserva de stock (Redisson)
- Leaderboard de productos mas vistos (Redis Sorted Set)

## Stack

- Java 21
- Maven
- Spring Boot 3.5
- Redis 7 (cluster)
- Docker Compose

## Elementos Importantes

| Archivo | Rol | Redis usado | Feature principal | Riesgo si falla |
|---|---|---|---|---|
| RedisLabApplication.java | Arranque de Spring Boot y activación de caché | Integración general | Base de la app | La caché puede quedar deshabilitada |
| RedisConfig.java | Configura Redisson, CacheManager y sesión Redis | Cluster, cache, session, lock | Configuración central Redis | Lock/cache/sesión no funcionan o funcionan mal |
| StartupRedisReset.java | Limpieza al arranque si está habilitado | Keys flush | Entorno demo reproducible | Datos viejos contaminan pruebas |
| ApiKeyRateLimitFilter.java | Valida API key y corta requests por límite | Contador por key | Rate limiting | Sin control de abuso, o bloqueos incorrectos |
| RateLimitService.java | Script Lua atómico INCR+EXPIRE | String + TTL | Rate limiting | Condiciones de carrera y conteos inconsistentes |
| ProductController.java | Endpoints de productos | Acceso vía service | Cache de productos | API de productos no disponible |
| ProductService.java | Lectura cacheada y registro de vistas | Cache key products, actualización de ranking | Cache + vistas | Latencia alta o leaderboard no refleja visitas |
| LeaderboardService.java | Incrementa score y devuelve top N | Sorted Set | Leaderboard | Ranking incorrecto o sin orden por score |
| LeaderboardController.java | Endpoint de consulta top | Lectura ZSET vía service | Leaderboard | No se puede consultar ranking |
| StockService.java | Reserva de stock con lock distribuido | Value + lock Redisson | Lock de inventario | Sobreventa y race conditions |
| ReservationController.java | Endpoints de reserva y stock actual | Acceso vía service | Reserva de stock | No hay operación transaccional de reserva |
| SessionController.java | Incrementa visits en HttpSession | Spring Session Redis | Sesión distribuida | Estado de sesión inconsistente entre nodos |
| ProductCatalog.java | Catálogo in-memory para demo | No directo | Fuente de datos demo | Sin datos base para pruebas |
| Product.java | Modelo de dominio | No directo | Contrato de producto | Errores de serialización o payload |
| ReserveRequest.java | Entrada de reserva con validación | No directo | API de reserva | Entradas inválidas no controladas |
| ReserveResponse.java | Salida de reserva | No directo | Respuesta de negocio | Cliente sin contexto de resultado |


| Otros elementos importantes | Rol | Importancia |
|---|---|---|
| application.yml | Config de cluster, sesión, rate limit, keys, reset | Define el comportamiento real sin tocar código |
| docker-compose.yml | Levanta Redis Cluster local con masters y réplicas | Sharding, replicación y failover |
| pom.xml | Dependencias Spring, Redis, Session, Redisson | --- |

## Levantar Redis Cluster

```bash
docker compose up -d
```

Redis cluster expone nodos en `localhost:7000` a `localhost:7005`.

## Ejecutar la API

```bash
mvn spring-boot:run
```

## Header requerido

Todas las rutas `/api/**` requieren:

- `X-API-Key: cualquier-valor`

## Endpoints principales

### 1) Productos + cache

- `GET /api/products`
- `GET /api/products/{id}`

Ejemplo:

```bash
curl -H "X-API-Key: demo-key" http://localhost:8080/api/products/P-100
```

### 2) Sesion distribuida

- `GET /api/session/me`

Ejemplo:

```bash
curl -i -c cookies.txt -b cookies.txt -H "X-API-Key: demo-key" http://localhost:8080/api/session/me
```

### 3) Reserva de stock con lock

- `POST /api/reservations`
- `GET /api/reservations/stock/{productId}`

Ejemplo:

```bash
curl -X POST http://localhost:8080/api/reservations \
  -H "Content-Type: application/json" \
  -H "X-API-Key: demo-key" \
  -d '{"productId":"P-100","quantity":2}'
```

### 4) Leaderboard (Sorted Set)

- `GET /api/leaderboard/top?limit=10`

Ejemplo:

```bash
curl -H "X-API-Key: demo-key" "http://localhost:8080/api/leaderboard/top?limit=3"
```

### 5) Rate limiting

Limite: **100 requests/minuto por API key**.
Si superas el limite, devuelve HTTP `429`.

## Estructura

- `src/main/java/com/example/redislab/service`: logica de negocio Redis
- `src/main/java/com/example/redislab/web`: API REST
- `src/main/java/com/example/redislab/config`: configuracion Redis/Redisson/Cache
- `docker-compose.yml`: Redis cluster para laboratorio

## Nota sobre cluster en local

Este compose esta pensado para laboratorio local. En produccion, usar Redis administrado o un cluster dedicado con red y seguridad apropiada.

