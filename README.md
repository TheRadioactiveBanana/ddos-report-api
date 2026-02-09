# DDoS Report API

Lightweight HTTP API for accepting DDoS reports and persisting them to MongoDB. 
Built with Javalin, using an in-memory queue and batched writes for throughput.
###### Way too much AI was used.

## Features

- POST `/api/report` to submit report payloads.
- Server allowlist filter sourced from the Mindustry server list.
- Batched MongoDB inserts for writing efficiency.

## Requirements

- Java 21+
- MongoDB

## Configure

Edit `config.yml`:

```yml
mongo:
  url: "mongodb://localhost:27017"
  database: "reports"
host: "0.0.0.0"
port: 8080
allowlist:
  - "203.0.113.10"
  - "198.51.100.22"
serverlist: "https://raw.githubusercontent.com/Anuken/MindustryServerList/refs/heads/main/servers_v8.json"
```

## Run

```bash
./gradlew run --args="config.yml"
```

Or

```bash
./gradlew jar
java -jar reporting-api.jar
```

Ensure config.yml is in the directory of the project.

## API

### POST /api/report

Body:

```json
{
  "port": 6567,
  "players": [
    { "ip": "127.0.0.1", "name": "example" }
  ]
}
```

Responses:

- `202` accepted
- `400` invalid payload
- `403` not in allowlist (by default, only allows public serverlist or LAN)
- `429` queue full

# TODO

- More routes (query the DB, metrics, maybe SSE or WS for real time updates IDK)
- Someone is probably going to make a frontend of some kind for this at some point, it would be so cool
- Improvements welcome

# Contributing

- Only good faith contributions
- If you wanna hate, go away.
- Please do not open unnecessary issues or pulls
- Mark any majority AI-generated classes with a comment - this helps (at least helps me) with code quality, essentially a soft TODO/review me flag. 

## Development

Run tests: (Must have api running locally at port 8080)

```bash
./gradlew test
```

## Issues

```text
WARNING: A terminally deprecated method in sun.misc.Unsafe has been called
WARNING: sun.misc.Unsafe::arrayBaseOffset has been called by com.alibaba.fastjson2.util.JDKUtils (file:/home/ashley/.gradle/caches/modules-2/files-2.1/com.alibaba.fastjson2/fastjson2/2.0.60/b18bd1b2823942d778979f973a82e5e83de2c24b/fastjson2-2.0.60.jar)
WARNING: Please consider reporting this to the maintainers of class com.alibaba.fastjson2.util.JDKUtils
WARNING: sun.misc.Unsafe::arrayBaseOffset will be removed in a future release
```

Yes, I know, I cannot be bothered to switch. If you can, you may contribute (as long as it's not too different).