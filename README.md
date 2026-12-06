# Răzvan Builder 0.1
Client Android 9+ pentru GitHub Actions. Creează un token fine-grained cu acces Actions Read and write doar pe proiectele alese. Selectează proiectul, fluxul și ramura. Pentru parametri poți introduce un obiect JSON, de exemplu `{"variant":"debug"}`, dacă fluxul definește acel input. Este necesar workflow_dispatch pentru pornire manuală. Verifică pașii înainte de lansare. Jurnalele și artefactele se deschid pe GitHub, unde poate fi necesară autentificarea.

## Compilare
JDK 17, Android SDK 35, Build Tools 35.0.0, zip. Setează ANDROID_HOME și rulează `bash build.sh`. Pentru semnare proprie setează KS la calea keystore-ului și PASS la parola sa. Fără KS se generează o cheie de test locală în build/. CI produce un APK de test cu cheie temporară care nu actualizează versiunea semnată separat.

Nu include compilator local pe telefon sau import ZIP.
