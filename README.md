<p align="center">
  <img src="src/main/resources/static/img/logo-circulo.png" alt="Logo de CarpiFinanzas" width="140">
</p>

<h1 align="center">🦫 CarpiFinanzas</h1>

<p align="center">
  Chatbot de finanzas personales con IA: registras tus gastos hablándole a un bot de Telegram
  y los ves en un dashboard que se actualiza en tiempo real.
</p>

<p align="center">
  <a href="https://carpifinanzas.onrender.com/"><strong>▶ Ver el dashboard demo</strong></a>
  ·
  <a href="https://t.me/CarpiFinanzas_bot"><strong>🦫 Abrir el bot en Telegram</strong></a>
</p>

> ⏳ El demo está en el plan gratuito de Render: si nadie lo visitó hace un rato, la primera carga puede tardar hasta un minuto.

<!-- Agrega aquí una captura o un GIF: ![Dashboard](docs/dashboard.png) -->

## ¿Qué hace?

Le escribes al bot como le escribirías a un amigo: *"hoy compré pan por 2 soles"*, *"cuánto tengo ahora"*. La IA entiende el mensaje, registra el movimiento, le asigna una categoría y te responde. Todo queda guardado y se muestra en un panel web.

## Funciones

**En el bot de Telegram**

- Registrar gastos e ingresos en lenguaje natural.
- Categorías automáticas y reutilizadas (`Alimentación - Desayuno`, `Transporte`, `Limpieza personal`…).
- Consultar el saldo actual y resúmenes por día, semana o mes.
- Historial de últimos movimientos y deshacer el último registro.
- Notas de voz: se transcriben con Whisper y se tratan como un mensaje escrito.
- Fotos de boletas o facturas (requiere un modelo de IA con visión).

**En el dashboard**

- Tarjetas con saldo, ingresos, gastos y **gastos hormiga** (gastos pequeños y frecuentes, de hasta S/ 10).
- Gráfico de dona por categoría y gráfico de barras por día.
- Filtro por periodo (7 días, 30 días, todo) y por categoría o día con un clic.
- **Actualización en vivo**: al registrar un gasto en Telegram, el panel se actualiza solo.
- Diseño responsive con modo oscuro automático.
- Botón **Ocultar montos** para tomar capturas sin exponer tus finanzas.

## Comandos del bot

| Escribe | Qué hace |
|---|---|
| `panel` | Te envía un enlace temporal a tu dashboard con tus datos reales. |
| `reiniciar` | Borra todos tus movimientos. Pide confirmar escribiendo `CONFIRMAR`; cualquier otro mensaje cancela. |
| `/start` | Mensaje de bienvenida. |
| Cualquier otra cosa | La IA lo interpreta (registrar, consultar, deshacer…). |

## Cómo funciona

```mermaid
flowchart LR
    U[Usuario en Telegram] -->|texto, voz o foto| R[TelegramReceptor<br>long polling]
    R --> P[ProcesadorTelegram]
    P -->|nota de voz| W[Whisper en Groq]
    P --> A[AsistenteFinanzas<br>Spring AI]
    A --> H[HerramientasFinanzas]
    H --> D[(Base de datos<br>Spring Data JPA)]
    D --> API[API REST<br>/api/demo y /api/panel]
    API --> F[Dashboard<br>HTML + Chart.js]
```

El bot usa *long polling*: pregunta a Telegram si hay mensajes nuevos, así que no necesita una dirección pública ni ngrok. Los mensajes se procesan uno a uno y en orden, para que *"tengo 500"* siempre se registre antes que *"gasté 5"*.

## Dos dashboards, dos niveles de privacidad

| Ruta | Datos | Acceso |
|---|---|---|
| `/` y `/demo` | Ficticios, generados en memoria con semilla fija (nunca se guardan) | Público |
| `/panel` | Tus movimientos reales | Solo con el enlace temporal que genera el bot |

**Seguridad del panel privado**

- Lista blanca de usuarios: solo los IDs de Telegram autorizados pueden usar el bot (beta por invitación).
- El enlace lleva un token aleatorio de 256 bits, ligado a tu usuario, que vence a los 60 minutos y vive solo en memoria.
- La API privada responde `401` sin un token válido y envía `Cache-Control: no-store`.
- El token se mueve a la sesión del navegador y se quita de la barra de direcciones. No se escribe en los logs.
- Los datos de cada persona se guardan separados (`tg-<ID de Telegram>`).
- La página del panel lleva `noindex` y `no-referrer`.

