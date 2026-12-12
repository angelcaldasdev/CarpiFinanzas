<p align="center">
  <img src="src/main/resources/static/img/logo-circulo.png" alt="Logo de CarpiFinanzas" width="150">
</p>

<h1 align="center">CarpiFinanzas</h1>

<p align="center">
  <strong>Chatbot de finanzas personales con IA.</strong><br>
  Registra tus gastos hablándole a un bot de Telegram y míralos en un dashboard que se actualiza en tiempo real.
</p>

<p align="center">
  <a href="https://t.me/CarpiFinanzas_bot"><img src="https://img.shields.io/badge/Abrir_el_bot-Telegram-26A5E4?style=for-the-badge&logo=telegram&logoColor=white" alt="Abrir el bot en Telegram"></a>
  <a href="https://carpifinanzas.onrender.com/"><img src="https://img.shields.io/badge/Ver_el_demo-Dashboard-1F3A66?style=for-the-badge&logo=chartdotjs&logoColor=white" alt="Ver el dashboard demo"></a>
</p>

> ⏳ El demo usa el plan gratuito de Render: si nadie lo visitó hace un rato, la primera carga puede tardar hasta un minuto.

<!-- Agrega aquí una captura o GIF del dashboard: ![Dashboard](docs/dashboard.png) -->

## 🛠️ Hecho con

