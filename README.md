# Traductor contextual

App Android mínima: una notificación persistente que, al tocarla, captura la pantalla,
la manda a Gemini y muestra la traducción contextual en un panel flotante.

Sin dependencias externas. Sin servidor. Cada persona usa su propia API key gratuita de Google AI Studio.

## Novedades (v0.2)
- "Traducir a" es una lista de idiomas.
- Idiomas a ignorar (multi-selección): los mensajes en esos idiomas no se traducen.
- Modos: Normal, Informal, Con explicaciones (notas 💡) y Personalizado (tu propio prompt).
  El botón de la notificación cambia de modo sin abrir la app.
- Campo de instrucciones extra (o prompt completo en modo Personalizado).
- Interfaz en español, inglés y ruso; si el idioma del sistema no es uno de ellos, se elige al abrir por primera vez.

## Dónde cambiar cosas
- Nombre de la app: `android:label` en `AndroidManifest.xml`.
- Textos de la interfaz: `Strings.kt`.
- Lista de idiomas y nombres de los modos: `Langs.kt`.
- Prompts de cada modo: `buildPrompt` en `Gemini.kt`.
