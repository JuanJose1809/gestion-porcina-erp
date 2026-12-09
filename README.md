# Gestión Porcina ERP

Sistema para administrar una granja porcina: cerdas organizadas por bandas, ciclo de inseminación
(producto, calor, inseminación, recelos, parto, destete), lotes de lechones, inventario, gastos,
calendario de manejo y estadísticas por cerda, banda y lote.

**Stack:** Java 21, Spring Boot 4, Spring Data JPA, PostgreSQL (Neon), HTML + CSS + JavaScript, Chart.js.

## Funcionalidades principales

- Registro de cerdas en cualquier estado del ciclo, en una sola operación transaccional.
- Máquina de estados de la cerda con validaciones (no se puede inseminar una cerda lactante, fechas futuras, etc.).
- Calendario automático de manejo por cerda y por promedio de banda (recelos, vacunas, purga, parto, destete).
- Lotes de lechones creados automáticamente al registrar partos, con costo total y costo por cerdo.
- Papelera: las cerdas eliminadas se pueden restaurar durante 15 días; después se borran solas.
- Estadísticas con gráficas: efectividad de inseminación, supervivencia, mortalidad, hijos muertos por la madre.
- Pantalla propia de inicio de sesión; la sesión dura 30 días y 5 intentos fallidos bloquean 10 minutos.
- Funciona en computador y en celular.

## Ejecutar en tu computador

1. Configura estas variables de entorno (en IntelliJ: *Run > Edit Configurations > Environment variables*).
   Hay un ejemplo en `gestionfinca/.env.ejemplo`.

   | Variable | Para qué sirve |
   |---|---|
   | `DB_URL` | URL JDBC de la base de datos (opcional, por defecto usa la de Neon) |
   | `DB_USERNAME` | Usuario de la base de datos |
   | `DB_PASSWORD` | Contraseña de la base de datos |
   | `APP_USUARIO` | Usuario para entrar a la app (por defecto `admin`) |
   | `APP_CLAVE` | Contraseña para entrar a la app (**obligatoria**; sin ella la app responde 503) |
   | `APP_COOKIE_SEGURA` | `true` en internet (HTTPS); déjala sin poner en tu PC |

2. Arranca la aplicación:

   ```bash
   cd gestionfinca
   ./gradlew bootRun
   ```

3. Abre `http://localhost:8080` y entra con `APP_USUARIO` / `APP_CLAVE` en la pantalla de inicio de sesión.

   El frontend lo sirve el mismo Spring Boot. No abras `index.html` directamente desde el disco
   ni con Live Server: las llamadas a `/api` no funcionarían.

## Desplegar en Render (gratis)

1. Crea una cuenta en [render.com](https://render.com) y conéctala con GitHub.
2. *New > Web Service* y elige este repositorio.
3. Configura:
   - **Language:** Docker
   - **Root Directory:** `gestionfinca`
   - **Instance Type:** Free
   - **Health Check Path:** `/salud`
4. En *Environment* agrega `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_USUARIO`, `APP_CLAVE`
   y `APP_COOKIE_SEGURA=true`. Usa una `APP_CLAVE` larga; la app queda en internet.
   Si cambias `APP_CLAVE`, todas las sesiones abiertas se cierran.
5. *Create Web Service*. Render construye la imagen con el `Dockerfile` y te da una URL `https://...onrender.com`.

**Ojo con el plan gratuito:** el servicio se "duerme" tras 15 minutos sin uso y la primera visita
después tarda alrededor de un minuto en responder. Los datos no se pierden porque viven en Neon,
no en Render. El plan pago más barato elimina esa espera.

## Base de datos

`spring.jpa.hibernate.ddl-auto=update` crea las tablas y agrega las columnas nuevas sin borrar datos.
Los cambios que Hibernate no hace solo (ampliar columnas) están en `Config/AjustesBaseDatos.java`
y se aplican al arrancar.

## Estructura

```
gestionfinca/src/main/java/com/finca/gestionfinca/
├── Config/       Seguridad, papelera automática, ajustes de BD, configuración web
├── Controller/   Endpoints REST (/api/...)
├── Dto/          Objetos de entrada y salida de la API
├── Exception/    Manejo global de errores
├── Model/        Entidades JPA
├── Repository/   Acceso a datos (Spring Data JPA)
└── Service/      Reglas de negocio
gestionfinca/src/main/resources/static/frontend/   Interfaz web
```