| | Herramientas |
|---|---|
| **Backend** | ![Java](https://img.shields.io/badge/Java_17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white) ![Spring Boot](https://img.shields.io/badge/Spring_Boot_3.5-6DB33F?style=for-the-badge&logo=springboot&logoColor=white) ![Maven](https://img.shields.io/badge/Maven-C71A36?style=for-the-badge&logo=apachemaven&logoColor=white) |
| **IA** | ![Spring AI](https://img.shields.io/badge/Spring_AI-6DB33F?style=for-the-badge&logo=spring&logoColor=white) ![Groq](https://img.shields.io/badge/Groq_(API_compatible_con_OpenAI)-F55036?style=for-the-badge) ![Whisper](https://img.shields.io/badge/Whisper_(voz)-412991?style=for-the-badge) |
| **Datos** | ![Spring Data JPA](https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=for-the-badge&logo=spring&logoColor=white) ![H2](https://img.shields.io/badge/H2_(local)-1F3A66?style=for-the-badge) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL_(producción)-4169E1?style=for-the-badge&logo=postgresql&logoColor=white) |
| **Mensajería** | ![Telegram](https://img.shields.io/badge/Telegram_Bot_API-26A5E4?style=for-the-badge&logo=telegram&logoColor=white) |
| **Dashboard** | ![HTML5](https://img.shields.io/badge/HTML5-E34F26?style=for-the-badge&logo=html5&logoColor=white) ![CSS3](https://img.shields.io/badge/CSS3-1572B6?style=for-the-badge&logo=css3&logoColor=white) ![JavaScript](https://img.shields.io/badge/JavaScript-F7DF1E?style=for-the-badge&logo=javascript&logoColor=black) ![Chart.js](https://img.shields.io/badge/Chart.js-FF6384?style=for-the-badge&logo=chartdotjs&logoColor=white) |
| **Despliegue** | ![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white) ![Render](https://img.shields.io/badge/Render-46E3B7?style=for-the-badge&logo=render&logoColor=black) ![Git](https://img.shields.io/badge/Git_&_GitHub-181717?style=for-the-badge&logo=github&logoColor=white) |

## ✨ Funciones

- 💬 **Lenguaje natural:** *"hoy compré pan por 2 soles"* → lo registra y lo categoriza solo (`Alimentación - Desayuno`).
- 🎙️ **Notas de voz** (transcritas con Whisper) y 📷 **fotos de boletas** (con un modelo de visión).
- 💰 **Consultas:** saldo actual, resúmenes por día, semana o mes, últimos movimientos y deshacer.
- 🐜 **Gastos hormiga:** detecta los gastos pequeños y frecuentes (de hasta S/ 10).
- 📊 **Dashboard** con tarjetas, gráfico de dona por categoría, barras por día y filtros con un clic.
- ⚡ **En vivo:** al registrar un gasto en Telegram, el panel se actualiza solo.
- 🔒 **Privado:** panel real con enlace temporal, y un modo **Ocultar montos** para tomar capturas.

### Comandos del bot

| Escribe | Qué hace |
|---|---|
| `panel` | 📊 Te envía un enlace temporal a tu dashboard con tus datos reales. |
| `reiniciar` | 🗑️ Borra todos tus movimientos (pide confirmar con `CONFIRMAR`). |
| Cualquier otro mensaje | 🤖 La IA lo interpreta: registrar, consultar, deshacer… |

## 🧩 Cómo funciona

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

El bot usa *long polling* (no necesita dirección pública) y procesa los mensajes en orden, para que *"tengo 500"* siempre se registre antes que *"gasté 5"*.

## 🔐 Privacidad y seguridad

| Ruta | Datos | Acceso |
|---|---|---|
| `/` y `/demo` | Ficticios, generados en memoria | Público |
| `/panel` | Tus movimientos reales | Solo con el enlace temporal del bot |

- Lista blanca de usuarios de Telegram (beta por invitación).
- Token aleatorio de 256 bits, ligado a tu usuario, que vence a los 60 minutos y vive solo en memoria.
- La API privada responde `401` sin token válido y no permite guardar en caché.
- Los datos de cada persona se guardan separados. El repositorio no contiene claves ni datos personales.

## 🚀 Ejecútalo con tu propio bot

**Necesitas:** JDK 17+, Maven, un bot creado con [@BotFather](https://t.me/BotFather) y una clave de [Groq](https://console.groq.com).

1. Crea `config/application.properties` en la raíz (está en `.gitignore`, tus secretos nunca se suben):

```properties
spring.ai.openai.api-key=TU_CLAVE_DE_GROQ
telegram.token=TOKEN_DE_TU_BOT_DE_BOTFATHER
carpi.telegram-usuarios-permitidos=TU_ID_DE_TELEGRAM
whatsapp.token=no-usado
whatsapp.phone-number-id=no-usado
whatsapp.verify-token=no-usado
carpi.numeros-permitidos=0
```

2. Compila y ejecuta:

```bash
mvn clean package
java -jar target/carpifinanzas-0.0.1-SNAPSHOT.jar
```

3. Abre `http://localhost:8080/` para el demo, y escríbele `panel` a tu bot para ver tus datos.

<details>
<summary>Propiedades opcionales</summary>

| Propiedad | Para qué sirve |
|---|---|
| `carpi.telegram-activo=false` | Apaga la escucha de Telegram (útil en tu PC si el mismo bot ya corre en un servidor; si no, Telegram da error 409). |
| `carpi.url-publica` | Dirección pública usada en el enlace de `panel`. Cámbiala por la tuya. |
| `carpi.panel-token-dev` y `carpi.panel-usuario-dev` | Atajo para probar `/panel` en local. **Solo en tu PC, nunca en el servidor.** |

</details>

El proyecto incluye un `Dockerfile` y está desplegado en Render, con los secretos como variables de entorno.

## 📚 Aprendizajes obtenidos

- Integrar un modelo de IA con **Spring AI**, usando herramientas (*function calling*) para que el bot registre y consulte datos.
- Conectarse a la **API de Telegram** con *long polling* y procesar mensajes de texto, voz y foto.
- Construir una **API REST** y un dashboard interactivo con **Chart.js**, con actualización en vivo.
- Proteger datos personales con **tokens temporales**, listas de acceso y separación por usuario.
- **Desplegar con Docker en Render**, manejar variables de entorno y trabajar con commits convencionales en Git.

## 👨‍💻 Autor

**Angel Caldas**

Estudiante de Ingeniería de Sistemas Computacionales, UPN.

En formación hacia el desarrollo Full Stack, con enfoque en Java, Spring Boot, Angular y TypeScript.

CarpiFinanzas nació de una necesidad real: dejar de perder el rastro de los gastos pequeños del día a día.

[![GitHub](https://img.shields.io/badge/GitHub-angelcaldasdev-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/angelcaldasdev)
[![LinkedIn](https://img.shields.io/badge/LinkedIn-Conectemos-0A66C2?style=for-the-badge&logo=linkedin&logoColor=white)](https://www.linkedin.com/in/TU-PERFIL)

⭐ Si te gustó el proyecto, deja una estrella en el repositorio. ¿Quieres probar el bot? Está en beta por invitación: escríbele y te mostrará tu número de acceso.