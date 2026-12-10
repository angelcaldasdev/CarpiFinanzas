# 🦫 CarpiFinanzas

Chatbot de finanzas personales por Telegram. Registra gastos e ingresos escritos o por nota de voz,
crea categorías automáticamente y responde cuánto dinero tienes disponible.

## Tecnologías
Java 17 · Spring Boot 3.5 · Spring AI (Groq, API compatible con OpenAI) · Spring Data JPA · H2 · Telegram Bot API

## Funciones
- Registrar gastos e ingresos en lenguaje natural ("hoy compré 2 soles de pan para el desayuno")
- Categorías automáticas ("Alimentación - Desayuno", "Limpieza personal")
- Consultar saldo actual y resúmenes por día, semana o mes
- Historial de últimos movimientos y deshacer el último registro
- Notas de voz (transcripción con Whisper)

## Configuración
Los secretos NO están en el repositorio. Crea el archivo `config/application.properties`
en la raíz del proyecto (está en .gitignore) con este contenido:

    spring.ai.openai.api-key=TU_CLAVE_DE_GROQ
    telegram.token=TOKEN_DE_TU_BOT_DE_BOTFATHER
    carpi.telegram-usuarios-permitidos=TU_ID_DE_TELEGRAM
    whatsapp.token=no-usado
    whatsapp.phone-number-id=no-usado
    whatsapp.verify-token=no-usado
    carpi.numeros-permitidos=0

## Ejecutar
Abre el proyecto en NetBeans y ejecuta `CarpiFinanzasApplication`.

## Estado
Uso personal. Próximos pasos: fotos de facturas, despliegue y panel web.
