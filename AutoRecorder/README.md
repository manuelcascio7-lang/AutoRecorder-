# AutoRecorder

App Android per registrazione audio automatica: 6 sessioni da 2 ore ciascuna (12 ore totali), funziona con schermo spento.

## Come ottenere l'APK (senza installare nulla sul PC)

### Passo 1 — Crea account GitHub
Vai su https://github.com e registrati (gratis).

### Passo 2 — Crea un nuovo repository
- Clicca sul "+" in alto a destra → "New repository"
- Nome: `AutoRecorder`
- Spunta "Public"
- Clicca "Create repository"

### Passo 3 — Carica i file
- Nella pagina del repository, clicca "uploading an existing file"
- Trascina TUTTI i file e cartelle di questo progetto
- (Assicurati di caricare anche la cartella `.github/workflows/`)
- Clicca "Commit changes"

### Passo 4 — Aspetta la build (5-10 minuti)
- Vai sulla tab "Actions" del tuo repository
- Vedrai un job in esecuzione: "Build APK"
- Quando diventa verde ✓, clicca sul job

### Passo 5 — Scarica l'APK
- In fondo alla pagina del job, trovi "Artifacts"
- Clicca su "AutoRecorder-APK" per scaricare lo zip
- Estrailo: dentro c'è `app-debug.apk`

### Passo 6 — Installa sul telefono Android
1. Trasferisci l'APK sul telefono (via USB, email, Drive...)
2. Su Android: Impostazioni → Sicurezza → Installa app da origini sconosciute → Abilita per il browser/gestore file
3. Apri l'APK dal gestore file e installa

### Passo 7 — Configurazione importante PRIMA di usare
**Disabilita ottimizzazione batteria per AutoRecorder:**
- Impostazioni → App → AutoRecorder → Batteria → Non ottimizzare

Questo impedisce ad Android di sospendere l'app durante la notte.

---

## Utilizzo
1. Apri AutoRecorder
2. Dai i permessi al microfono quando richiesto
3. Premi **AVVIA REGISTRAZIONE**
4. Spegni lo schermo — l'app continua a registrare in background
5. Trovi i file audio in: `Gestione File → Android → data → com.autorecorder → files`

## Dettagli tecnici
- 6 sessioni da 2 ore = 12 ore totali
- Formato: M4A (AAC 128kbps, 44.1kHz)
- Servizio in background con WakeLock (CPU attiva anche a schermo spento)
- Notifica persistente durante la registrazione
