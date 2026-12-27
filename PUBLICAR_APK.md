# Cómo publicar el APK de Localify

Esta guía te permite generar el APK oficial **firmado con tu propia llave** mediante GitHub Actions y compartirlo mediante un enlace directo en **Google Drive** o tu **página web**.

> **Importante:** No se modificó la configuración de firma del proyecto. Localify ya lee `KEYSTORE_PATH`, `STORE_PASSWORD` y `KEY_PASSWORD` automáticamente usando el alias **`upload`**.

---

## 1. Conecta este proyecto a GitHub
Usa el botón de **GitHub** en AI Studio para subir este proyecto a un repositorio propio (puedes dejarlo privado o público).

---

## 2. Crea tu Keystore propio (solo una vez)
Ejecuta este comando en una terminal (necesitas tener Java JDK instalado):

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

- El alias **debe ser exactamente `upload`** para coincidir con `app/build.gradle.kts`.
- **Guarda una copia privada** de `my-upload-key.jks` y de tus contraseñas fuera de GitHub. Si los pierdes, Android no permitirá actualizar la app sobre versiones anteriores.
- `.gitignore` ya bloquea `*.jks`, `*.keystore`, `*.p12` y `*.apk` para que nunca los subas por accidente.

---

## 3. Convierte el Keystore a Base64
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Clipboard
  ```
- **macOS:**
  ```bash
  base64 -i my-upload-key.jks | tr -d '\n' | pbcopy
  ```
- **Linux:**
  ```bash
  base64 -w 0 my-upload-key.jks
  ```

---

## 4. Agrega los 3 Secrets en GitHub
En tu repositorio ve a **Settings → Secrets and variables → Actions → New repository secret** y crea exactamente estos tres:

| Nombre del Secret | Valor |
| --- | --- |
| `UPLOAD_KEYSTORE_B64` | El texto Base64 generado en el paso 3 |
| `STORE_PASSWORD` | La contraseña del almacén (`keystore`) |
| `KEY_PASSWORD` | La contraseña de la llave (`upload`) |

---

## 5. Genera el APK automáticamente
Tienes dos formas:

1. **Manual (ideal para pruebas o Google Drive):**
   - Ve a la pestaña **Actions** en GitHub.
   - Elige **Build Signed Release APK** → **Run workflow**.
   - Al terminar, descarga `Localify-v4.0-release.apk` en la sección **Artifacts**.

2. **Con etiqueta de versión (crea enlace directo permanente en Releases):**
   ```bash
   git tag v4.0
   git push origin v4.0
   ```
   GitHub Actions compilará el APK firmado y lo publicará en **Releases**.

---

## 6. Compártelo por Google Drive o página web
- **Google Drive:** sube el `.apk` → clic derecho → **Compartir** → **Cualquier persona con el enlace** (Lector) y copia el enlace.
- **Página web:** sube el `.apk` a tu servidor o usa el enlace directo del archivo dentro de **GitHub Releases**.
- **Nota para quienes lo descargan:** como se instala fuera de Play Store, Android pedirá aceptar *"Instalar apps desconocidas"* la primera vez.

---

## 7. Futuras actualizaciones
Cuando quieras lanzar una nueva versión:
1. Sube `versionCode` (por ejemplo de `4` a `5`) y `versionName` (por ejemplo `"4.1"`) en `app/build.gradle.kts`.
2. Haz push a GitHub y ejecuta el workflow o crea el tag `v4.1`.
3. Al usar el mismo `my-upload-key.jks`, tus usuarios actualizarán Localify **sin perder** playlists, portadas ni configuraciones locales.
