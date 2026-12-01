# RELEASE — подпись и релизы

## Debug-подпись (единая для CI и локальной сборки)

Debug-сборки подписываются ключом `app-android/debug.keystore` (PKCS12, alias `androiddebugkey`, пароли `android`), который **намеренно закоммичен** — это debug-only ключ, не секрет. Благодаря этому CI (GitHub Actions) и локальная сборка в Android Studio дают **одну и ту же подпись**, и обновления ставятся поверх без удаления приложения. Релизный ключ описан ниже и никогда не коммитится.

## Android keystore

Один раз локально (не в CI):

```bash
keytool -genkeypair -v \
  -keystore finhorizons-release.jks \
  -alias finhorizons \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass <STORE_PASSWORD> -keypass <KEY_PASSWORD> \
  -dname "CN=finhorizons, O=private"
```

- `finhorizons-release.jks` **никогда не коммитить** (уже в `.gitignore`: `*.jks`, `*.keystore`) и не отправлять в чат. Хранить офлайн в менеджере паролей / зашифрованном архиве. Потеря keystore = невозможность обновлять приложение под тем же пакетом.
- В GitHub-репозиторий → Settings → Secrets and variables → Actions добавляем секреты:
  - `KEYSTORE_BASE64` — `base64 -w0 finhorizons-release.jks`
  - `KEYSTORE_PASSWORD`, `KEY_ALIAS` (= `finhorizons`), `KEY_PASSWORD`
- Секреты используются только в workflow релиза; в коде и документации паролей нет.

## Релизный поток

1. Версия — в `gradle.properties` (`versionName`) и тег git `vX.Y.Z` (SemVer).
2. `git tag vX.Y.Z && git push origin vX.Y.Z` → workflow `.github/workflows/release.yml` собирает подписанный release-APK (позже AAB и desktop AppImage/deb) и прикладывает артефакты к релизу.
3. Перед релизом: прогон на свежей базе и на реальной пользовательской базе, сравнение контрольных сумм после миграции (см. docs/SPEC.md §5).

## iOS (последняя очередь)

Потребуется Mac + Xcode + Apple Developer аккаунт; подпись — через certificates в Keychain и экспорт p12 в секреты CI по аналогии.
