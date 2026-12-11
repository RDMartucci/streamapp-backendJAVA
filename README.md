# SVHome Backend

Servidor multimedia de SVHome. Java 21, Spring Boot, MySQL y JWT.

## Instalación integrada (recomendada)

Esta modalidad crea una única instalación: el servidor entrega tanto la API
como la interfaz web. No hay que ejecutar Node, Vite ni un servidor web
adicional en la computadora que guarda los archivos.

1. Instala Docker Desktop (Windows/macOS) o Docker Engine con Compose (Linux).
2. En esta carpeta, copia `.env.example` a `.env` y reemplaza todos los valores
   de contraseña y secreto.
3. Crea la carpeta `media` aquí y coloca dentro el contenido a compartir. Como
   alternativa, define `MEDIA_PATH` en `.env` con una ruta absoluta de tu disco.
4. Ejecuta `docker compose up --build -d`.
5. Abre `http://localhost:8081` en la computadora servidor. Desde otro equipo
   de la misma red, abre `http://IP_DEL_SERVIDOR:8081`.

La primera vez, inicia sesión con el usuario definido por `ADMIN_USERNAME` y
`ADMIN_PASSWORD`. Al configurar una raíz de contenido dentro de la aplicación,
usa `/media` o una de sus subcarpetas: es la ruta visible dentro del contenedor.

Para permitir acceso desde otros dispositivos, autoriza el puerto elegido
(`SVHOME_PORT`, normalmente 8081) en el firewall del equipo servidor. También
se mantiene `STREAMAPP_PORT` como alias de compatibilidad. Esta
configuración está pensada para red local; no expongas el puerto directamente a
Internet.

## Requisitos

- JDK 21+
- Maven (o usar el wrapper `mvnw`)
- MySQL (el proyecto incluye perfil para Docker) o Docker Desktop
- Contenido de media local al que apuntan las raíces (`app.media.root`)

## Desarrollo local (avanzado)

### Error de versión de Java al iniciar

El backend requiere Java 21. Si aparece `UnsupportedClassVersionError` con una
clase compilada como versión `69.0` y un runtime que solo reconoce hasta
`65.0`, quedaron clases antiguas compiladas con Java 25 en `target`. El POM fija
el bytecode de compilación a Java 21; limpia los artefactos una vez y vuelve a
iniciar:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd clean spring-boot:run
```

Ajusta la ruta de `JAVA_HOME` si el JDK 21 está instalado en otra carpeta.
Comprueba que `java -version` y `.\mvnw.cmd -version` indiquen Java 21.

### 1. Levantar MySQL con Docker Desktop (Windows 11)

Después de crear el archivo `.env` indicado arriba, levantar solo MySQL con:

```bash
docker compose up -d --wait mysql
```

### 2. Configurar el contenido

Por defecto el backend sirve `./media` (carpeta junto al `pom.xml`). Se sobreescribe con la variable `MEDIA_ROOT` o en `application.yml`.

### 3. Correr

```bash
./mvnw spring-boot:run
```

Servidor en `http://localhost:8081`. El `DataInitializer` crea el admin de arranque
(por defecto `admin` / `admin1234`, sobreescribible con `ADMIN_USERNAME` / `ADMIN_PASSWORD`).

## Endpoints principales

