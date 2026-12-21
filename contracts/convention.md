# Convenzioni API ed Eventi — CineCore

## 1. Servizi e porte locali
| Servizio | Porta locale | Base URL locale | Env override (per Docker/K8s) |
| :--- | :--- | :--- | :--- |
| auth-service | 8081 | `http://localhost:8081` | `AUTH_BASE_URL` |
| palinsesto-service | 8082 | `http://localhost:8082` | `PALINSESTO_BASE_URL` |
| eventi-service | 8083 | `http://localhost:8083` | `EVENTI_BASE_URL` |
| biglietteria-service | 8084 | `http://localhost:8084` | `BIGLIETTERIA_BASE_URL` |

Mai hardcodare host o porte nel codice Java: in `application.properties` usare sempre fallback locali (es. `palinsesto.base-url=${PALINSESTO_BASE_URL:http://localhost:8082}`).

## 2. Separazione API esterne vs interne
- `/api/<servizio>/...`: endpoint pubblici destinati al frontend tramite Gateway/Nginx.
- `/internal/<servizio>/...`: endpoint esclusivi service-to-service. Verranno bloccati verso l'esterno da Nginx/Ingress (403).

## 3. Stile REST (pragmatic REST)
- I path identificano risorse al plurale in `kebab-case` (es. `/blocchi-posti`, `/allocazioni-sala`).
- Se serve un'azione specifica non riconducibile a un CRUD puro, il verbo va dopo l'ID della risorsa (es. `/blocchi-posti/{bloccoId}/conferma`).
- `GET`: nessun side effect.
- `PUT` / `DELETE`: idempotenti.
- `POST`: operazioni non idempotenti o creazione risorse; sulle chiamate interne di scrittura/prenotazione è obbligatorio l'header `Idempotency-Key: <UUID>`.

## 4. Formati dati
- **ID:** `UUID` (stringa RFC 4122). Vietate chiavi esterne SQL cross-service: ogni servizio salva solo l'ID dell'entità esterna.
- **Date e orari:** ISO-8601 UTC (`2026-12-21T20:30:00Z`), tipo Java `Instant`.
- **Importi monetari:** interi in centesimi (`prezzoCentesimi: 1050` = 10,50 €). Vietati `float`/`double`.
- **Nomi campi JSON:** `camelCase`, nomi di dominio in italiano coerenti con i Bounded Context.
- **Errori HTTP:** `application/problem+json` (RFC 7807 / classe nativa Spring `ProblemDetail`).

## 5. Autenticazione temporanea (stub finché manca `auth-service`)
- Non aggiungere ancora Spring Security né JWT.
- Dove serve l'identità utente, leggere provvisoriamente gli header:
  - `X-User-Id: <UUID>`
  - `X-User-Role: SPETTATORE | ORGANIZZATORE | STAFF`
- Isolare la lettura in un unico helper/filtro, così l'introduzione di `auth-service` toccherà un solo punto.

## 6. Isolamento tra Bounded Context
- Vietato creare moduli Maven `shared-domain` con entity o DTO condivisi.
- Ogni servizio deserializza le risposte altrui in propri DTO locali (eventualmente con un mapper dedicato / ACL).
