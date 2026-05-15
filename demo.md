## Demostración de escenarios

## 1. Caché de productos — Verificar hit/miss

**Primera llamada → cache miss (va a BD + registra view, imprime el total de tiempo transcurrido):**
```bash
curl -s -w "\nTiempo: %{time_total}s\n" \
  -H "X-API-Key: demo-key-1" \
  http://localhost:8080/api/products/P-100
```

- Un hit daría un tiempo corto
- Un miss daría un tiempo largo

**Segunda llamada → cache hit (respuesta más rápida, sin registrar view):**
```bash
curl -s -w "\nTiempo: %{time_total}s\n" \
  -H "X-API-Key: demo-key-1" \
  http://localhost:8080/api/products/P-100
```

---

## 2. Session storage distribuido — Contador de visitas

**Primera visita (crea sesión en Redis):**
```bash
curl -s -c cookies.txt \
  -H "X-API-Key: demo-key-1" \
  http://localhost:8080/api/session/me
```

Hemos guardado las cookies que el servidor devuelve en el archivo `cookies.txt`. Cuando Spring crea la sesión, responde con un header `Set-Cookie: SESSION=...` y `curl` lo persiste en ese archivo.

**Segunda y tercera visita (reutiliza sesión, incrementa visits):**
```bash
curl -s -b cookies.txt -c cookies.txt \
  -H "X-API-Key: demo-key-1" \
  http://localhost:8080/api/session/me

curl -s -b cookies.txt -c cookies.txt \
  -H "X-API-Key: demo-key-1" \
  http://localhost:8080/api/session/me
```

Ahora hemos enviado las cookies almacenadas en `cookies.txt` al servidor en la petición. Recuperamos el valor `visits` de Redis y lo incrementamos.

**Verificar que la sesión existe en Redis:**
```bash
SESSION_RAW=$(awk '$6=="SESSION"{print $7}' cookies.txt)
SESSION_ID=$(printf '%s' "$SESSION_RAW" | base64 -d 2>/dev/null || printf '%s' "$SESSION_RAW")

docker exec -it redis-cluster-lab redis-cli -p 7000 -c EXISTS "spring:session:sessions:$SESSION_ID"
docker exec -it redis-cluster-lab redis-cli -p 7000 -c HGETALL "spring:session:sessions:$SESSION_ID"
```

**Ver las sesiones en todo el cluster**
```bash
for p in 7000 7001 7002 7003 7004 7005; do
  echo "== nodo $p =="
  docker exec -it redis-cluster-lab redis-cli -p "$p" --scan --pattern "spring:session:sessions:*"
done
```

- Spring Session crea más de una clave por sesión
- `spring:session:sessions:<id>`: datos principales de la sesión
- `spring:session:sessions:expires:<id>`: clave auxiliar para expiración
- Cada clave puede caer en un slot distinto. Como los nombres son diferentes (sessions: vs sessions:expires:), Redis Cluster puede ubicarlas en nodos maestros distintos.
- Si una clave aparece en varios nodos significa replicacion: Uno es master y el otro es su replica

**Quien es nodo y quien es replica?**

```bash
docker exec -it redis-cluster-lab redis-cli -p 7000 -c CLUSTER NODES
```

---

## 3. Rate limiting — Forzar el límite (429)

**Sin API Key → 401:**
```bash
curl -s -i http://localhost:8080/api/products
```

**Disparar 102 requests seguidos para sobrepasar el límite de 100/min:**
```bash
for i in $(seq 1 102); do
  STATUS=$(curl -s -o /dev/null -w "%{http_code}" \
    -H "X-API-Key: test-ratelimit-key" \
    http://localhost:8080/api/products)
  echo "Request $i → HTTP $STATUS"
done
```

**Observar el contador en Redis mientras se ejecutan:**
```bash
docker exec -it redis-cluster-lab redis-cli -p 7000 -c GET "ratelimit:test-ratelimit-key"
```

**Ver el TTL restante de la ventana de 60s:**
```bash
docker exec -it redis-cluster-lab redis-cli -p 7000 -c TTL "ratelimit:test-ratelimit-key"
```

---

## 4. Distributed lock — Verificar el lock durante una reserva

**Ver stock inicial:**
```bash
curl -s -H "X-API-Key: demo-key-1" \
  http://localhost:8080/api/reservations/stock/P-200
```

o también:

```bash
docker exec -it redis-cluster-lab redis-cli -p 7000 -c GET "stock:product:P-200"
```

**Hacer una reserva (el lock `lock:stock:P-200` se crea y libera atómicamente):**
```bash
curl -s -X POST \
  -H "X-API-Key: demo-key-1" \
  -H "Content-Type: application/json" \
  -d '{"productId":"P-200","quantity":5}' \
  http://localhost:8080/api/reservations
```

**Simular dos reservas concurrentes (race condition controlada por el lock):**
```bash
curl -s -X POST -H "X-API-Key: key-a" -H "Content-Type: application/json" \
  -d '{"productId":"P-300","quantity":10}' \
  http://localhost:8080/api/reservations &

sleep 0.2

curl -s -X POST -H "X-API-Key: key-b" -H "Content-Type: application/json" \
  -d '{"productId":"P-300","quantity":10}' \
  http://localhost:8080/api/reservations &

wait
```

**Intentar reservar más stock del disponible → fallo limpio:**
```bash
curl -s -X POST \
  -H "X-API-Key: demo-key-1" \
  -H "Content-Type: application/json" \
  -d '{"productId":"P-200","quantity":999}' \
  http://localhost:8080/api/reservations
```

**Agotar el stock completamente (50 unidades iniciales):**
```bash
for i in $(seq 1 10); do
  curl -s -X POST -H "X-API-Key: demo-key-1" \
    -H "Content-Type: application/json" \
    -d '{"productId":"P-400","quantity":5}' \
    http://localhost:8080/api/reservations
  echo ""
done
```

> El lock existe brevemente en Redis con clave `lock:stock:P-200`. Para "verlo" hay que ser muy rápido o insertar un `sleep` en el servicio. Normalmente Redisson lo libera en ~ms. Lo importante es el resultado determinístico: nunca hay doble descuento de stock.

---

## 5. Leaderboard — Productos más vistos

**Consultar varios productos varias veces para generar puntuaciones:**
```bash
for id in P-100 P-100 P-200 P-200 P-100 P-300; do
  curl -s -H "X-API-Key: demo-key-1" \
    http://localhost:8080/api/products/$id > /dev/null
  sleep 1
done
```

**Ver top 10:**
```bash
curl -s -H "X-API-Key: demo-key-1" \
  "http://localhost:8080/api/leaderboard/top?limit=10" | python3 -m json.tool
```

**Ver solo el top 3:**
```bash
curl -s -H "X-API-Key: demo-key-1" \
  "http://localhost:8080/api/leaderboard/top?limit=3" | python3 -m json.tool
```

**Ver los scores en Redis directamente (Sorted Set):**
```bash
docker exec -it redis-cluster-lab redis-cli -p 7000 -c ZREVRANGE leaderboard:products:viewed 0 -1 WITHSCORES
```
