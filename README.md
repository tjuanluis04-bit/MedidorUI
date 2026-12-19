# Medidor UI

Burbuja flotante para medir botones, íconos y textos de cualquier app. Muestra las medidas en **dp** (la unidad de Android), y también en px y mm.

## Cómo compilarla
1. Crea un repositorio en GitHub y sube **todo** el contenido de esta carpeta, incluida la carpeta oculta `.github`
   (si tu navegador no la deja subir, crea el archivo a mano: *Add file → Create new file* y escribe como nombre
   `.github/workflows/build-apk.yml`, y pega el contenido del archivo del mismo nombre).
2. Entra a la pestaña **Actions → Compilar APK → Run workflow** (también corre sola cada vez que subes cambios).
3. Al terminar, abre la ejecución y descarga el artefacto **MedidorUI-APK**. Descomprímelo e instala `app-debug.apk`.

La firma es fija, así que puedes instalar versiones nuevas encima sin desinstalar.

## Primer uso
1. Abre **Medidor UI** y toca **Permitir** en el paso 1 (*Mostrar sobre otras apps*).
2. Paso 2 (opcional, para medir con un toque): **Activar** la lectura de pantalla.
   En Android 13 o superior, si sale un aviso de "ajuste restringido": Información de la app → tres puntos → *Permitir ajustes restringidos*, y vuelve a intentarlo.
3. Toca **Iniciar medidor**, abre la app que quieres medir y toca la burbuja naranja.

## Herramientas
- **Elemento**: toca algo y verás su tamaño, posición y distancia a los bordes. *Padre* e *Hijo* suben o bajan un nivel; *Comparar* mide el espacio entre dos elementos.
- **Regla**: dibuja una caja y ajústala. Sirve para imágenes y dibujos que no se detectan solos.
- **Cuadrícula**: rejilla de 8 o 4 dp sobre la app.

La app no tiene permiso de Internet y no guarda nada.
