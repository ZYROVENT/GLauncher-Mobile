# GLauncher Music API

Backend de música de GLauncher. El móvil ya no pelea con YouTube: le pide la
canción a este servidor, que resuelve el audio y se lo entrega listo para
ExoPlayer **sin importar la versión de Android** (esto es lo que rompía en
Android 7–12 con la librería anterior).

```bash
cd server
npm install
npm start          # http://localhost:8787
```

Requiere Node 20 o superior. No necesita ninguna clave: habla con la API
interna de YouTube usando clientes móviles (iOS y Android), que devuelven las
URLs ya firmadas.

## Endpoints

| Método | Ruta | Descripción |
| --- | --- | --- |
| GET | `/health` | Estado del servicio |
| GET | `/api/music/search?q=bad%20bunny&limit=20` | Busca canciones (id, título, autor, duración, miniatura) |
| GET | `/api/music/resolve?id=VIDEO_ID` | Resuelve el audio y devuelve la URL de googlevideo + metadatos |
| GET | `/api/music/track/VIDEO_ID` | Metadatos + `streamUrl` apuntando a este servidor |
| GET | `/api/music/stream/VIDEO_ID` | **302** a la URL de audio ya resuelta |
| GET | `/api/music/stream/VIDEO_ID?proxy=1` | El servidor reenvía los bytes (soporta `Range`) |

Ejemplo:

```bash
curl "http://localhost:8787/api/music/search?q=daft%20punk&limit=3"
curl "http://localhost:8787/api/music/track/TmKh7lAwnBI"
curl -L -o cancion.m4a "http://localhost:8787/api/music/stream/TmKh7lAwnBI"
```

## Cómo lo usa el launcher

En `local.properties`:

```properties
MUSIC_API=http://192.168.1.50:8787
```

`YouTubeAudio` pedirá la pista al backend; si el backend no responde, resuelve
el audio en el propio móvil como siempre. Sin `MUSIC_API` no cambia nada.

Para producción basta con desplegar esta carpeta en Render/Railway/Fly y poner
la URL pública (con `PUBLIC_BASE_URL` para que `streamUrl` salga absoluta).

## Variables de entorno

| Variable | Por defecto | Uso |
| --- | --- | --- |
| `PORT` | `8787` | Puerto |
| `PUBLIC_BASE_URL` | (el de la petición) | Base para `streamUrl` |
| `NODE_ENV` | — | `production` en despliegue |

## Limitación conocida de `?proxy=1`

YouTube corta las descargas de `googlevideo` a **~1 MB por URL** desde una misma
IP (comprobado: `bytes=0-999999` responde 206 y `bytes=1000000-...` responde
403, incluso resolviendo una URL nueva). Por eso el modo por defecto es la
redirección 302 y el proxy trocea en bloques de 1 MB con reintentos; en
canciones de más de ~1 MB el proxy puede cortarse a mitad.

La redirección no tiene ese problema: el reproductor pide el archivo a
`googlevideo` directamente, igual que hacía antes el launcher.

## Tests

```bash
npm test
```
