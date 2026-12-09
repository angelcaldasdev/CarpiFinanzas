# 🦫 CarpiFinanzas

Chatbot de finanzas personales por WhatsApp. Java 17 + Spring Boot 3.5 + Spring AI 1.1.

## Qué hace
- Escribes "hoy compré 2 soles de pan para el desayuno" → guarda S/ 2.00 en *Alimentación - Desayuno*.
- Notas de voz → se transcriben (Whisper) y se registran igual.
- Foto de una boleta → el modelo lee los montos y registra los gastos.
- "¿Cuánto tengo ahora?", "¿cuánto gasté esta semana / este mes?" → responde con tu saldo y gastos por categoría.

## 1. Abrir en NetBeans
File → Open Project → selecciona la carpeta `CarpiFinanzas` (NetBeans detecta el `pom.xml`).
Necesitas JDK 17 o superior (Tools → Java Platforms).

## 2. Variables de entorno (nunca subas claves a GitHub)
| Variable | Qué es |
|---|---|
| `OPENAI_API_KEY` | Clave de platform.openai.com |
| `WHATSAPP_TOKEN` | Token de acceso de Meta (el temporal dura 24 h) |
| `WHATSAPP_PHONE_ID` | "Phone number ID" del número de prueba de Meta |
| `WHATSAPP_VERIFY_TOKEN` | Una frase que inventas tú (ej. `carpi-secreto-123`) |
| `CARPI_NUMERO_PERMITIDO` | Tu número con código de país, sin +. Ej: `51999999999` |

En Windows: `setx OPENAI_API_KEY "sk-..."` (y las demás) y luego **reinicia NetBeans**.

## 3. WhatsApp Cloud API (Meta)
1. Entra a developers.facebook.com → Create App → tipo *Business* → agrega el producto **WhatsApp**.
2. En *API Setup* verás un número de prueba, su *Phone number ID* y un token temporal.
3. Agrega tu número personal como destinatario de prueba.
4. Para que Meta llegue a tu PC necesitas una URL pública: instala **ngrok** y ejecuta `ngrok http 8080`.
5. En *Configuration* → Webhook: Callback URL = `https://TU-URL.ngrok-free.app/webhook`, Verify token = el de `WHATSAPP_VERIFY_TOKEN`.
6. Suscríbete al campo **messages**.

## 4. Ejecutar
Clic derecho en `CarpiFinanzasApplication.java` → Run File. Luego escríbele al número de prueba:
1. "Tengo 500 soles de saldo inicial"
2. "Hoy compré 1 shampoo de 1.30"
3. "¿Cuánto tengo ahora?"

Consola de la base de datos: http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:file:./datos/carpifinanzas`, usuario `sa`, sin contraseña).

## Si NetBeans marca error en un import
Pulsa Alt+Enter sobre la línea roja. Si `transcribe(...)` no existe en tu versión, avísame y lo ajustamos.

## Próximos pasos
Memoria de conversación · presupuestos por categoría · reporte semanal automático · MySQL · multiusuario · pasar de número de prueba a número real de producción.
