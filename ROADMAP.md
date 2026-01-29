# REMote - Detaillierte Roadmap

**Projektziel:** Intelligenter Weckalgorithmus, der mittels Machine Learning REM-Schlafphasen erkennt und den Nutzer im optimalen Zeitfenster weckt.

---

## Phase 1: ML-Modell & Datenanalyse

### 1.1 Datenbeschaffung & Exploration
- **Walch-Datensatz herunterladen**
  - Quelle: Apple Watch Sleep Detection Dataset
  - Format: CSV/HDF5 mit Zeitstempel, Herzfrequenz, Beschleunigung, PSG-Labels
  - Größe: ~50-200 GB je nach Umfang

- **Explorative Datenanalyse (EDA)**
  - Jupyter Notebook Setup
  - Visualisierung der Herzfrequenz-Kurven über Nächte
  - Korrelation zwischen HR-Variabilität und Schlafphasen
  - Analyse der Bewegungsmuster
  - Verteilung der Schlafphasen (Wake, N1, N2, N3, REM)

### 1.2 Daten-Preprocessing
- **Feature Engineering**
  - 30-Sekunden-Fenster erstellen
  - Rolling Statistics: Mean, Std, Min, Max der HR
  - FFT-Features: Frequenzdomäne der HR-Variabilität
  - Beschleunigung: Magnitude, Varianz
  - Time-of-night Features (Stunden seit Schlafbeginn)

- **Normalisierung**
  - Z-Score Normalisierung für Herzfrequenz
  - Min-Max Scaling für Beschleunigung
  - Person-spezifische Normalisierung testen

- **Datensatz-Split**
  - Training: 70%
  - Validation: 15%
  - Test: 15%
  - Stratifizierung nach Personen (keine Person in beiden Sets)

### 1.3 Modellentwicklung

- **Baseline-Modelle**
  - Random Forest für einfachen Vergleich
  - XGBoost als starkes Baseline-Modell

- **Deep Learning Architektur: CNN-LSTM Hybrid**
  
  **Warum diese Architektur?**
  - Bewährt für Schlafphasen-Klassifikation auf dem Walch-Datensatz
  - Kombiniert lokale Feature-Erkennung mit zeitlichem Kontext
  
  **CNN (Convolutional Neural Network) – "Die Augen"**
  - Filter scannen über jedes 30-Sek-Fenster
  - Erkennt lokale Muster: HR-Anstiege, Bewegungsspitzen, Variabilität
  - Lernt automatisch relevante Features (kein manuelles Feature-Engineering)
  - Output: Komprimierter Feature-Vektor pro Zeitfenster
  
  **LSTM (Long Short-Term Memory) – "Das Gedächtnis"**
  - Verarbeitet Sequenz der CNN-Feature-Vektoren
  - 3 Gates: Forget (was vergessen), Input (was merken), Output (was nutzen)
  - Erkennt zeitliche Abhängigkeiten: "Nach 90 Min Tiefschlaf kommt REM"
  - Versteht Schlafzyklen und Übergangsmuster
  
  **Datenfluss:**
  ```
  Fenster 1 → [CNN] → Features → ┐
  Fenster 2 → [CNN] → Features → ├→ [LSTM] → "REM" (87%)
  Fenster 3 → [CNN] → Features → ┘
  ```
  
  **Optional:** Attention-Mechanismus für wichtige Zeitabschnitte

- **Training Setup**
  - Framework: PyTorch oder TensorFlow/Keras
  - Loss: Weighted Cross-Entropy (REM ist unterrepräsentiert)
  - Optimizer: Adam mit Learning Rate Scheduling
  - Regularisierung: Dropout, L2
  - Early Stopping basierend auf Validation F1-Score

### 1.4 Training vs. Inferenz (Deployment-Strategie)

**Training (ressourcenintensiv)**
- Wo: Externer Server mit vielen CPU-Kernen / GPU
- Dauer: Stunden bis Tage
- Einmalig (+ gelegentliches Re-Training)

**Inferenz (ressourcenleicht)**
- Wo: Heimserver (ESPRIMO Q556/2)
  - CPU: Intel i5-7400T (4 Kerne @ 3.0GHz)
  - RAM: 8 GB
- Anforderung: 1 Vorhersage pro 30 Sekunden
- Geschätzte Inferenzzeit: <100ms pro Vorhersage (CPU reicht locker)

