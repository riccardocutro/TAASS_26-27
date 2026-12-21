# Bozza Eventi Asincroni — CineCore (futuro RabbitMQ)

Exchange prevista: `cinecore.events` (type: `topic`, durable).
Naming routing key: `<servizio>.<nome-evento>.v<versione>`.

## Busta comune 
```json
{
  "eventId": "UUID",
  "eventType": "palinsesto.spettacolo-cancellato.v1",
  "occurredAt": "2026-12-21T20:30:00Z",
  "payload": {}
}