## Tecnologías

Java 17 · Spring Boot 3.5 · Spring AI (Groq, API compatible con OpenAI) · Spring Data JPA · H2 (desarrollo local) · PostgreSQL (producción) · Telegram Bot API · HTML, CSS y JavaScript con Chart.js · Docker · Render

## Estructura del proyecto

```
src/main/java/com/carpifinanzas/
├── config/          Configuración de la IA y de las páginas web
├── dashboard/       API del dashboard (demo y panel privado), tokens y datos de demostración
├── herramientas/    Funciones que la IA puede ejecutar (registrar, consultar, deshacer…)
├── modelo/          Entidades: Movimiento y TipoMovimiento
├── repositorio/     Acceso a la base de datos
├── servicio/        AsistenteFinanzas: la conversación con la IA
├── telegram/        Receptor, cliente y procesador de mensajes
├── web/             Endpoint /ping
└── whatsapp/        Integración inicial, sin uso actualmente
src/main/resources/static/   Dashboard (HTML, CSS, JS e imágenes)
```

## Ejecutarlo con tu propio bot

**Necesitas:** JDK 17 o superior, Maven, un bot de Telegram y una clave de [Groq](https://console.groq.com).

1. En Telegram, habla con [@BotFather](https://t.me/BotFather), usa `/newbot` y guarda el token.
2. Averigua tu ID de Telegram: escríbele a tu bot y te lo mostrará (o usa @userinfobot).
3. Crea el archivo `config/application.properties` en la raíz del proyecto. Está en `.gitignore`, así que **tus secretos nunca se suben al repositorio**:

```properties
spring.ai.openai.api-key=TU_CLAVE_DE_GROQ
telegram.token=TOKEN_DE_TU_BOT_DE_BOTFATHER
carpi.telegram-usuarios-permitidos=TU_ID_DE_TELEGRAM
whatsapp.token=no-usado
whatsapp.phone-number-id=no-usado
whatsapp.verify-token=no-usado
carpi.numeros-permitidos=0
```

Para dar acceso a más personas, agrega sus IDs separados por comas, sin espacios.

4. Compila y ejecuta:

```bash
mvn clean package
java -jar target/carpifinanzas-0.0.1-SNAPSHOT.jar
```

También puedes abrir el proyecto en NetBeans y ejecutar `CarpiFinanzasApplication`.

5. Abre `http://localhost:8080/` para ver el demo. Para tu panel real, escríbele `panel` a tu bot.

**Propiedades opcionales**

| Propiedad | Para qué sirve |
|---|---|
| `carpi.telegram-activo=false` | Apaga la escucha de Telegram. Útil en tu PC cuando el mismo bot ya corre en otro servidor (si no, Telegram responde error 409). |
| `carpi.url-publica` | Dirección pública que se usa en el enlace de `/panel`. Por defecto apunta al despliegue de este proyecto: cámbiala por la tuya. |
| `carpi.panel-token-dev` y `carpi.panel-usuario-dev` | Atajo para probar `/panel` en local sin pasar por el bot. **Solo en tu PC, nunca en el servidor.** |

## Despliegue

El proyecto incluye un `Dockerfile` y está desplegado en Render. Los secretos se configuran como variables de entorno del servicio, no en el código. El endpoint `/ping` responde `ok` y sirve para comprobar que el servicio está vivo.

## Privacidad

- Los datos del demo son ficticios.
- Esta es una beta de prueba: no registres información sensible. Cualquier persona puede borrar todo lo suyo con el comando `reiniciar`.
- El repositorio no contiene claves, tokens ni datos personales.

## Ideas para el futuro

- Códigos de invitación para la beta.
- Límites de uso por persona.
- Presupuestos y alertas por categoría.
- Exportar a CSV o Excel.
- Pruebas automatizadas.

## Autor

Hecho por [Angel Caldas](https://github.com/angelcaldasdev). Si pruebas el proyecto o tienes ideas, abre un *issue* o escríbeme.