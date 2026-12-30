# FreeFileSync Android

Progetto personale Android 13+ basato sul sorgente FreeFileSync 14.14.

## Obiettivo
Portare su Android il maggior numero possibile di funzionalità del programma desktop, con interfaccia nativa e adattamenti specifici del sistema operativo.

## Stato
Questa prima struttura è soltanto l'impalcatura Android e la pipeline di compilazione. **Non contiene ancora il motore FreeFileSync né funzionalità di sincronizzazione operative.** Le funzioni verranno aggiunte e verificate per fasi.

## Architettura prevista
- Kotlin e Jetpack Compose per l'interfaccia.
- C++/NDK e JNI per le parti del motore originale effettivamente riutilizzabili.
- Storage Access Framework per l'accesso autorizzato alle cartelle.
- Implementazione SMB separata per NAS e condivisioni di rete.
- WorkManager e componenti Android per attività pianificate.
- Widget Android configurabili per singole attività.

## Requisiti
- Android 13 (API 33) o superiore.
- JDK 17 per la compilazione.
- Android SDK e NDK, secondo le fasi che introdurranno il codice nativo.

## Build
La GitHub Action compila l'APK debug e lo pubblica come artefatto quando il progetto è compilabile.

## Licenze
Il sorgente FreeFileSync e le librerie di terze parti devono mantenere le rispettive licenze e avvisi. Prima di integrare o modificare componenti, verificare i termini applicabili anche all'uso personale.