**Warum das funktioniert:**
| | Training | Inferenz |
|---|---|---|
| Berechnung | Millionen Gewichts-Updates | 1x Forward-Pass |
| Batch-Größe | 32-128 Samples parallel | 1 Sample |
| Speicher | Gradienten + Optimizer-State | Nur Modell-Gewichte |
| Hardware | GPU / viele CPUs | Schwache CPU reicht |

**Workflow:**
1. Training auf externem Server → Modell-Datei (.onnx / .pt)
2. Modell-Datei auf Heimserver kopieren
3. ONNX-Runtime für optimierte CPU-Inferenz

### 1.4 Modell-Evaluation
- **Metriken**
  - F1-Score pro Klasse (besonders REM wichtig)
  - Confusion Matrix
  - Cohen's Kappa
  - Spezifität und Sensitivität für REM-Detektion

- **Modell-Export**
  - Konvertierung zu ONNX oder TensorFlow Lite
  - Quantisierung für schnellere Inferenz
  - Benchmark auf CPU (Server-Umgebung simulieren)

---

## Phase 2: Datenerfassung & Hardware-Validierung

### 2.1 Samsung Galaxy Watch – Sensor-Daten

**Wichtige Sensoren für Schlafphasen-Erkennung:**

| Sensor | Warum wichtig | Sampling Rate | API |
|--------|---------------|---------------|-----|
| **Herzfrequenz (HR)** | REM = hohe HR-Variabilität, Tiefschlaf = stabile niedrige HR | 1 Hz (1x/Sek) | Health Services API |
| **Beschleunigung (Accel)** | Bewegung = wach/leichter Schlaf, keine Bewegung = Tiefschlaf | 10-50 Hz | Sensor Manager |
| **PPG Raw** (optional) | Für HRV-Berechnung (Intervalle zwischen Herzschlägen) | 25 Hz | Health Services API |

**Datenformat pro Eintrag:**
```
{
  "timestamp": 1706540400000,  // Unix ms
  "hr_bpm": 58,                // Herzfrequenz
  "accel_x": 0.12,             // Beschleunigung X (m/s²)
  "accel_y": -9.78,            // Beschleunigung Y
  "accel_z": 0.34              // Beschleunigung Z
}
```

### 2.2 WearOS App Architektur (Kotlin)

**Technologie-Stack:**
- Sprache: Kotlin
- Sensor-Zugriff: Android Sensor Manager + Health Services API
- Hintergrund: Foreground Service (überlebt Bildschirm-aus)
- Lokale Speicherung: Room Database (SQLite)
- Datenübertragung: Wearable Data Layer API

**Projekt-Struktur:**
```
wear/
├── src/main/
│   ├── java/com/remote/wear/
│   │   ├── MainActivity.kt           # Start/Stop UI
│   │   ├── SensorService.kt          # Foreground Service
│   │   ├── SensorCollector.kt        # HR + Accel Sampling
│   │   ├── DataRepository.kt         # Room DB Zugriff
│   │   └── DataSyncManager.kt        # Sync zu Phone
│   ├── res/
│   │   └── layout/activity_main.xml
│   └── AndroidManifest.xml           # Permissions + Service
└── build.gradle.kts
```

**Wichtige Permissions (AndroidManifest.xml):**
```xml
<uses-permission android:name="android.permission.BODY_SENSORS" />
<uses-permission android:name="android.permission.ACTIVITY_RECOGNITION" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.WAKE_LOCK" />
```

### 2.3 Sensor-Abfrage (Code-Beispiele)

**Herzfrequenz via Health Services API:**
```kotlin
// Continuous HR monitoring
val healthClient = HealthServices.getClient(context)
val measureClient = healthClient.measureClient

measureClient.registerMeasureCallback(
    DataType.HEART_RATE_BPM,
    object : MeasureCallback {
        override fun onDataReceived(data: DataPointContainer) {
            val hr = data.getData(DataType.HEART_RATE_BPM)
                .lastOrNull()?.value?.toInt()
            hr?.let { saveToDatabase(it) }
        }
    }
)
```

**Beschleunigung via Sensor Manager:**
```kotlin
val sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

sensorManager.registerListener(
    object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            saveToDatabase(x, y, z)
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    },
    accelerometer,
    SensorManager.SENSOR_DELAY_NORMAL  // ~50ms = 20Hz
)
```

### 2.4 Datenübertragung Watch → Phone