| Método | Ruta | Acceso | Descripción |
|---|---|---|---|
| POST | `/api/auth/register` | Público | Registro de usuario |
| POST | `/api/auth/login` | Público | Login, devuelve JWT |
| GET | `/api/auth/me` | Autenticado | Datos del usuario actual |
| GET | `/api/roots` | Autenticado | Raíces de contenido del usuario |
| POST | `/api/roots` | Autenticado | Agregar raíz (máx. 5) |
| DELETE | `/api/roots?path=...` | Autenticado | Quitar raíz |
| GET | `/api/explorer` | Autenticado | Explorar contenido (navegación, streamUrl firmado) |
| GET | `/api/explorer/stats` | Autenticado | Carpetas detectadas en el último escaneo completo y carpetas visitadas por fuente |
| GET | `/api/library` | Autenticado | Biblioteca paginada con filtros por título, tipo, actor, director, año, género y puntuación mínima |
| GET | `/api/library/filter-options` | Autenticado | Opciones de metadata disponibles para los filtros del usuario |
| POST | `/api/library/scan` | Autenticado | Escanear raíces, actualizar catálogo y metadata, y depurar archivos multimedia inexistentes en raíces recorridas completamente |
| POST | `/api/library/scan/cancel` | Autenticado | Solicitar la cancelación del escaneo activo del usuario |
| GET | `/api/library/items` | Autenticado | Listar los elementos completos del catálogo del usuario |
| GET | `/api/playback/stats` | Autenticado | Reproducciones iniciadas y última posición por título y reproductor |
| POST | `/api/playback/browser/start` | Autenticado | Iniciar sesión de reproducción en navegador y obtener posición guardada |
| POST | `/api/playback/browser/progress` | Autenticado | Guardar avance del reproductor del navegador |
| POST | `/api/playback/vlc/prepare` | Autenticado | Preparar sesión VLC y emitir token de reporte firmado |
| POST | `/api/playback/report` | Token firmado | Registrar inicio, avance o detención reportados por el puente VLC |
| GET | `/api/stream/{ticket}` | Público | Streaming por rangos (HTTP Range, 206) |
| GET/POST | `/api/favorites` | USER/ADMIN | Favoritos del usuario |
| DELETE | `/api/favorites?path=...` | USER/ADMIN | Quitar favorito |
| GET/POST | `/api/playlists` | USER/ADMIN | Playlists del usuario |
| GET/PUT/DELETE | `/api/playlists/{id}` | USER/ADMIN | Ver/renombrar/eliminar playlist |
| POST/DELETE | `/api/playlists/{id}/items` | USER/ADMIN | Agregar/quitar item de playlist |
| GET/POST | `/api/admin/users` | ADMIN | Listar/crear usuarios |
| DELETE | `/api/admin/media?path=...` | ADMIN | Borrar archivo/carpeta (recursivo) dentro de raíces |

## Roles

- `ROLE_VISITOR`: puede loguearse; sin acceso al contenido.
- `ROLE_USER`: exploración, streaming, favoritos y playlists.
- `ROLE_ADMIN`: todo lo anterior + gestión de usuarios y borrado de contenido.

## Seguridad

- JWT en header `Authorization: Bearer <token>` para endpoints protegidos.
- Las rutas `/api/stream/**` son públicas: el ticket en la URL es la credencial
  (firmado con expiración, 30 min por defecto) y habilita el streaming por rangos.
- Rutas del filesystem validadas contra las raíces del usuario (anti-traversal).
- CORS habilitado (ver `SecurityConfig`). Para Bearer token no se usan cookies.

## Biblioteca paginada y escaneo

`GET /api/library` admite `page` (base cero, default `0`), `size` (default `24`),
`q` (búsqueda por título), `type` (`all`, `movie`, `series` o `audio`), `actor`,
`director`, `year`, `genre` y `stars` (puntuación mínima). Las opciones válidas
para los filtros de metadata se consultan con `GET /api/library/filter-options`
y se derivan del catálogo del usuario.

La cancelación del escaneo es cooperativa: se procesa entre operaciones del
recorrido y del enriquecimiento de metadata. Las consultas a TMDB iniciadas por
el escaneo pueden interrumpirse. Los cambios de catálogo guardados antes de
cancelar se conservan y no se revierten. La depuración de entradas huérfanas se
ejecuta solo después de un escaneo completo y no cancelado de cada raíz
accesible. Si un archivo multimedia previamente catalogado ya no existe, se
elimina del catálogo y también de favoritos y playlists; las raíces
inaccesibles, las rutas no recorridas por errores del filesystem y los
escaneos cancelados se excluyen de esa depuración.

Los títulos cuya metadata fue guardada manualmente mantienen esos valores al
volver a consultarse y no se sobrescriben durante el escaneo de la biblioteca.
Al completar el recorrido de una raíz, el escaneo persiste el total de carpetas
encontradas; si el recorrido se cancela o encuentra errores, conserva la última
métrica completa. Las visitas del explorador se guardan por usuario y raíz.

## Historial de reproducción

