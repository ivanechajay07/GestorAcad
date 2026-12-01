# Gestor Académico Virtual

[![CI](https://github.com/ivanechajay07/GestorAcad/actions/workflows/ci.yml/badge.svg)](https://github.com/ivanechajay07/GestorAcad/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.4-6DB33F)
![React](https://img.shields.io/badge/React-19-61DAFB)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

Plataforma web para la **gestión académica universitaria**. Centraliza la estructura académica, el padrón de estudiantes, el claustro docente, las evaluaciones, los portales de consulta y la administración de usuarios, con control de acceso por roles, auditoría de operaciones y reportes institucionales.

### Resumen del proyecto

| Aspecto | Detalle |
| :--- | :--- |
| **Problema** | La información académica suele estar dispersa entre hojas de cálculo y procesos manuales, sin trazabilidad ni control de acceso. |
| **Solución** | Una plataforma integrada con una API REST, base de datos normalizada y una interfaz web común para estudiantes, docentes y administradores. |
| **Alcance** | Universidad, facultades y carreras; periodos, cursos, planes, secciones y matrículas; evaluaciones, notas, asistencia y actas; portales de docente y estudiante; usuarios, roles, permisos y auditoría. |
| **Resultado** | Aplicación funcional, con 710 pruebas automatizadas, integración continua, auditoría de accesibilidad y diseño responsive verificado a 1024 y 768 px. |

> **Estado actual:** el sistema está implementado y operativo de extremo a extremo. Los flujos principales están cubiertos por pruebas automatizadas y el proyecto cuenta con integración continua.

---

## Contenido

- [Descripción general](#descripción-general)
- [Acceso rápido](#acceso-rápido)
- [Módulos y funcionalidades](#módulos-y-funcionalidades)
- [Roles y permisos](#roles-y-permisos)
- [Arquitectura](#arquitectura)
- [Tecnologías](#tecnologías)
- [Estructura del repositorio](#estructura-del-repositorio)
- [Puesta en marcha](#puesta-en-marcha)
- [Configuración](#configuración)
- [Base de datos](#base-de-datos)
- [API REST](#api-rest)
- [Seguridad](#seguridad)
- [Calidad y pruebas](#calidad-y-pruebas)
- [Consideraciones](#consideraciones)

---

## Descripción general

El proyecto resuelve la gestión académica de una universidad mediante tres capas bien separadas:

- **Frontend SPA** desarrollado con React y TypeScript, servido por Nginx.
- **Backend REST** desarrollado con Spring Boot y Java 21, con autenticación JWT sin estado.
- **Base de datos MySQL 8** normalizada en tercera forma normal, con funciones, procedimientos, vistas y triggers de auditoría.

La aplicación aplica el modelo de permisos `MODULO_ACCION` y distingue tres perfiles: administración institucional, docentes y estudiantes. Cada operación relevante queda registrada en la bitácora de auditoría.

| Indicador | Valor |
| :--- | :--- |
| Operaciones REST | 199 |
| Controladores | 30 |
| Roles base / permisos | 3 / 90 |
| Pruebas automatizadas | 710 (471 backend + 239 frontend) |
| Cobertura de líneas del backend | 71,4 % (umbral mínimo: 55 %) |
| Accesibilidad | Skip link, modales apilados, labels de tabla y scroll focusable; axe sin violaciones en las vistas verificadas |

> Los valores corresponden al estado actual del repositorio y a la última ejecución local de pruebas y reportes.

---

## Acceso rápido

Con el entorno levantado mediante Docker Compose:

| Servicio | URL |
| :--- | :--- |
| Aplicación web | <http://localhost:3010> |
| API REST | <http://localhost:8094/api/v1> |
| Documentación Swagger | <http://localhost:8094/swagger-ui.html> |
| phpMyAdmin | <http://localhost:8095> |
| MySQL | `localhost:3310` |

### Cuentas de demostración

| Usuario | Contraseña | Rol | Uso principal |
| :--- | :--- | :--- | :--- |
| `admin` | `gestor123` | `ROLE_UNIVERSIDAD` | Administración completa del sistema |
| `carlos` | `docente123` | `ROLE_DOCENTE` | Secciones asignadas, notas, asistencia y actas |
| `lucia` | `alumno123` | `ROLE_ESTUDIANTE` | Avance académico, notas, asistencia y acta |

> Estas cuentas se crean con los scripts de inicialización y son únicamente para demostración. En un entorno real deben reemplazarse por credenciales que cumplan la política de contraseñas.

Los puertos son configurables en el archivo `.env` (`FRONTEND_PORT`, `BACKEND_PORT`, `PHPMYADMIN_PORT`, `MYSQL_PORT`).

---

## Módulos y funcionalidades

| Módulo | Ruta | Funcionalidad principal |
| :--- | :--- | :--- |
| Panel institucional | `/dashboard` | Indicadores del periodo, pendientes de gestión, resumen por rol y gráficos interactivos. |
| Universidad | `/university` | Datos institucionales, sedes, autoridades, parámetros, facultades y carreras. |
| Estructura académica | `/academic` | Periodos, cursos, planes de estudio, prerrequisitos, secciones, horarios y matrículas. |
| Evaluación académica | `/evaluation` | Evaluaciones, planilla de notas, asistencia por fecha, promedio ponderado y actas. |
| Claustro docente | `/teachers` | Fichas docentes, especialidades, asignaciones lectivas y cuentas de acceso. |
| Padrón estudiantil | `/students` | Fichas de estudiantes, admisión, condición académica, matrícula y cuentas de acceso. |
| Usuarios | `/users` | Altas, edición, roles, estado de la cuenta y avatares. |
| Roles y permisos | `/roles` | Roles, permisos por módulo, duplicado y protección de roles base. |
| Auditoría | `/audit` | Bitácora de operaciones, filtros, métricas y tendencias de actividad. |
| Asistente académico | `/assistant` | Consultas sobre normativa y procesos, con base de conocimiento administrable. |
| Portal docente | `/my-sections` | Centro de acciones con entregas, justificaciones, actas y clases del día; paleta de comandos (Ctrl/Cmd + K), pestañas sticky con navegación por teclado, ficha lateral del estudiante, secciones en tarjetas con CTA inteligente y accesos rápidos, directorio de estudiantes con promedio y asistencia, libro de notas consolidado con edición en línea, exportación CSV/XLSX y bloqueo optimista, horario semanal consolidado, calendario de evaluaciones y entregas, reportes por sección con evolución por periodo, mensajería directa con búsqueda, adjuntos, envío grupal, confirmación de lectura y actualización en tiempo real por SSE, historial de cambios de notas y actas, exportaciones CSV, publicación y ocultamiento de notas, rúbricas por evaluación con criterios, pesos y competencias, notificaciones por correo y push del navegador, gestión de evaluaciones, importación CSV de notas, materiales y tareas con archivos adjuntos, edición y retiro de contenido, calificación de entregas, historial de asistencia, justificaciones con sustento, comunicados, evaluación docente recibida, solicitud de cambio de nota, revisión de notas solicitada por el estudiante, cierre formal de acta con aprobación y firma SHA-256, rectificación de acta, reporte PDF y acciones masivas. |
| Portal estudiante | `/my-progress` | Submenú en la barra lateral con iconos, grupos y resumen (alertas, accesos rápidos, próximas entregas y eventos), cursos, trabajo del curso con filtros, bandeja, servicios, evaluación docente, estado de cuenta, horario, calendario de evaluaciones con filtros, calendario académico con agenda, malla curricular con avance por ciclo e historial con resumen. |
| Solicitudes académicas | `/requests` | Bandeja administrativa para revisar, aprobar o rechazar trámites de estudiantes. |
| Aprobaciones docentes | `/approvals` | Bandeja de coordinación para aprobar o rechazar cambios de nota y rectificaciones de acta, con nota anterior/nueva, motivo, respuesta y actualización automática del acta. |
| Perfil | `/profile` | Datos personales, avatar y cambio de contraseña. |

### Autenticación y control de acceso

- Inicio de sesión institucional con correo o usuario y contraseña.
- Token de acceso JWT y token de refresco con rotación y revocación.
- El refresh token se entrega en la cookie `gestoracad_refresh` (`HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth`); el body se mantiene por compatibilidad.
- Recuperación de acceso por correo con token de un solo uso (30 minutos) y respuesta pública genérica.
- Cierre de sesión auditado que revoca el token y elimina la cookie.
- Bloqueo temporal de la cuenta tras 5 intentos fallidos durante 15 minutos.
- Límite de intentos por dirección IP para mitigar ataques de fuerza bruta.
- Límite específico de solicitudes de recuperación de contraseña por IP y por correo (ventana deslizante; por defecto 3 solicitudes cada 15 minutos) para evitar el *email bombing*. La respuesta sigue siendo genérica.
- Limpieza diaria programada de tokens de recuperación usados/expirados y códigos MFA consumidos (retención por defecto: 7 días).
- Token de servicio opcional `METRICS_TOKEN` para que Prometheus pueda autenticarse sin una cuenta interactiva.
- Sesión en `sessionStorage` por defecto; opción de mantenerla activa en `localStorage`.
- Rutas y acciones protegidas por permisos, tanto en el frontend como en el backend.

### Gestión académica

- Catálogo de facultades y carreras con relaciones obligatorias y borrado lógico protegido.
- Periodos académicos con periodo vigente, cursos, planes de estudio y malla curricular.
- Prerrequisitos entre cursos y validación de matrícula.
- Secciones con cupos, turno, aula y horarios estructurados.
- Detección de choques de horario por docente y por aula.
- Matrícula de estudiantes con control de créditos y cupos.
- Fichas de estudiantes y docentes con datos personales, académicos y de contacto.
- Vinculación de una cuenta de usuario a cada ficha, con opción de crearla desde el mismo formulario.

### Evaluación y actas

- Evaluaciones por sección con tipo, peso y nota máxima.
- Planilla de notas con cálculo de promedio ponderado y créditos aprobados.
- Asistencia por fecha, con estados por estudiante.
- Cierre de acta por sección; una vez cerrada, se bloquean notas y asistencia.
- Exportación del acta en PDF con cabecera institucional y espacio de firmas.
- Registro auditado de cada operación académica.

### Portales de consulta

- **Portal docente:** centro de acciones con entregas por calificar, justificaciones pendientes, actas por cerrar y clases del día; bandeja de notificaciones persistentes con entregas y justificaciones; paleta de comandos con búsqueda de secciones, pestañas, estudiantes y acciones; pestañas sticky con navegación por teclado; ficha lateral del estudiante; submenú con panel, horario semanal, calendario y reportes; secciones en tarjetas con CTA según la prioridad y accesos rápidos; libro de notas consolidado con edición en línea, promedio, estado, exportación CSV/XLSX y bloqueo optimista; reportes por sección con promedio, aprobación, asistencia, estudiantes en riesgo y evolución entre periodos; mensajería directa con estudiantes, adjuntos, envío grupal, confirmación de lectura y actualización en tiempo real por SSE; historial de cambios de notas y actas; exportaciones CSV de directorio, acta, horario, calendario y reportes; creación, edición y eliminación de evaluaciones, anuncios, materiales y tareas; publicación y ocultamiento de notas; rúbricas por evaluación con criterios, pesos y evaluación por competencias; notificaciones por correo y push del navegador; importación de notas desde CSV, publicación de materiales y tareas con archivos adjuntos, calificación de entregas con retroalimentación, autoguardado de notas y asistencia, resumen de notas/asistencia, historial de asistencia, justificaciones con sustento, comunicados con estadística de lectura, evaluación docente recibida con criterios y comentarios anónimos, reporte PDF integral de la sección, validación previa al cierre, solicitud formal de cambio de nota, revisión de notas solicitada por el estudiante, cierre formal de acta con aprobación y firma SHA-256, rectificación de acta, y búsqueda de estudiantes. Atajos: `Ctrl/Cmd + K` abre la paleta contextual y `Ctrl/Cmd + S` guarda notas o el libro consolidado.
- **Aprobaciones docentes:** coordinación revisa cambios de nota y rectificaciones de acta con nota anterior/nueva, motivo y respuesta; al aprobar se actualiza la calificación, se reabre y recalcula el acta cuando corresponde, se notifica al docente y al estudiante, y todo queda auditado.
- **Flujo académico formal:** el docente solicita el cierre del acta y coordinación lo aprueba; al cerrar se calcula un SHA-256 sobre una representación canónica del acta y se registra firma, autor y fecha. El estudiante puede solicitar revisión de una nota publicada; el docente acepta (genera una solicitud de cambio para coordinación) o rechaza con respuesta, y el estudiante consulta el estado.
- **Notificaciones:** avisos persistentes en la aplicación, correo transaccional con outbox y reintentos, preferencias por usuario y push local del navegador. El correo queda deshabilitado por defecto hasta configurar SMTP.
- **Portal estudiante:** submenú en la barra lateral, con iconos, grupos, enlaces directos por `?view=` y estado activo, que agrupa resumen, cursos, trabajo del curso, bandeja, servicios, horario semanal, calendario de evaluaciones, calendario académico, malla curricular e historial. Incluye resumen con alertas, accesos rápidos, próximas entregas y eventos; trabajo del curso con materiales y filtros de tareas; bandeja con comunicados, notificaciones y mensajería con docentes; calendario con filtros y agenda lateral; malla con avance por ciclo e historial con resumen. Además incorpora evaluación docente, estado de cuenta, trámites, constancia de matrícula, materiales y tareas con archivos, notificaciones persistentes en la bandeja y el encabezado global, simulador y reporte PDF.
- Ambos portales se limitan automáticamente a la cuenta autenticada.

#### Atajos del portal docente

| Atajo | Acción |
|---|---|
| `Ctrl/Cmd + K` | Abre la paleta contextual: secciones, pestañas, estudiantes y acciones. |
| `Ctrl/Cmd + S` | Guarda las notas de la evaluación o el libro consolidado si hay cambios. |
| `←` / `→` | Navega entre las pestañas de la sección con el foco en la barra. |
| `Inicio` / `Fin` | Salta a la primera o última pestaña. |
| `Esc` | Cierra la paleta, el panel lateral o el diálogo activo. |

### Administración y trazabilidad

- Gestión de usuarios con edición de datos, rol, estado y avatar.
- Roles y permisos editables, con duplicado de roles y protección de los roles base.
- Bitácora de auditoría con acción, usuario, IP, dispositivo, detalle, resultado y fecha.
- Conversión de fechas a `America/Lima` y resolución de la IP real detrás del proxy.
- Panel de actividad con tendencias, tasa de éxito y distribución por acción.
- Notificaciones agregadas en el encabezado, incluidas las nuevas notas para estudiantes, filtradas por permisos y sin datos personales.

### Asistente académico y reportes

- Asistente con base de conocimiento local sobre normativa y procesos académicos.
- Modo local por defecto; integración opcional con OpenAI mediante variables de entorno.
- Administración de fuentes de conocimiento desde la interfaz.
- Exportaciones CSV del padrón de estudiantes, docentes y usuarios.
- Exportación PDF del acta de evaluación.

### Experiencia de usuario

- Diseño responsive para escritorio, tablet y móvil.
- Tema claro y oscuro con preferencia persistente.
- Selectores con búsqueda en todos los formularios y filtros del sistema.
- Tablas con búsqueda, filtros, paginación y vistas de tarjetas.
- Componentes accesibles: foco visible, navegación por teclado, etiquetas ARIA y mensajes de estado.
- Notificaciones toast, diálogos de confirmación, estados vacíos y de carga.
- Carga diferida de rutas y captura global de errores de renderizado.

---

## Roles y permisos

| Rol | Alcance |
| :--- | :--- |
| `ROLE_UNIVERSIDAD` | Administración institucional: usuarios, roles, permisos, catálogos académicos y auditoría. |
| `ROLE_DOCENTE` | Acceso a las secciones asignadas, evaluaciones, notas, asistencia y actas. |
| `ROLE_ESTUDIANTE` | Consulta de su avance, cursos, notas, asistencia y acta. |

El control de acceso se basa en permisos con el formato `MODULO_ACCION` (por ejemplo, `ESTUDIANTE_VIEW`, `DOCENTE_EDIT`, `EVALUACION_CREATE`). Los permisos se agrupan por módulo y se asignan a los roles.

- El catálogo inicial contiene **90 permisos** distribuidos en los módulos del sistema.
- Los roles base están protegidos y no pueden eliminarse.
- Los roles con usuarios asignados tampoco pueden eliminarse.
- Cada cambio de rol o permiso queda registrado en la auditoría.

---

## Arquitectura

```mermaid
flowchart LR
    U[Navegador]
    subgraph Docker[Docker Compose]
        F[Frontend<br/>React 19 + Nginx]
        B[Backend<br/>Spring Boot 3 · Java 21]
        D[(MySQL 8)]
        P[phpMyAdmin]
    end
    U -->|HTTP| F
    F -->|REST /api/v1 · JWT| B
    B -->|JPA / Hibernate| D
    P --> D
```

### Capas del backend

1. **Controladores REST:** exponen los recursos versionados en `/api/v1` y aplican autorización por permisos.
2. **Servicios:** concentran las reglas de negocio, validaciones y transacciones.
3. **Repositorios:** acceso a datos con Spring Data JPA y consultas JPQL.
4. **Entidades y DTOs:** modelo de dominio auditado y contratos de entrada/salida desacoplados.
5. **Seguridad transversal:** Spring Security, filtros JWT, límite de intentos y cabeceras HTTP.
6. **Auditoría:** registro automático de operaciones y consulta desde el módulo de bitácora.

### Capas del frontend

1. **Rutas protegidas:** validación de sesión y permisos antes de renderizar cada módulo.
2. **Páginas y componentes:** interfaz modular con componentes reutilizables y sistema de diseño propio.
3. **Contextos:** autenticación, tema, notificaciones y confirmaciones.
4. **Servicios:** cliente Axios con interceptores para el token y manejo centralizado de errores.

### Flujo de una petición

1. El usuario inicia sesión y recibe un token de acceso y un token de refresco.
2. El frontend adjunta el token de acceso en la cabecera `Authorization: Bearer ...`.
3. Spring Security valida el token y carga los permisos del usuario.
4. El controlador verifica el permiso requerido y delega en el servicio.
5. El servicio aplica las reglas de negocio y persiste los cambios.
6. La operación se registra en la auditoría y se devuelve una respuesta JSON uniforme.

---

## Tecnologías

| Capa | Tecnologías |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 3.4.3, Spring Security, Spring Data JPA, Bean Validation, Actuator, JJWT 0.12.6, OpenPDF, Springdoc OpenAPI 2.8.5 |
| **Frontend** | React 19, TypeScript 6, Vite 8, React Router 7, Axios, Lucide |
| **Base de datos** | MySQL 8, SQL normalizado, Flyway (esquema base) |
| **Infraestructura** | Docker Compose, Nginx, phpMyAdmin |
| **Pruebas backend** | JUnit 5, Mockito, MockMvc, `@DataJpaTest`, ArchUnit, JaCoCo |
| **Pruebas frontend** | Vitest 5, jsdom, oxlint |
| **Accesibilidad** | axe-core |

---

## Estructura del repositorio

```text
/
├── backend/
│   ├── src/main/java/com/gestoracad/
│   │   ├── audit/          # Registro y consulta de auditoría
│   │   ├── config/         # CORS, OpenAPI, seguridad y JPA
│   │   ├── controller/     # API REST
│   │   ├── dto/            # Contratos de entrada y salida
│   │   ├── entity/         # Modelo de dominio
│   │   ├── exception/      # Manejo centralizado de errores
│   │   ├── mapper/         # Conversión entidad → DTO
│   │   ├── repository/     # Acceso a datos
│   │   ├── security/       # JWT, filtros y utilidades de seguridad
│   │   └── service/        # Reglas de negocio
│   ├── src/test/java/      # Pruebas unitarias, de integración y arquitectura
│   └── pom.xml
├── frontend/
│   ├── src/
│   │   ├── components/     # Componentes reutilizables y sistema de diseño
│   │   ├── contexts/       # Autenticación, tema y notificaciones
│   │   ├── hooks/          # Hooks compartidos
│   │   ├── layouts/        # Layout principal responsive
│   │   ├── pages/          # Módulos de la aplicación
│   │   ├── routes/         # Enrutamiento y rutas protegidas
│   │   ├── services/       # Cliente HTTP y servicios por dominio
│   │   └── utils/          # Utilidades y formateadores
│   └── package.json
├── database/               # Scripts de inicialización y migración de MySQL
├── docker/                 # Dockerfiles y configuración de Nginx
├── scripts/                # Respaldo y restauración de base de datos
├── .github/workflows/      # Integración continua
├── docker-compose.yml      # Orquestación de servicios
├── .env.example            # Plantilla de variables de entorno
└── README.md
```

---

## Puesta en marcha

### Requisitos

- Docker Desktop con Docker Compose.
- Git.
- Opcional para desarrollo local: JDK 21 y Node.js 24.

### Pasos

```powershell
# 1. Clonar el repositorio
git clone https://github.com/ivanechajay07/GestorAcad.git
cd GestorAcad

# 2. Crear el archivo de entorno
Copy-Item .env.example .env

# 3. Editar .env y reemplazar los valores CAMBIAR_*
#    (contraseñas de MySQL y JWT_SECRET_KEY)

# 4. Levantar todos los servicios
docker compose up -d --build
```

En Linux o macOS, el archivo de entorno se crea con `cp .env.example .env`.

Verificar el estado de los contenedores:

```powershell
docker compose ps
```

Cuando los servicios estén disponibles, abrir <http://localhost:3010>.

### Desarrollo local del frontend

El backend puede mantenerse en Docker y el frontend ejecutarse con Vite para recargar los cambios al instante:

```powershell
cd frontend
npm ci
npm run dev
```

Vite sirve la aplicación en <http://localhost:5173> y redirige `/api` al backend en <http://localhost:8094>. Para usar otro backend, definir `VITE_BACKEND_URL` en `frontend/.env`.

> El frontend debe servirse por HTTP. Abrir `frontend/index.html` con `file://` no funciona porque la aplicación requiere el enrutador y el proxy de la API.

### Detener el entorno

```powershell
docker compose down
```

Para eliminar también los datos de MySQL:

```powershell
docker compose down -v
```

---

## Configuración

Las variables principales se definen en `.env`:

| Variable | Descripción | Valor de ejemplo |
| :--- | :--- | :--- |
| `MYSQL_DATABASE` | Nombre de la base de datos | `gestoracad_db` |
| `MYSQL_USER` | Usuario de la aplicación | `gestor_user` |
| `MYSQL_PASSWORD` | Contraseña del usuario de la aplicación | `CAMBIAR_CONTRASENA_USUARIO` |
| `MYSQL_ROOT_PASSWORD` | Contraseña del usuario root | `CAMBIAR_CONTRASENA_ROOT` |
| `MYSQL_PORT` | Puerto publicado de MySQL | `3310` |
| `BACKEND_PORT` | Puerto publicado del backend | `8094` |
| `FRONTEND_PORT` | Puerto publicado del frontend | `3010` |
| `PHPMYADMIN_PORT` | Puerto publicado de phpMyAdmin | `8095` |
| `SPRING_PROFILES_ACTIVE` | Perfil de Spring Boot | `dev` |
| `JWT_SECRET_KEY` | Clave de firma de los tokens | `CAMBIAR_SECRETO_JWT_DE_AL_MENOS_32_CARACTERES` |
| `JWT_EXPIRATION_MS` | Vigencia del token de acceso | `86400000` (24 h) |
| `JWT_REFRESH_EXPIRATION_MS` | Vigencia del token de refresco | `604800000` (7 días) |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos | `http://localhost:3010,...` |
| `ASSISTANT_MODE` | Modo del asistente (`local` o GPT) | `local` |
| `OPENAI_API_KEY` | Clave opcional de OpenAI | vacío |
| `OPENAI_MODEL` | Modelo opcional de OpenAI | `gpt-4o-mini` |
| `ASSISTANT_MAX_TOKENS` | Límite de respuesta del asistente | `800` |
| `ASSISTANT_TEMPERATURE` | Creatividad del asistente | `0.2` |
| `MAIL_ENABLED` | Activa el envío de correos de notificación | `false` |
| `MAIL_HOST` | Servidor SMTP | vacío |
| `MAIL_PORT` | Puerto SMTP | `587` |
| `MAIL_USERNAME` | Usuario SMTP | vacío |
| `MAIL_PASSWORD` | Contraseña SMTP | vacío |
| `MAIL_SMTP_AUTH` | Autenticación SMTP | `true` |
| `MAIL_SMTP_STARTTLS` | STARTTLS SMTP | `true` |
| `PORTAL_BASE_URL` | URL pública usada en los enlaces de correo | `http://localhost:3010` |
| `FRONTEND_URL` | URL pública del frontend para el enlace de recuperación de contraseña | `http://localhost:3010` |
| `COOKIE_SECURE` | Marca la cookie de refresh como `Secure` (requiere HTTPS) | `false` en local; `true` en producción |
| `METRICS_TOKEN` | Token de servicio para el scraping de métricas (vacío = deshabilitado) | vacío |
| `FORGOT_MAX_ATTEMPTS` | Solicitudes de recuperación permitidas por IP/correo dentro de la ventana | `3` |
| `FORGOT_WINDOW_SECONDS` | Tamaño de la ventana deslizante de recuperación | `900` |
| `SECURITY_CLEANUP_CRON` | Expresión cron de la limpieza de tokens | `0 0 3 * * *` |
| `SECURITY_CLEANUP_RETENTION_DAYS` | Días de retención de tokens usados/expirados | `7` |

Para generar una clave JWT segura:

```bash
openssl rand -base64 48
```

También se admiten `LOGIN_MAX_ATTEMPTS` y `LOGIN_WINDOW_SECONDS` para ajustar el límite de intentos por IP.

> **Multi-instancia:** los límites de login y recuperación usan una ventana deslizante en memoria. Con más de una réplica del backend cada instancia contabiliza sus propias solicitudes, por lo que se recomienda un almacén compartido (Redis) o limitar el tráfico en el API Gateway/Nginx.

---

## Base de datos

MySQL 8 se inicializa automáticamente al crear el volumen por primera vez. Los scripts están montados en `docker-entrypoint-initdb.d` y se ejecutan en orden:

| Script | Contenido |
| :--- | :--- |
| `init.sql` | Creación de la base y control de versión del esquema. |
| `02_security_users_roles_audit.sql` | Usuarios, roles, permisos y auditoría. |
| `03_auth_permissions.sql` | Modelo de permisos y bloqueo de cuentas. |
| `04_university_module.sql` | Universidad, sedes, autoridades y parámetros. |
| `05_teacher_module.sql` | Docentes, especialidades y asignaciones lectivas. |
| `06_student_module.sql` | Estudiantes e historial de admisión. |
| `07_db_functions_normalization.sql` | Funciones, procedimientos, vistas e índices. |
| `08_normalizacion_duplicaciones.sql` | Normalización de datos duplicados y derivados. |
| `09_catalogo_academico_permisos.sql` | Permisos del catálogo académico. |
| `10_estructura_academica.sql` | Periodos académicos y cursos. |
| `11_estructura_academica_72.sql` | Planes de estudio, secciones y matrícula. |
| `12_estructura_academica_73.sql` | Prerrequisitos y horarios. |
| `13_evaluacion_academica.sql` | Evaluaciones, notas, asistencia y actas. |
| `14_portales_estudiante_docente.sql` | Vínculo de cuentas y portales académicos. |
| `15_asistente_conocimiento.sql` | Base de conocimiento del asistente. |
| `15_fix_conocimiento_utf8.sql` | Corrección de codificación UTF-8 de la base de conocimiento. |

### Integridad y normalización

- Esquema en tercera forma normal con claves foráneas y restricciones `CHECK`.
- Catálogos de facultades y carreras normalizados, sin duplicación de nombres.
- Funciones y procedimientos almacenados para validaciones y cálculos.
- Vistas de consulta para reportes y verificaciones de integridad.
- Triggers que impiden modificar o eliminar registros de auditoría.

### Flyway

Las migraciones de referencia están en `backend/src/main/resources/db/migration`. `V1__baseline.sql` representa el esquema actual; los cambios posteriores se agregan como `V2__descripcion.sql`, `V3__...`, etc.

`V31__recuperacion_contrasena.sql` crea la tabla `tb_recuperacion_contrasena`, que almacena únicamente el hash SHA-256 del token de recuperación, su expiración y la marca de uso. La migración se valida sobre MySQL 8 en la prueba de integración con Testcontainers.

### Respaldos

```powershell
# Genera un respaldo comprimido en backups/
.\scripts\backup-db.ps1

# Restaura un respaldo (solicita confirmación)
.\scripts\restore-db.ps1 -File backups\gestoracad_AAAAMMDD_HHmmss.sql.gz
```

---

## API REST

- **URL base:** `http://localhost:8094/api/v1`
- **Documentación interactiva:** `http://localhost:8094/swagger-ui.html`
- **Operaciones documentadas:** 157, distribuidas en 30 controladores.

### Formato de respuesta

Todas las respuestas **JSON** usan una estructura uniforme:

```json
{
  "success": true,
  "message": "Operación completada",
  "data": {},
  "timestamp": "2026-11-25T10:30:00"
}
```

### Autenticación

1. `POST /api/v1/auth/login` devuelve el token de acceso, el token de refresco (también en el body por compatibilidad) y los permisos del usuario. Además emite la cookie `gestoracad_refresh` con `HttpOnly`, `SameSite=Strict`, `Path=/api/v1/auth` y `Max-Age` igual a la vigencia del refresh.
2. Las peticiones protegidas incluyen `Authorization: Bearer <token>`.
3. `POST /api/v1/auth/refresh` renueva la sesión usando la cookie HttpOnly o, por compatibilidad, el `refreshToken` del body; rota el token y vuelve a emitir la cookie.
4. `POST /api/v1/auth/logout` revoca el token del body o de la cookie y elimina la cookie (`Max-Age=0`).
5. `POST /api/v1/auth/forgot-password` genera un token de un solo uso, guarda solo su hash SHA-256 y envía por correo el enlace `${FRONTEND_URL}/reset-password?token=...`. La respuesta es siempre genérica.
6. `POST /api/v1/auth/reset-password` consume el token (válido 30 minutos y de un solo uso), valida la política de contraseñas y actualiza la credencial.

> La recuperación de contraseña requiere `MAIL_ENABLED=true` y un servidor SMTP configurado. Sin SMTP, la solicitud responde igual (sin revelar si el correo existe) pero no se envía el mensaje.
>
> `POST /api/v1/auth/forgot-password` aplica una ventana deslizante por IP (`forgot:ip:<ip>`) y por correo normalizado (`forgot:email:<email>`). Al superar `FORGOT_MAX_ATTEMPTS` (3 por defecto) en `FORGOT_WINDOW_SECONDS` (900 por defecto) no se genera token ni se envía correo; la respuesta HTTP sigue siendo la misma y el bloqueo se audita con el correo enmascarado.

### Observabilidad

- `GET /actuator/health` y `GET /actuator/info` son públicos. Las sondas de disponibilidad están habilitadas en `/actuator/health/liveness` y `/actuator/health/readiness`.
- `GET /actuator/metrics/**` y `GET /actuator/prometheus` requieren autenticación y rol `ROLE_UNIVERSIDAD`.
- Para el scraping sin una cuenta interactiva, define `METRICS_TOKEN` y envía la cabecera `X-Metrics-Token`. El valor solo se acepta por cabecera (nunca por query param), se compara en tiempo constante y no se registra en logs. Si la variable está vacía el header se ignora.

Ejemplo de configuración de Prometheus:

```yaml
scrape_configs:
  - job_name: gestoracad
    metrics_path: /actuator/prometheus
    static_configs:
      - targets: ["backend:8080"]
    http_headers:
      X-Metrics-Token:
        values: ["<METRICS_TOKEN>"]
```

Con `curl`:

```bash
curl -H "X-Metrics-Token: $METRICS_TOKEN" http://localhost:8080/actuator/prometheus
```

- La limpieza de tokens de seguridad se ejecuta con `SECURITY_CLEANUP_CRON` (por defecto `0 0 3 * * *`) y elimina tokens de recuperación usados o expirados y códigos MFA consumidos con antigüedad mayor a `SECURITY_CLEANUP_RETENTION_DAYS` (7 por defecto).
- Prometheus debe apuntar a `http://<backend>:8080/actuator/prometheus`; el endpoint no debe publicarse sin TLS ni control de red.
- Los respaldos se generan con `scripts/backup-db.ps1` y se restauran con `scripts/restore-db.ps1`; conviene programarlos y verificarlos periódicamente antes de desplegar migraciones.

### Exportaciones

- `GET /api/v1/reports/students`: padrón de estudiantes en CSV UTF-8.
- `GET /api/v1/reports/teachers`: padrón docente en CSV UTF-8.
- `GET /api/v1/reports/users`: directorio de usuarios en CSV UTF-8.
- `GET /api/v1/reports/sections/{id}/acta.pdf`: acta de evaluación en PDF.
- `GET /api/v1/portal/student/sections/{id}/constancia.pdf`: constancia de notas del estudiante en PDF.
- `GET /api/v1/portal/student/report.pdf`: reporte de avance académico y malla curricular en PDF.
- `GET /api/v1/portal/student/enrollment.pdf`: constancia de matrícula en PDF.
- `GET /api/v1/portal/student/sections/{id}/attendance`: asistencia diaria del estudiante en una sección, con el estado de sus justificaciones.
- `POST /api/v1/portal/student/attendance/{id}/justification`: solicitud de justificación de una ausencia o tardanza.
- `GET /api/v1/portal/student/announcements`: comunicados de los cursos del estudiante con estado de lectura.
- `PUT /api/v1/portal/student/announcements/{id}/read`: marca un comunicado como leído.
- `GET /api/v1/portal/student/coursework`: materiales y tareas de los cursos del estudiante.
- `POST /api/v1/portal/student/tasks/{id}/submission`: registra o actualiza la entrega de una tarea.
- `GET /api/v1/requests`: bandeja administrativa de solicitudes académicas.
- `PUT /api/v1/requests/{id}`: aprueba o rechaza una solicitud académica.
- `GET /api/v1/portal/student/requests`: solicitudes y trámites del estudiante autenticado.
- `POST /api/v1/portal/student/requests`: registra una solicitud académica.
- `PUT /api/v1/portal/student/requests/{id}/cancel`: cancela una solicitud pendiente.
- `PUT /api/v1/portal/teacher/evaluations/{id}/publish`: publica u oculta las notas de una evaluación para los estudiantes.
- `GET /api/v1/portal/teacher/sections/{id}/gradebook`: libro de notas consolidado con evaluaciones, estudiantes, promedio y estado.
- `PUT /api/v1/portal/teacher/sections/{id}/gradebook`: guarda cambios de notas en lote, limpia celdas y devuelve la matriz recalculada.
- `GET /api/v1/portal/teacher/sections/{id}/gradebook.xlsx`: exporta el libro consolidado en Excel con formato y panel congelado.
- `GET /api/v1/portal/teacher/evaluations/{id}/rubric`: obtiene los criterios y competencias de la rúbrica.
- `PUT /api/v1/portal/teacher/evaluations/{id}/rubric`: crea o reemplaza los criterios; los pesos deben sumar 100.
- `GET /api/v1/portal/teacher/evaluations/{id}/students/{studentId}/rubric`: puntajes de rúbrica del estudiante.
- `PUT /api/v1/portal/teacher/evaluations/{id}/students/{studentId}/rubric`: puntúa criterios, calcula y actualiza la nota.
- `GET /api/v1/portal/student/evaluations/{id}/rubric`: consulta de solo lectura de la rúbrica y competencias del estudiante.
- `GET /api/v1/portal/teacher/sections/{id}/messages`: conversaciones de mensajería de la sección.
- `POST /api/v1/portal/teacher/sections/{id}/messages/{studentId}`: envía un mensaje directo a un estudiante.
- `POST /api/v1/portal/teacher/sections/{id}/messages/{studentId}/attachment`: envía un mensaje con adjunto.
- `POST /api/v1/portal/teacher/sections/{id}/messages/broadcast`: envía un mensaje a todos los estudiantes de la sección.
- `GET /api/v1/portal/student/messages`: conversaciones del estudiante.
- `POST /api/v1/portal/student/messages/{sectionId}/{teacherId}/attachment`: responde a un docente con un adjunto.
- `GET /api/v1/files/messages/{id}`: descarga autenticada del adjunto de un mensaje.
- `GET /api/v1/portal/messages/stream`: canal SSE autenticado para recibir mensajes en tiempo real.
- `POST /api/v1/portal/teacher/evaluations/{id}/students/{studentId}/change-requests`: solicita un cambio de nota con motivo.
- `POST /api/v1/portal/teacher/sections/{id}/act-rectification-requests`: solicita la rectificación de un acta cerrada.
- `POST /api/v1/portal/teacher/sections/{id}/act-closure-requests`: solicita el cierre formal del acta.
- `GET /api/v1/portal/teacher/sections/{id}/grade-reviews`: revisiones de nota solicitadas por estudiantes.
- `PUT /api/v1/portal/teacher/grade-reviews/{id}`: aprueba o rechaza una revisión de nota.
- `POST /api/v1/portal/student/evaluations/{id}/review-requests`: solicita la revisión de una nota publicada.
- `GET /api/v1/portal/student/review-requests`: estado de las revisiones solicitadas por el estudiante.
- `GET /api/v1/notifications/preferences`: preferencias de correo y push del usuario.
- `PUT /api/v1/notifications/preferences`: actualiza las preferencias de notificación.
- `GET /api/v1/portal/teacher/sections/{id}/docente-requests`: solicitudes de cambio de nota y rectificación de la sección.
- `GET /api/v1/coordinator/requests`: bandeja de solicitudes docentes para coordinación.
- `PUT /api/v1/coordinator/requests/{id}`: aprueba o rechaza una solicitud docente y aplica sus efectos.
- `GET /api/v1/portal/student/notifications`: notificaciones persistentes del estudiante.
- `GET /api/v1/portal/student/notifications/unread-count`: cantidad de notificaciones sin leer.
- `PUT /api/v1/portal/student/notifications/{id}/read`: marca una notificación como leída.
- `PUT /api/v1/portal/student/notifications/read-all`: marca todas las notificaciones como leídas.
- `GET /api/v1/portal/student/teacher-evaluations`: evaluaciones docentes registradas por el estudiante.
- `POST /api/v1/portal/student/sections/{id}/teacher-evaluation`: registra o actualiza la evaluación docente.
- `GET /api/v1/portal/teacher/sections/{id}/teacher-evaluations`: evaluaciones anónimas recibidas por el docente.
- `GET /api/v1/portal/student/payments`: estado de cuenta y obligaciones del estudiante.
- `GET /api/v1/files/materials/{id}`: descarga autenticada del archivo de un material.
- `GET /api/v1/files/submissions/{id}`: descarga autenticada del archivo de una entrega.
- `GET /api/v1/files/justifications/{id}`: descarga autenticada del sustento de una justificación.
- `GET /api/v1/portal/teacher/sections/{id}/evaluations`: evaluaciones de una sección propia.
- `POST /api/v1/portal/teacher/sections/{id}/evaluations`: crea una evaluación en una sección propia.
- `PUT /api/v1/portal/teacher/evaluations/{id}`: actualiza una evaluación propia.
- `GET /api/v1/portal/teacher/sections/{id}/attendance/history`: historial acumulado de asistencia de la sección.
- `GET /api/v1/portal/teacher/sections/{id}/justifications`: justificaciones de asistencia de la sección.
- `PUT /api/v1/portal/teacher/justifications/{id}`: aprobación o rechazo de una justificación.
- `GET /api/v1/portal/teacher/sections/{id}/announcements`: comunicados de la sección con estadística de lectura.
- `POST /api/v1/portal/teacher/sections/{id}/announcements`: publica un comunicado en la sección.
- `DELETE /api/v1/portal/teacher/announcements/{id}`: retira un comunicado propio.
- `GET /api/v1/portal/teacher/sections/{id}/report.pdf`: reporte PDF con evaluaciones, promedios, asistencia y estado del acta.
- `GET /api/v1/portal/teacher/sections/{id}/materials`: materiales publicados en la sección.
- `POST /api/v1/portal/teacher/sections/{id}/materials`: publica un material o enlace.
- `DELETE /api/v1/portal/teacher/materials/{id}`: retira un material.
- `GET /api/v1/portal/teacher/sections/{id}/tasks`: tareas de la sección con número de entregas.
- `POST /api/v1/portal/teacher/sections/{id}/tasks`: publica una tarea.
- `DELETE /api/v1/portal/teacher/tasks/{id}`: retira una tarea.
- `GET /api/v1/portal/teacher/tasks/{id}/submissions`: entregas registradas de una tarea.
- `PUT /api/v1/portal/teacher/submissions/{id}`: califica una entrega con retroalimentación.
- `GET /api/v1/portal/teacher/sections/{id}/acta/preview`: vista previa del acta con promedios preliminares.

---

## Seguridad

- Contraseñas cifradas con BCrypt y política de complejidad mínima.
- JWT firmado, sin estado, con separación entre token de acceso y de refresco.
- Refresh token en cookie `HttpOnly` (`SameSite=Strict`, `Path=/api/v1/auth`) con `Secure` configurable mediante `COOKIE_SECURE`.
- Rotación y revocación del token de refresco; el logout invalida la sesión y borra la cookie.
- Recuperación de contraseña con token de un solo uso: solo se persiste su hash SHA-256, expira en 30 minutos y se invalidan los tokens previos.
- Límite de solicitudes de recuperación por IP y correo con auditoría enmascarada y respuesta genérica.
- Limpieza programada de tokens de recuperación usados/expirados y códigos MFA consumidos.
- Autorización por permisos en cada operación del backend.
- Bloqueo de cuenta tras 5 intentos fallidos durante 15 minutos.
- Límite de intentos de login por IP con respuesta HTTP 429.
- Cabeceras de seguridad: `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Strict-Transport-Security`, `Content-Security-Policy`, `Permissions-Policy` (`geolocation=(), microphone=(), camera=()`) y `Cross-Origin-Opener-Policy: same-origin`. Nginx añade además `Cross-Origin-Resource-Policy: same-origin`.
- CORS restringido a orígenes configurados, con credenciales para permitir la cookie de refresh.
- Actuator endurecido: health/info públicos; métricas y Prometheus solo para `ROLE_UNIVERSIDAD` o para el token de servicio `METRICS_TOKEN` enviado en `X-Metrics-Token`.
- Credenciales y secretos fuera del repositorio mediante `.env`.
- Auditoría inmutable de operaciones sensibles.
- Autenticación multifactor (MFA/TOTP) con códigos de recuperación de un solo uso almacenados como hash y bloqueo temporal tras intentos fallidos.

---

## Calidad y pruebas

| Ámbito | Herramientas | Resultado |
| :--- | :--- | :--- |
| Backend | JUnit 5, Mockito, MockMvc, `@DataJpaTest`, ArchUnit | 471 pruebas, 0 fallos |
| Frontend | Vitest 5, jsdom, oxlint | 239 pruebas, 0 fallos |
| Cobertura | JaCoCo, umbral obligatorio del 55 % | 71,4 % de líneas |
| E2E | Playwright + Chrome/Chromium | 9 pruebas de humo de los tres roles y responsive |
| Accesibilidad | axe-core y pruebas de teclado | 0 violaciones en las vistas y viewports verificados |
| Integración continua | GitHub Actions | Java 21 y Node 24 en cada push o pull request a `main` y `develop` |

### Ejecutar las pruebas

```powershell
# Backend (Windows)
cd backend
.\mvnw.cmd verify

# Backend (Linux/macOS)
./mvnw verify

# Frontend
cd frontend
npm ci
npm run lint
npm test
npm run build
```

El pipeline de integración continua ejecuta `mvn verify` en el backend y `npm ci`, lint, pruebas y build en el frontend. Cada cambio debe mantener las pruebas en verde y la cobertura por encima del umbral configurado.

---

## Consideraciones

- Las cuentas de demostración deben cambiarse antes de usar el sistema en un entorno real.
- El asistente funciona en modo local por defecto. La integración con OpenAI es opcional y requiere `OPENAI_API_KEY`.
- Docker Compose está pensado para desarrollo y demostración. Un despliegue productivo requiere TLS, gestión externa de secretos, monitoreo y una política de respaldos.
- Los datos de MySQL persisten en el volumen `mysql_data`. El comando `docker compose down -v` elimina ese volumen y todos los datos.
- Los puertos por defecto de Docker Compose son configurables para evitar conflictos con otros servicios del equipo.

---

## Autor

**Iván Echajay** — [github.com/ivanechajay07](https://github.com/ivanechajay07)

Proyecto desarrollado como sistema de gestión académica universitaria.