**Option A: Wearable Data Layer (empfohlen)**
```kotlin
// Watch-Seite: Daten senden
val dataClient = Wearable.getDataClient(context)
val request = PutDataMapRequest.create("/sleep_data").apply {
    dataMap.putLong("timestamp", System.currentTimeMillis())
    dataMap.putInt("hr", heartRate)
    dataMap.putFloatArray("accel", floatArrayOf(x, y, z))
}.asPutDataRequest()
dataClient.putDataItem(request)

// Phone-Seite: Daten empfangen
class DataListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.dataItem.uri.path == "/sleep_data") {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val hr = dataMap.getInt("hr")
                // In lokale DB speichern
            }
        }
    }
}
```

**Option B: Batch-Sync am Morgen**
- Watch sammelt alle Daten lokal (Room DB)
- Beim Öffnen der Phone-App: Bulk-Transfer via MessageClient
- Weniger Batterieverbrauch, aber Risiko bei Watch-Absturz

### 2.5 Batterie-Optimierung für Nacht-Tracking

**Kritisch für 8h+ Tracking:**
- Foreground Service mit Notification (verhindert Kill)
- Wake Lock für CPU (nicht Display!)
- Sensor Batching: Daten in Bursts statt Echtzeit
- HR-Sampling reduzieren: 1x/5sek statt 1x/sek reicht für Schlafphasen

**Geschätzte Batterie-Nutzung:**
- HR-Sensor: ~5%/Stunde
- Beschleunigung: ~2%/Stunde
- Mit Optimierung: Watch überlebt 8h Tracking locker

### 2.6 Phone App (Daten-Cache)

**Speicherung auf Phone:**
```kotlin
// Room Database Entity
@Entity(tableName = "sleep_sessions")
data class SleepSession(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val startTime: Long,
    val endTime: Long?
)

@Entity(tableName = "sensor_data")
data class SensorData(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val timestamp: Long,
    val heartRate: Int?,
    val accelX: Float,
    val accelY: Float,
    val accelZ: Float
)
```

**Export zu CSV für Analyse:**
```kotlin
fun exportToCsv(sessionId: String): File {
    val data = database.sensorDataDao().getBySession(sessionId)
    val file = File(cacheDir, "sleep_$sessionId.csv")
    file.writeText("timestamp,hr,accel_x,accel_y,accel_z\n")
    data.forEach { row ->
        file.appendText("${row.timestamp},${row.heartRate},${row.accelX},${row.accelY},${row.accelZ}\n")
    }
    return file
}
```

### 2.2 Datenvergleich & Kalibrierung
- **Testlauf**
  - Eine Nacht selbst schlafen mit Samsung Watch
  - Daten am Morgen exportieren

- **Vergleichsanalyse**
  - Plotten: Samsung HR vs. Walch-Datensatz HR
  - Prüfen: Sampling-Frequenz, Wertebereich, Rauschpegel
  - Identifizieren: Systematische Unterschiede

- **Daten-Transformation**
  - Resampling-Pipeline erstellen
  - Offset-Korrektur falls nötig
  - Validierung: Transformierte Daten ins Modell, Plausibilität prüfen

---

## Phase 3: Backend-Infrastruktur

### 3.1 Server Setup (TrueNAS R730)
- **Docker Environment**
  - Docker Compose für Multi-Container Setup
  - Container 1: FastAPI Backend
  - Container 2: PostgreSQL für Langzeit-Datenarchivierung
  - Container 3: Redis für Session-State

- **FastAPI Application**
  - Python 3.11+
  - Dependencies: fastapi, uvicorn, websockets, numpy, onnxruntime
  - Modell-Loading: ONNX-Runtime für schnelle Inferenz

### 3.2 WebSocket-Kommunikation
- **Client -> Server**
  - Endpoint: `/ws/{user_id}`
  - Payload: JSON mit `{timestamp, hr, accel_x, accel_y, accel_z}`
  - Puffer: 30 Sekunden Daten für jede Inferenz

- **Server -> Client**
  - Response: `{phase: "REM", confidence: 0.85, should_wake: false}`
  - Alarm-Trigger: `{should_wake: true, message: "Optimales Weckfenster"}`

### 3.3 Weck-Logik (State Machine)
- **Zustände**
  - `IDLE`: Warten auf Schlafbeginn
  - `MONITORING`: Erste 9 Stunden, nur Daten sammeln
  - `SEARCHING`: Nach 9h, suche nächstes REM-Fenster
  - `ALARM_TRIGGERED`: Wecksignal gesendet

- **REM-Fenster-Detektion**
  - Sliding Window: 3 Minuten (6 Inferenzen)
  - Schwellwert: >= 4/6 Inferenzen müssen REM sein
  - Confidence-Check: Durchschnittliche Confidence > 0.7