Las sesiones del navegador se cuentan cuando el medio empieza a reproducirse y
guardan la última posición. El puente VLC informa el estado mediante un token
firmado asociado a una sesión, sin enviar la ruta del archivo en ese token. La
posición se actualiza periódicamente y se usa para la acción de reanudar. El
endpoint de reporte es público solo porque valida ese token firmado.

## Swagger / OpenAPI

- UI: `http://localhost:8081/swagger-ui.html`
- Docs JSON: `http://localhost:8081/v3/api-docs`
- Usar el botón **Authorize** con un token de login para probar los endpoints protegidos.

## Configuración por variables de entorno

| Variable | Default | Descripción |
|---|---|---|
| `SVHOME_PORT` | `8081` | Puerto HTTP del servidor (alias legado: `STREAMAPP_PORT`) |
| `DB_URL` | `jdbc:mysql://localhost:3306/streamapp...` | JDBC URL (esquema legado conservado) |
| `DB_USERNAME` / `DB_PASSWORD` | `streamapp` / `streamapp` | Credenciales MySQL (usuario legado conservado) |
| `MEDIA_ROOT` | `./media` | Directorio base del contenido |
| `JWT_SECRET` | (clave de desarrollo) | Secreto de firma JWT |
| `JWT_EXPIRATION_MS` | `3600000` | Expiración del token (ms) |
| `STREAM_TICKET_TTL_MS` | `1800000` | Vigencia del ticket de streaming (ms) |
| `ADMIN_USERNAME` / `ADMIN_PASSWORD` | `admin` / `admin1234` | Admin seed |
| `TMDB_API_KEY` | vacío | Clave opcional para metadata de TMDB |
| `SVHOME_CAST_IMAGE_CACHE_DIR` | `${user.home}/.svhome/cast-images` | Carpeta persistente para fotos del reparto |

Al iniciar el backend local, `TMDB_API_KEY` se carga automáticamente desde el
archivo `.env` de esta carpeta. También puedes definirla en el entorno; esa
variable tiene prioridad sobre el archivo:

```powershell
.\mvnw.cmd spring-boot:run
```

TMDB proporciona posters y backdrops. SVHome utiliza el backdrop como fondo
principal de la página de detalle cuando la API devuelve uno.

Al abrir una ficha con conexión, las fotos del reparto se descargan a la carpeta
de caché local y los datos del reparto (incluidas las rutas de esas fotos) se
guardan en `media_items.cast_members`. Si luego TMDB no está disponible, el
detalle reutiliza esos datos y sirve las fotos desde el backend. Conserva la
carpeta de caché junto con la base de datos para mantener las imágenes después
de reinstalar o mover el backend; puedes cambiar su ubicación con
`SVHOME_CAST_IMAGE_CACHE_DIR`.

TMDB es opcional. Si no se configura `TMDB_API_KEY`, la ficha se genera con el
nombre del archivo y, cuando existen junto al vídeo, con estos archivos locales:

```text
pelicula.nfo
poster.jpg | poster.jpeg | poster.png
folder.jpg | folder.jpeg | folder.png
fanart.jpg | fanart.jpeg | fanart.png
backdrop.jpg | backdrop.jpeg | backdrop.png
```

El `.nfo` puede incluir `title`, `originaltitle`, `year`, `plot` y uno o varios
elementos `genre`. La reproducción no depende de metadata externa.

## Formato de errores

Todas las respuestas de error usan el mismo shape:

```json
{
  "error": "NO_AUTH",
  "message": "Autenticación requerida para acceder a este recurso",
  "timestamp": "2026-01-01T00:00:00.000Z"
}
```

Códigos: `NO_AUTH`, `BAD_CREDENTIALS`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`,
`VALIDATION_ERROR`, `BAD_REQUEST`, `INTERNAL_ERROR`.

## Notas

- Rutas en el body/query: usar separador `/` (`D:/media/musica`) o escapar las
  barras en JSON (`D:\\media\\musica`). El backend normaliza.
- El borrado admin (`DELETE /api/admin/media`) es permanente y no usa papelera;
  limpia además el catálogo, favoritos y playlists que referenciaban el contenido.
