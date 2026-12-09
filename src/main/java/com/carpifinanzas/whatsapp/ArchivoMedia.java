package com.carpifinanzas.whatsapp;

/** Un archivo (audio o imagen) descargado desde WhatsApp. */
public record ArchivoMedia(byte[] contenido, String tipoMime) {
}