- **Failsafe**
  - Max-Weckzeit: Absolutes Weckzeitlimit (z.B. 10h nach Schlafbeginn)
  - Timeout-Alarm: Falls Server keine REM-Phase findet

### 3.4 Datenbank & Logging
- **PostgreSQL Schema**
  - `sessions`: user_id, start_time, end_time, wake_method
  - `sensor_data`: session_id, timestamp, hr, accel
  - `predictions`: session_id, timestamp, phase, confidence

- **Monitoring**
  - Prometheus-Metriken für Latenz, Modell-Inferenzzeit
  - Grafana-Dashboard für Live-Visualisierung

---

## Phase 4: App-Entwicklung & User Experience

### 4.1 Flutter-App (Android/WearOS)
- **Architektur**
  - BLoC Pattern für State Management
  - Repository-Pattern für API-Kommunikation
  - Local Storage mit Hive

- **Screens**
  - **Home Screen**
    - Großer "Einschlafen"-Button
    - Aktuelle Uhrzeit + Prognostizierte Weckzeit
    - Status-Indikator (Verbindung, Phase)
  - **History Screen**
    - Vergangene Nächte mit Schlafgraph
    - Statistiken: Durchschn. Schlafdauer, REM-Anteil
  - **Settings Screen**
    - Server-URL Konfiguration
    - Weckzeit-Fenster (Min/Max)
    - Alarm-Sound Auswahl

### 4.2 Background Services
- **Foreground Service (Android)**
  - Persistent Notification während Schlaftracking
  - Wake Lock für Screen-off Stabilität
  - Doze-Mode Exemption

- **WearOS Sensor Service**
  - Ambient Mode Support
  - Batterie-Optimierung
  - Sensor-Batching für Effizienz

### 4.3 Fehlerbehandlung & Robustheit
- **Netzwerk-Resilience**
  - Retry-Logik mit Exponential Backoff
  - Lokaler Daten-Buffer (5 Minuten)
  - Offline-Modus: Lokaler Backup-Alarm nach Timeout

- **Lokaler Alarm**
  - Fallback wenn WebSocket >= 60s disconnected
  - Standard-Weckzeit nach 9.5h
  - AlarmManager mit EXACT_ALARM Permission

### 4.4 Testing & Deployment
- **Testing**
  - Unit Tests: Datenverarbeitung, State Machine
  - Integration Tests: WebSocket-Kommunikation
  - End-to-End Tests: Kompletter Durchlauf simuliert
  - Beta-Test: 5-10 reale Nächte

- **Deployment**
  - Docker Image auf TrueNAS deployen
  - APK für Android sideloading
  - Google Play Store (optional, später)

---

## Meilensteine & Zeitplanung

### Milestone 1: "Proof of Concept" (ML-Modell)
- Modell trainiert
- F1-Score REM > 0.75
- Exportiert und lauffähig

### Milestone 2: "Hardware-Reality-Check"
- Samsung Watch Daten erfasst
- Daten kompatibel mit Modell
- Erste Live-Inferenz erfolgreich

### Milestone 3: "Backend Online"
- FastAPI Server läuft
- WebSocket funktioniert
- State Machine implementiert

### Milestone 4: "MVP fertig"
- Flutter-App komplett
- Erste erfolgreiche Test-Nacht
- Alarm wurde korrekt ausgelöst

### Milestone 5: "Production Ready"
- Alle Tests passed
- Dokumentation vollständig
- Mindestens 10 erfolgreiche Nächte

---

## Technologie-Stack (Zusammenfassung)

### Machine Learning
- Python 3.11+
- PyTorch / TensorFlow
- scikit-learn
- Pandas, NumPy
- Jupyter Notebook
- ONNX Runtime

### Backend
- FastAPI
- WebSockets
- PostgreSQL 15
- Redis 7
- Docker & Docker Compose
- Nginx (Reverse Proxy, optional)

### Frontend
- Flutter 3.16+
- Dart 3.2+
- BLoC Pattern
- Hive (Local Storage)
- WebSocket Client

### Infrastruktur
- TrueNAS Scale
- Docker
- Git/GitHub
- Grafana + Prometheus (Monitoring)

### Hardware
- Samsung Galaxy Watch (WearOS)
- Android Smartphone
- Dell R730 Server

---

## Nächste Schritte

1. Repository Setup & Projekt-Struktur
2. Python-Environment für ML-Training
3. Walch-Datensatz downloaden
4. EDA-Notebook erstellen
5. Preprocessing-Pipeline bauen
